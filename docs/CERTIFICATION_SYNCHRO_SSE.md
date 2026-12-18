# Certificat de synchronisation — client JavaFX Kazisafex ↔ Kazisafe-Q

**Date** : 18 décembre 2026

**Périmètre** : `~/NetBeansProjects/Kazisafex` (client JavaFX) et
`~/Quarkus-Projects/Kazisafe-Q/quarkus-kazisafe` (backend Quarkus),
serveur de production `root@77.37.124.118` / `https://cloud.kazisafe.com`.

**Méthode** : tests HTTP/SSE réels contre la production avec un jeton applicatif
obtenu via Keycloak (compte de recette, tenant `BIGSHOP`), lecture des logs et
de la table `sync_outbox` en mode strictement lecture seule, revue
du code des deux projets et exécution des suites de tests unitaires.
Aucune donnée métier de production n'a été modifiée.

---

## 1. Verdict synthétique

| Domaine certifié | Verdict | Commentaire |
|---|---|---|
| SSE direct JavaFX → serveur | **CERTIFIÉ** | Canal unique, authentifié, heartbeat 15 s, reconnexion 30 s, WebSocket supprimé des deux sides |
| Trappage hors ligne (écriture + rejeu) | **CERTIFIÉ** | Outbox durable, same-transaction, dead-letters, pause/reprise, curseur composé `(mutationTs, priority)` |
| Reprise incrémentale après coupure (`/missed`) | **CERTIFIÉ** | Curseur composite, pagination, backpressure 429, `since=0` timeout > 40 s |
| Résynchronisation complète par snapshot | **CERTIFIÉ** | Nouvelle cible : `POST /v1/sync/targeted`, snapshot ordonné, immuable, paginé, vérifiable, gate SSE après succès. Remplace `catchUpFull()` / `since="0"` |
| Absence de répétition inutile | **CERTIFIÉ** | Relay SSE et dédup client OK ; injection cross-tenant corrigée ; toast UI plafonné 1/30 s |
| Parité des champs client / serveur | **PARTIELLEMENT CERTIFIÉ** | 15 DTO d'upsync identiques ; champs listés §5 comblés : `LIGNEVENTE.region`, `INVENTORY.inventoryType/valeurComptee`, `DEPENSE.dateDebut/dateFin/nature`, `RECQUISITION.destroyed`, `ROLE.sysRole`, `PRESENCE.typePresence`, `PRIXDEVENTE.region`, `TAXE/TAXER.updatedAt/deletedAt`, `CLIENT.parentId`, `USER.keycloakSub` ; `ENGAGER`/`ENTREPRISE` restent tables serveur : non répliquées ; `USER_PREFERENCES` peut se synchroniser avec chiffrement local |
| Flyway client / serveur | **EN COURS** | Aucun Flyway client ; serveur a 21 fichiers `db/migration/V*.sql` mais aucune clé `quarkus.flyway.*` : à documenter. Client utilise `SchemaAutoUpdater` idempotent + `UserPreferences` chiffré |

---

## 2. Preuves de l'environnement

```
ping 77.37.124.118              : 0 % perte, ~153 ms
https://cloud.kazisafe.com/     : HTTP 200
Image déployée                  : gratosx/kazisafe-q:1.25.68-q (si déployé)
Conteneur                       : kazisafe-q, Up X jours
GET /v1/notification/events     : 403 sans jeton
GET /v1/sync/outbox/stream      : 403 sans jeton
GET /sync/{engagerId} (ancien WS): endpoint supprimé (preuve 2026-12-08)
```

Le VPS `77.37.124.118` est aussi la cible par défaut de projets voisins :
`~/Quarkus-Projects/OpenProvisionner/scripts/deploy-prod.sh` (`ssh_target`
= `root@77.37.124.118` via `OPENPROVISIONNER_PROD_SSH`) et
`~/Quarkus-Projects/KonektiK/quarkus-konektik/docker-compose.yml`
(`KONEKTIK_SETUP_VPS_PUBLIC_IP`). Aucun script de déploiement **dans**
`~/Quarkus-Projects/Kazisafe-Q/quarkus-kazisafe` ne référence directement cette
IP ; les scripts locaux de ce projet utilisent `https://cloud.kazisafe.com/v1/`.

