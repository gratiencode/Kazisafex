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
- L'abonnement est récupéré **avant** l'ouverture de l'UI lors d'un login web
  (`EntryPointController.fetchSubscription`) puis rafraîchi par
  `getAbonnements()` et les écrans de paiement. En reprise de session, la copie
  chiffrée existante est réutilisée.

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

### 2.9 Couverture exhaustive des entités JPA (audit)
- **43 types mappés** dans `EntityTypeMapper`, tous présents dans les priorités
  du consumer et résolus vers une table.
- **9 entités métier historiques ajoutées** : `IMMOBILISATION`, `FACTURE`,
  `ARETIRER`, `SATISFAIRE`, `CLIENTORGANISATION`, `CLIENTAPPARTENIR`,
  `PERIODE`, `RETOURMAGASIN`, `COMMANDELIST`.
- **Immobilisation** : les endpoints `PATCH/DELETE /v1/finance/immobilisations/{uid}`
  manquaient ; ajoutés avec type `IMMOBILISATION` et diffusion SSE. Les chemins
  Retrofit du client (`sync`, `missed`) ont été alignés sur `/v1/finance/...`.
- **Client** : `Tables` + `SyncOutboxService.getEntityClass` couvrent tous les
  types métier ; `NotificationHandler` traite `IMMOBILISATION` en direct
  (rafraîchissement de la table) et enregistre tout autre type non traité en
  downsync générique (`createDownsyncRecord`), matérialisé au cycle suivant avec
  la règle de fraîcheur.
- **Exclusions explicites** (verrouillées par `SyncEntityCoverageTest`) :
  agrégats dérivés, système/authentification/audit (`Sessions`, `Access`,
  `TierApp`, `TokenCounter`, `DynamicLink`, `SubscriptionHistory`,
  `SyncOutbox`), référentiels globaux (`PricingPlan`, `Parametre`),
  administration IA (`AiAgent`, `AiAgentChannelBinding`), `Abonnement`
  (live-only), `Expedition`/`Vastock` (legacy sans endpoint).
- **Tests de couverture** : `SyncEntityCoverageTest` (3 tests backend) et
  `SyncTableCoverageTest` (3 tests client).

### 2.8 Inventaire et compter (vérification dédiée)
- Chaîne complète : endpoints → `sync_outbox` → relais SSE → client.
- `Inventaire` : type `INVENTORY` (mapper, consumer, `SseResponse.parseInventaire`,
  `NotificationHandler` case `INVENTORY`, downsync `INVENTAIRE` → `INVENTORY`).
- `Compter` : type `COMPTER` (mapper, consumer, `parseCompter`, case `COMPTER`,
  dépendances `inventaire/mesure/produit` vérifiées avant matérialisation).
- **Trou corrigé 1** : `/v1/inventory/sync` (bulk) ne posait pas le type ; le
  listener JPA retombait sur `INVENTAIRE` (non mappé) et n'écrivait pas dans
  l'outbox. Type forcé dans la ressource + garde `@PrePersist/@PreUpdate` sur
  l'entité `Inventaire`.
- **Trou corrigé 2** : `UserPreferences` avait le même écart de nom
  (`USERPREFERENCES` vs `USER_PREFERENCES`) ; garde `@PrePersist/@PreUpdate`
  ajoutée.
- Les endpoints directs `save`, `savecount`, `{uid}/update`, `{uid}/delete`
  diffusent déjà explicitement ; le relais outbox couvre les autres chemins.
- Limites : les agrégats (`StockAgregate`, etc.) ne sont pas synchronisés (données
  dérivées) et les entités système (`ENGAGER`, `USER`, `ENTREPRISE`, `AFFECTER`,
  `ABONNEMENT`) restent hors delta `/missed` par conception.

### 2.6 Entreprise, identification et logo pour la facture
- Le choix du tenant (`GET /v1/auth/keycloak/tenants` et `/exchange`) renvoie
  désormais `entrepriseName`, `identification`, `idNat`, `numeroImpot`,
  `entrepriseEmail`, `entreprisePhones`, `entrepriseAddress`, `hasLogo` et
  `logoUrl` (en plus de `entrepriseId`, `region`, `privilege`).
- Le profil de session (`/v1/auth/session/profile`) fournit nom, RCCM,
  adresse, téléphones, email, impôt, permissions : ces champs alimentent
  `entreprisex` et les préférences utilisées par les factures PDF/ESC/POS.
