# Mission temps réel — client JavaFX Kazisafex

Date : 9 décembre 2026
Périmètre : `~/NetBeansProjects/Kazisafex` (client JavaFX) + endpoint serveur
de session (`/v1/auth/session/profile`).

## 1. Audit de l'existant

| Sujet | Constat |
|---|---|
| Canal temps réel | SSE déjà présent (`com.launchdarkly.eventsource`) sur `/v1/notification/events`, avec heartbeat 15 s, reconnexion 30 s, readTimeout 3 min, refresh du jeton sur 401. |
| WebSocket | Dépendance `tyrus-standalone-client` encore présente, encodeur `ListEncoder` résiduel, constantes/commentaires `WEBSOCKET` : plus aucun usage applicatif. |
| Fraîcheur | Règle déjà appliquée : une version réseau n'écrase le local que si `updatedAt` est strictement plus récent (`NotificationHandler.isStaleNetworkUpdate`, `SyncOutboxService.applyDownsyncRecord`). |
| Rattrapage | `DownsyncCatchupService` : pagination adaptative, curseur composite `(priorité, timestamp)`, gestion 429, retries, matérialisation par phases. |
| Upsync | `BackgroundSyncService` : verrou de cycle, lots adaptatifs, backoff, mémoire, arrêt sur non-progression. |
| Persistance | Hibernate 6 + HikariCP (MySQL) ou SQLite WAL via `WriteQueueManager` (une transaction par tâche). |
| Login | Formulaire natif (identification/utilisateur/mot de passe) ; la page web Keycloak existait mais n'était pas le parcours principal. |
| Abonnement | Stocké en clair dans `Preferences` (`sub`, `type-sub`, `etat-sub`), contrôle via `go()`. |

## 2. Points de mission couverts

### 2.1 Login web Endeleya → choix du tenant → retour application
- `FXMLDocument.fxml` : le formulaire natif est remplacé par **un seul bouton
  « Commencer »** (langue, version et fermeture conservés).
- `WebLoginFlow` : ouvre une `WebView` sur
  `https://cloud.kazisafe.com/login`, laisse l'utilisateur s'authentifier via
  Keycloak puis choisir son espace sur `/select-tenant`. La WebView surveille
  `localStorage` (`token`, `kazisafe.user`, `kazisafe.tokenExpiresAt`), affiche
  « Connexion réussie — vous pouvez retourner dans l'application », efface le
  stockage de la WebView puis rend la session au client.
- Mode hors ligne : si Internet est indisponible et qu'une session chiffrée
  existe, le bouton restaure cette session au lieu d'ouvrir la page web.
- Après capture : appel `GET /v1/auth/session/profile` (nouvel endpoint
  serveur) pour récupérer **utilisateur, entreprise, contrat, permissions** ;
  repli local via `WebSessionMapper` (cache web + claims JWT) si l'appel échoue.

### 2.2 Abonnement local sécurisé et coupure à l'échéance
- `SubscriptionStore` : abonnement sérialisé et **chiffré AES-GCM**
  (`SecretStore`, passphrase device), avec cache mémoire.
- Source de vérité pour la navigation : `MainuiController.go()` lit
  `SubscriptionStore` (Metal/Silver/Super Gold = durée, Gold = opérations,
  PRO = bonus). Expiration → message + blocage des écrans/ventes.
- L'abonnement est récupéré **avant** l'ouverture de l'UI
  (`EntryPointController.fetchSubscription`) puis rafraîchi par
  `getAbonnements()` et les écrans de paiement.

### 2.3 Catch-up asynchrone + SSE
- `EntryPointController` charge profil + abonnement sur un thread dédié, puis
  ouvre l'UI.