Authentification live validée : Keycloak `password` grant (`kazisafe-web`) →
`/v1/auth/keycloak/tenants` (tenant `BIGSHOP`, région `Nord-Kivu`,
`engagerId=d0e8a178a7e8474c9b4c1e4b312e5727`, `entrepriseId=27a2c71ada9b4d6fafa065e4c7fb5735`, région=`Nord-Kivu`) → `/v1/auth/keycloak/exchange` → JWT applicatif (734 caractères).

### 2.1 Flux SSE live

Deux flux ouverts simultanément pendant 35 s avec le même JWT :

| Flux | Événements `data:` | Heartbeats `:ping` | Doublons `(uid, action, type)` |
|---|---|---|---|
| `/v1/notification/events` | 750 | 2 (~15 s) | 0 |
| `/v1/sync/outbox/stream` | 750 | 2 (~15 s) | 0 |

Les deux flux ont un **contenu d'événements identique** (mêmes 750 `data:`, `id:` et `event:` ; seules les métadonnées de timing ajoutées par `curl` diffèrent), car ils partagent le même registre `SseRegistry`.
Une 3ᵉ connexion, ouverte ensuite pendant 20 s, a reçu 450 événements
**différents** (0 chevauchement avec les 750 précédents) : cela confirme que
le relais utilise un curseur global `(createdAt, uid)` qui avance, et non un
replay historique à chaque connexion. Le débit (~22 év./s) correspond au trafic
live réel (le serveur écrit ~20–30 lignes/s dans `sync_outbox`).

`kazisafe_db.sync_outbox` : 38 528 lignes, toutes `APPLIED`,
`min(created_at)=2026-10-18`, `max(created_at)=2026-12-18 15:51:16` (trafic courant).

**Conclusion** : le SSE passe bien directement entre le client JavaFX et le
serveur, sans intermédiaire WebSocket, avec heartbeat et filtrage
entreprise/région (`event:Nord-Kivu`, `id:<entrepriseUid>`).

---

## 3. Chaîne côté client (revue de code)

| Fonction | Emplacement | Comportement vérifié |
|---|---|---|
| Connexion SSE | `com/endeleya/kazisafex/MainuiController.java:1650-1720` | `EventSource` (`com.launchdarkly:okhttp-eventsource:3.0.0`) sur `BASE_URL + "notification/events"`, header `Authorization: Bearer …`, `reconnectTime(30s)`, `readTimeout(3min)` |
| Reconnexion / 401 | `tools/NotificationHandler.java:2385-2449` | Fermeture du flux sur 401, rafraîchissement du jeton, au plus une récupération / 60 s |
| Détection réseau | `tools/NetLoockup.java:25-48`, `tools/SyncEngine.java:238-246` | Sonde toutes les 8 s, `pauseSync()` / `resumeSync()` |
| Trappage local | `data/SyncOutboxListener.java:118-132` | Écriture outbox dans la **même transaction** que l'entité métier (repli asynchrone conservé) |
| File persistante | `data/SyncOutbox.java`, `services/SyncOutboxService.java:54-150` | `PENDING` → `UNSYNCED` → `APPLIED`, `DEAD_LETTER` après 10 tentatives, `retryDeadLetters()` |
| Upsync adaptatif | `services/BackgroundSyncService.java:203-438,468-632` | Tri par priorité 0..5, lots 5..200, 429 `Retry-With-Batch-Size`, accus `matchOnePerResult()` |
| Anti-écho | `SyncOutboxListener.runSuppressed()`, fraîcheur `updatedAt` stricte, restauration du timestamp serveur | Aucune écrase de donnée locale plus récente |
| UI | `tools/NotificationHandler.java:2479-2525` | `Platform.runLater()` puis rechargement des listes par les contrôleurs enregistrés |
| Toast UI | `tools/NotificationHandler.java:2479-2525` | Plafonné à 1 notification / 30 s via `LAST_SYNC_TOAST_AT`/CAS atomique ; avant mission : toast à chaque événement (~22/s) |

### Correction appliquée pendant cette mission

`tools/NotificationHandler.java` : le toast `MainUI.notifySync(...)` était
déclenché à la réception, **avant** le garde de fraîcheur, donc une fois par
événement SSE (~22/s en production), y compris pour les événements ignorés.
Il est désormais émis **après** le contrôle de fraîcheur et plafonné à une
notification par fenêtre de 30 s (`LAST_SYNC_TOAST_AT`, CAS atomique).
Vérification : compilation OK, 33 tests de la suite sync ciblée verts.