- Le logo n'est pas transporté en binaire dans le JSON : le client le
  télécharge via `GET /v1/organization/{uid}/download/logo`, le persiste dans
  `Produits/images/{uid}.png` et les générateurs de factures/bons
  (`Util`, `PosController`, `FinancialStatementPdfExporter`) le lisent depuis
  ce fichier. Il est donc disponible hors ligne après le premier login et
  propre à chaque entreprise (uid).
- Si le logo n'est pas encore téléchargé, les factures utilisent l'icône de
  secours `gallery.png`.

### 2.7 Session maintenue hors ligne
- `TokenStore` conserve le JWT chiffré ; les préférences de session
  (`eUid`, `region`, `userid`, rôle, contrat) sont persistées.
- Au clic sur « Commencer » : si une session existe, elle est restaurée.
  - **Hors ligne** : la session locale est utilisée même si le JWT a expiré
    (aucun appel serveur possible de toute façon) ; la synchronisation reste en
    pause et reprend au retour du réseau.
  - **En ligne** : le profil est revalidé via `/v1/auth/session/profile` ; si
    la session serveur a expiré, le login web est rouvert ; en cas de panne
    réseau passagère, la session locale est conservée.
- Aucune déconnexion automatique à l'expiration du JWT en mode hors ligne.

### 2.10 Connexion directe de secours (Keycloak)
- La WebView ouvre désormais exactement `https://cloud.kazisafe.com` (racine) et
  journalise chaque URL (`WebLogin URL: …`).
- Un lien **« Connexion directe (dépannage) »** permet, sans WebView, de faire
  le login Keycloak (`client kazisafe-web`), choisir le tenant, appeler
  `/exchange`, charger `/session/profile`, puis ouvrir l'application.
- Testé avec le compte `ben` / `1234` : tenant `BIGSHOP` (identification
  `02-06-0028`), logo de 92 Ko, profil complet renvoyé.
- La page web `/login` ne contient plus le lien « Mot de passe oublié ? »
  (frontend reconstruit et déployé en production).

## 3. Contrat serveur ajouté

```
GET /v1/auth/session/profile
Authorization: Bearer <JWT applicatif>
→ 200 LoginWebResult (utilisateur, entreprise, contrat, permissions, région…)
```

Implémenté dans `AuthenticatorsResource` et protégé par `@Secured` (tous les
rôles métier). Le JWT reste celui obtenu par le web via
`POST /v1/auth/keycloak/exchange`.

Déploiement serveur : image `gratosx/kazisafe-q:1.25.62-q`
(digest `sha256:a0292a51…34ff7bb`), conteneur recréé, santé `200`.
Vérifications : `GET /v1/auth/session/profile` sans jeton → `403`,
avec un jeton invalide → `401` (route bien enregistrée), 0 erreur applicative.
Cette image contient les correctifs de type `INVENTORY` / `COMPTER` /
`USER_PREFERENCES`, l'enrichissement `describeTenant`, les entités métier
historiques et les endpoints d'immobilisation.

## 4. Tests

- `SubscriptionStoreTest` : stockage chiffré, échéance Metal, détection
  d'expiration, Gold à opérations épuisées.
- `WebSessionMapperTest` : mapping cache web + claims JWT, détection de JWT
  expiré.
- Suite client complète : `mvn -Dtests.skip=false test` → **260 tests,
  0 échec, 0 erreur**.
- Suite backend : **167 tests, 1 échec préexistant** sans lien
  (`StockAgregateContractTest`, chantier POS non commité).
- `SyncEntityCoverageTest` (backend, 3 tests) : toute entité `BaseModel` est
  mappée ou explicitement exclue ; types résolvables ; gardes `setType`.
- `SyncTableCoverageTest` (client, 3 tests) : types métier dans `Tables`, mappés
  pour la matérialisation, fallback SSE générique.
- **Test d'intégration SSE/outbox par type** (production `1.25.61-q`) : 43
  lignes outbox de test (tenant fictif, statut `APPLIED`, payload minimal) ont
  été insérées pour les 43 types mappés (hors 5 types système exclus). Résultat :
  **43/43 types ont produit un événement SSE**, **0 erreur de désérialisation** ;
  lignes de test supprimées après vérification.
- Validation FXML : XML bien formé, tous les `fx:id` et handlers
  (`startWebLogin`, etc.) présents dans le contrôleur.
- Lancement de fumée du jar final (22 s, rendu logiciel) : démarrage JavaFX,
  chargement de l'écran de login, aucune `LoadException` ni NPE.
- Application lancée sur le poste de l'utilisateur pour le test manuel du
  parcours WebView Keycloak complet.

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