- `MainuiController.setLoginResult` :
  - `SyncEngine.setup(token)` démarre `BackgroundSyncService` (30 s) ;
  - `SyncEngine.syncInBackground()` déclenche **immédiatement** un cycle
    upsync → downsync (sans bloquer l'UI) ;
  - `sseSync()` démarre/relance l'écoute SSE.
- L'ancien scheduler redondant à 8 minutes a été retiré : un seul moteur de
  synchronisation pilote les cycles.

### 2.4 Pression minimale sur les ressources
- `DownsyncCatchupService` : verrou `RUNNING` (un seul rattrapage à la fois),
  pause de 15 ms entre pages, thread dédié en priorité basse
  (`catchUpAsync`), pages adaptatives et backpressure 429 déjà en place.
- `BackgroundSyncService` : verrou de cycle, backoff sur non-progression,
  garde mémoire, lots adaptatifs.
- Hibernate : `jdbc.batch_size=50`, `order_inserts/updates` pour MySQL et
  SQLite ; transactions courtes et fermeture des `EntityManager` inchangées.
- Backend : configuration Agroal vérifiée (`max-size` via `DB_POOL_MAX_SIZE`,
  `min-size=2`, acquisition 10 s, leak detection 30 s) — aucun changement
  nécessaire.

### 2.5 Fin de la couche WebSocket
- Suppression de `tyrus-standalone-client`, de `ListEncoder`, de
  `OnWebsocketCloseListener`, de la constante `WEBSOCKET` et des commentaires
  résiduels. Le SSE est l'unique canal temps réel.

## 3. Contrat serveur ajouté

```
GET /v1/auth/session/profile
Authorization: Bearer <JWT applicatif>
→ 200 LoginWebResult (utilisateur, entreprise, contrat, permissions, région…)
```

Implémenté dans `AuthenticatorsResource` et protégé par `@Secured` (tous les
rôles métier). Le JWT reste celui obtenu par le web via
`POST /v1/auth/keycloak/exchange`.

Déploiement serveur : image `gratosx/kazisafe-q:1.25.58-q`
(digest `sha256:73667680…c51a505f`), conteneur recréé, santé `200`.
Vérifications : `GET /v1/auth/session/profile` sans jeton → `403`,
avec un jeton invalide → `401` (route bien enregistrée), 0 erreur applicative.

## 4. Tests

- `SubscriptionStoreTest` : stockage chiffré, échéance Metal, détection
  d'expiration, Gold à opérations épuisées.
- `WebSessionMapperTest` : mapping cache web + claims JWT, détection de JWT
  expiré.
- Suite complète : `mvn -Dtests.skip=false test` → **257 tests, 0 échec,
  0 erreur** (46 suites).
- Validation FXML : XML bien formé, tous les `fx:id` et handlers
  (`startWebLogin`, etc.) présents dans le contrôleur.
- Lancement de fumée du jar final (22 s, rendu logiciel) : démarrage JavaFX,
  chargement de l'écran de login, aucune `LoadException` ni NPE.
- Parcours WebView Keycloak complet : à valider manuellement avec un compte
  Endeleya réel (le poste de build n'expose pas de navigateur automatisable).

## 5. Limites et points d'attention

- **WebView et Keycloak** : le parcours dépend du support WebKit de JavaFX 22
  (JavaScript moderne, Web Crypto pour PKCE). À valider sur les postes cibles ;
  en cas d'incompatibilité, basculer sur le navigateur système + callback
  loopback (petite évolution frontend/web).
- **Mono-instance SSE** : le registre est en mémoire ; le déploiement actuel
  est mono-instance (ou sticky sessions).
- **Entités système** (utilisateurs, entreprises, rôles, permissions) : pas de
  delta `/missed` ; elles restent rechargées via leurs endpoints dédiés.
- **Acquittement upsync par entité** : l'API serveur ne transporte pas encore
  de `mutationId` ; le client acquitte une mutation par résultat.
- **Chiffrement SQLite au repos** : hors périmètre de cette mission (action
  manuelle documentée dans `docs/remediation/MANUAL_ACTIONS.md`).