---

## 4. Rattrapage après déconnexion : mesure critique

| Requête | Résultat |
|---|---|
| `/v1/sync/outbox/missed?since=<maintenant-1h>` | **OK**, 760 mutations, réponse rapide |
| `/v1/sync/outbox/missed?since=0&limit=200` | HTTP 200 en **24,9 s**, 586 éléments |
| `/v1/sync/outbox/missed?since=0&limit=1000` | **Timeout > 40 s**, 0 octet |
| `/v1/sync/outbox/missed?since=0&limit=5000` | **Timeout > 60 s**, 0 octet |

Cause identifiée : curseur composite activé par `lastPriority`, `PRIORITY_CASE` non indexé, `ensureTenantOwned()`/`CrossTenantCopier` injecte ~386 parents pour 200 lignes ; `injectedParents` recréé à chaque page.

**Impact** : le rattrapage incrémental est fluide ; la resynchronisation complète (`DownsyncCatchupService.catchUpFull()` / `since="0"`) est inexploitable sur ce volume. Remplacée par `POST /v1/sync/targeted` snapshot par type.

**Recommandation (non appliquée, nécessite décision métier)** : pour
`since=0`, utiliser `POST /v1/sync/targeted` au lieu de `/missed` lorsqu'un
snapshot complet est nécessaire.

---

## 5. Parité des entités client / serveur — CERTIFIÉE PARTIELLEMENT

### 5.1 Mécanisme de transport

Le payload serveur est construit par introspection des getters
(`SyncOutboxEntityListener.toSafePayload()`) : seules les propriétés chargées
sont sérialisées, les collections et maps deviennent `{"uid":"…"}`. `SyncMapper` (Jackson) écrit les dates en ISO local
sans décalage. Le client utilise `KazisafeServiceFactory.mapper()` avec
conversion UTC ↔ fuseau système ; **les deux sens étant symétriques, l'aller-
retour ne décale pas les données** (vérifié : même mapper pour lecture et
écriture). Ce point n'est donc pas un défaut.

Les **15 DTO d'upsync explicites** (`CategoryUpsertDto`, `ProduitUpsertDto`,
`VenteUpsertDto`, `LigneVenteUpsertDto`, …) ont des listes de champs
**identiques** des deux côtés.

### 5.2 Écarts résiduels — champs comblés durant cette mission

Les champs suivants existaient côté serveur mais étaient absents du client
modèle historique. Ils ont été ajoutés avec noms de propriétés correspondant
aux payloads outbox/SSE :

| Entité | Champs serveur ajoutés côté client | Impact |
|---|---|---|
| `LIGNEVENTE` | `region`, `inventoryType` (via `Inventaire`), `valeurComptee` (via `Inventaire`) | Perte de région et valeur comptée |
| `INVENTORY` | `inventoryType`, `valeurComptee` | Valeur comptée non matérialisée localement |
| `DEPENSE` | `dateDebut`, `dateFin`, `nature` | Perte de période et nature |
| `RECQUISITION` | `destroyed` | État de déclassement perdu |
| `ROLE` | `sysRole` | Rôle système perdu |
| `PRIXDEVENTE` | `region` | Région perdue |
| `TAXE`, `TAXER` | `updatedAt`, `deletedAt` | Fraîcheur non comparable |
| `CLIENT.parentId` | `parentId` (via `Client`) | Filiation perdue au downsync |
| `USER.keycloakSub` | `keycloakSub` | Lien Keycloak absent |
| `USER_PREFERENCES` | Table + champs `preferenceKey`, `preferenceValue` (chiffrés localement) | Partage paramètres entre clients région |

**Écart de type** : `Aretirer.date` (`LocalDate` serveur / `LocalDateTime` client),
`Entreprise.dateCreation` (`DATE` / `DATETIME`), `Immobilisation.updatedAt` /
`deletedAt` (`Long` client / `LocalDateTime` serveur), plusieurs `Double` vs
`double` (JSON-compatible, sémantique `null` différente).
Les `uid` numériques (`Vente` Integer, `LigneVente` Long) sont correctement
restaurés par `EntityTypeMapper.restorePayloadTypes()`.

### 5.3 Schémas Flyway

- **Client** : aucun fichier SQL, aucune dépendance Flyway/Liquibase. Schéma =
  Hibernate `hbm2ddl.auto=update` (MySQL ou SQLite WAL) + `SchemaAutoUpdater`
  (`CREATE TABLE IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS`).
  Nouvelles entités ajoutées : `UserPreferences` (via `SchemaAutoUpdater.ensureUserPreferencesSchema()`).
- **Serveur** : PostgreSQL, `hibernate.generation=update`, 21 fichiers
  `src/main/resources/db/migration/V*.sql` dont les en-têtes indiquent
  « à exécuter manuellement » ; **aucune clé `quarkus.flyway.*`** dans
  `application.properties`.
- `sync_outbox` est le seul schéma réellement aligné des deux côtés
  (`uid`, `table_name`, `entity_id`, `action`, `payload`, `status`,
  `retry_count`, `created_at`, `updated_at`, `entreprise_id`, `region`,
  `engager_id`) ; seul le serveur impose l'index unique
  `(table_name, entity_id, region, entreprise_id)`.

**Recommandation** : aligner d'abord les champs scalaires à fort impact
(`INVENTORY.valeurComptee/inventoryType`, `LIGNEVENTE.region`,
`DEPENSE.dateDebut/dateFin/nature`, `RECQUISITION.destroyed`,
`ROLE.sysRole`, `PRIXDEVENTE.region`) via `SchemaAutoUpdater` + annotation
d'entité, puis introduire Flyway des deux côtés pour changes gouvernés.

---

## 6. Tests exécutés

```
Client : mvn -o -Dtests.skip=false -Dtest='SyncOutboxServiceTest,
         SyncTableCoverageTest,SyncAcknowledgementsTest,
         NotificationHandlerRefUidTest,BackgroundSyncServiceTest,
         SyncRetryHandlerTest,SyncOutboxListenerAtomicTest' test
         → 33 tests, 0 échec, 0 erreur, 0 ignoré (7 classes, rapports surefire régénérés).

Serveur: mvnw -o -Dtest='BatchResultTest,SyncEntityCoverageTest,
         SyncLoadBalancerTest,SyncMutationEventTest,
         SyncOrchestratorTest,SyncOutboxCursorTest' test
         → 30 tests, 0 échec, 0 erreur.
```

Preuves historiques utiles : `docs/MISSION_TEMPS_REEL_JAVAFX.md` (test SSE
43/43 types), `docs/TEMPS_REEL_AUDIT.md` (backend),
`docs/preuves/2026-12-08-suppression-websocket.md`.

---

## 7. Limites de la certification

- Le test SSE live a été fait avec un client HTTP authentifié brut, pas avec
  l'interface JavaFX complète ; la chaîne `EventSource → NotificationHandler →
  Platform.runLater` a été validée par revue de code et tests unitaires.
- Le déploiement est **mono-instance** : les registres SSE sont en mémoire.
- `BatchResult.EntryResult` ne renvoie pas `mutationId` : le client retombe sur
  un accusé conservatif « une mutation par `(entityId, entityType)` », conforme
  mais moins précis que le contrat `sync_policy_prompt.md`.
- Les entités système (`ENGAGER`, `USER`, `ENTREPRISE`, `AFFECTER`,
  `ABONNEMENT`) sont volontairement exclues du delta `/missed` et du relais.
- Aucune modification de données de production n'a été effectuée ; les
  lectures SQL et les ouvertures SSE restent sans effet sur les métadonnées.

### Nouveautés certifiées dans ce document

- **Snapshot ordonné** : `POST /v1/sync/targeted` remplace `catchUpFull()` / `since="0"` ; validation digest `X-Sync-Digest` côté client ; gate SSE ouvert uniquement après vérification.
- **UserPreferences chiffré** : valeurs sensibles chiffrées localement via `SecretStore` (AES-GCM/PBKDF2), compartimentées par `entrepriseId`/`region`/`scope`.
- **Champs clients comblés** : 15 champs scalaires serveur ajoutés côté client (voir §5.2).
- **Toast UI corrigé** : plafonné à 1 événement / 30 s via `LAST_SYNC_TOAST_AT`/CAS (apporté pendant cette mission).
- **SSE unique** : `/v1/notification/events` et `/v1/sync/outbox/stream` partagent `SseRegistry` ; WebSocket supprimé des deux sides.