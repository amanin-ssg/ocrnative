# OcérisationNative

Démonstrateur de vérification de pièces d'identité par océrisation : l'usager dépose sa pièce,
un agent compare les données lues par l'OCR à la saisie.

| Dossier | Contenu |
| --- | --- |
| [`backend/`](backend/README.md) | Java 25, Spring Boot 4, architecture hexagonale, PostgreSQL |
| [`frontend/`](frontend/README.md) | React, TypeScript, DSFR, servi par nginx |
| [`e2e/`](e2e/README.md) | Tests de bout en bout Playwright contre la démo |

## Lancer la démo

Prérequis : Docker avec Compose v2 (Docker Desktop sous Windows et macOS). Rien d'autre : ni Java, ni Node.

```bash
docker compose up --build
```

Puis ouvrir **http://localhost:3000**. Le premier lancement construit les images (quelques minutes).
Les services démarrent dans l'ordre (base, backend, front), chacun attendant que le précédent soit `healthy`.
L'espace usager affiche « Service disponible » quand toute la chaîne répond.

| Action | Commande |
| --- | --- |
| Lancer en arrière-plan et attendre que tout soit prêt | `docker compose up --build --wait` |
| Voir l'état des services | `docker compose ps` |
| Arrêter (les données sont conservées) | `docker compose down` |
| Remettre à zéro (supprime la base et les documents) | `docker compose down -v` |
| Publier aussi le backend (8080) et la base (5432) | `docker compose -f docker-compose.yml -f compose.debug.yml up --build` |

Seul le front est exposé : nginx sert l'application et transmet `/api/` et `/actuator/health` au backend.

### Données déposées

> ⚠️ **Spécimens ou cartes fictives uniquement, jamais une vraie pièce d'identité** : rien n'est purgé automatiquement.

- Les dossiers sont dans PostgreSQL (volume `postgres-data`), avec la saisie brute et normalisée.
- Les fichiers déposés sont dans le volume `documents`, monté sur `/var/lib/ocrnative/documents` dans le backend
  (variable `OCRNATIVE_DOCUMENTS_DIR`). Chaque fichier porte le nom de l'UUID de son dossier, jamais son nom d'origine.
- Pas de purge automatique pour ce POC : `docker compose down -v` efface tous les dossiers et tous les fichiers.

### API de dépôt du dossier

`POST /api/dossiers`, en `multipart/form-data`, avec deux parties :

- `identite` (`application/json`) : `nomDeNaissance`, `nomDUsage`, `prenoms`, `lieuDeNaissance`, `numeroDocument`, et les dates
  `dateDeNaissance` et `dateExpiration` sous la forme `{"jour": "…", "mois": "…", "annee": "…"}` ;
- `fichier` : la pièce, JPG, PNG ou PDF d'une seule page, 10 Mo au plus. Le type est lu dans le contenu, jamais
  dans le nom ni dans l'en-tête `Content-Type`.

| Réponse | Corps |
| --- | --- |
| `201 Created`, en-tête `Location: /api/dossiers/{numero}` | `{"numero": "OCR-2026-000001"}` |
| `400 Bad Request` (saisie ou pièce refusée) | `{"erreurs": [{"champ": "nomDeNaissance", "code": "OBLIGATOIRE"}, …]}`, codes des tables `docs/regles-*.csv` |
| `400 Bad Request` (requête illisible) | `{"message": "Requête mal formée"}` |
| `413 Content Too Large` (pièce de plus de 10 Mo) | `{"erreurs": [{"champ": "fichier", "code": "FICHIER_TROP_LOURD"}]}` |
| `500 Internal Server Error` (base indisponible : en 5 s environ) | `{"message": "Erreur interne, réessayez plus tard"}` |

Toutes les erreurs de saisie et de pièce sont renvoyées ensemble. Sur un refus, aucun numéro n'est consommé et
aucun fichier n'est gardé. Les journaux ne contiennent ni le nom du fichier ni les données saisies.

La taille maximale vient de `OCRNATIVE_DEPOT_TAILLE_MAX` (`10MB` par défaut) côté backend. nginx refuse lui-même,
avec le même corps 413, toute requête de plus de 11 Mo (`TAILLE_MAX_REQUETE` dans `frontend/Dockerfile`, fixé à la
construction de l'image) : les deux valeurs se changent ensemble.

### Lecture OCR factice et cartes de démo

Tant que le fournisseur d'IA n'est pas choisi (#13), la lecture de la carte est simulée par un faux fournisseur qui
rejoue des lectures préparées (`backend/infrastructure/src/main/resources/ocr-factice/`). Les images de
[`demo/cartes/`](demo/cartes) sont des cartes **fictives**, générées et marquées « SPÉCIMEN – CARTE FICTIVE ». Chacune
est reconnue par son empreinte SHA-256 (`ocr-factice/correspondances.json`) et donne son cas :

| Image | Identité à saisir | Lecture rejouée |
| --- | --- | --- |
| `carte-conforme.png` | Dupont / Hélène, Louise / 14 07 1990 / Lyon (69) / AB12CD345 / 03 05 2033 | les valeurs telles qu'imprimées (DUPONT, HELENE, LOUISE…) : après normalisation (#9), tout est égal |
| `carte-ecarts.png` | Dupont / Marie, Louise / 14 07 1990 / Lyon (69) / AB12CD345 / 03 05 2033 | 3 écarts : prénoms « MARIE » seul, lieu illisible, numéro « AB12CD845 » |
| `carte-echec.png` | n'importe laquelle | une facture fictive : document non reconnu |

Tout autre fichier reçoit le cas par défaut.

Le fournisseur est choisi par `OCRNATIVE_OCR_FOURNISSEUR` (propriété `ocrnative.ocr.fournisseur`). La seule valeur
possible est `factice`, qui est aussi la valeur par défaut : la démo démarre sans rien renseigner. L'adaptateur de
l'IA (#13) ajoutera sa valeur. Une valeur inconnue empêche le démarrage : « Fournisseur OCR inconnu : … Valeurs
possibles : factice ».

Propriétés du faux fournisseur :

| Variable | Propriété | Défaut | Rôle |
| --- | --- | --- | --- |
| `OCRNATIVE_OCR_FACTICE_CAS_PAR_DEFAUT` | `ocrnative.ocr.factice.cas-par-defaut` | `conforme` | `conforme`, `ecarts`, `echec` ou `indisponible` (échec relançable) |
| `OCRNATIVE_OCR_FACTICE_DELAI` | `ocrnative.ocr.factice.delai` | `2s` | délai simulé d'une lecture |

Une image de démo modifiée doit voir son empreinte mise à jour dans `correspondances.json` : un test le vérifie.

#### Brancher un nouvel adaptateur OCR (#13)

Tout adaptateur du port `OcrProvider` rejoue le test de contrat
[`OcrProviderContrat`](backend/infrastructure/src/test/java/fr/ocrnative/infrastructure/ocr/OcrProviderContrat.java),
comme le faux fournisseur (`OcrFacticeContratTest`). Il suffit d'écrire une sous-classe qui fournit :

- `adaptateur()` : l'adaptateur à vérifier ;
- `documentLisible()` et `lectureAttendue()` : une carte de démo et sa lecture ;
- `documentQuiNEstPasUneCni()` : par exemple `demo/cartes/carte-echec.png` ;
- `delaiMaximal()` : le délai maximal d'une lecture ;
- `adaptateurSurFournisseurMuet()` (facultatif) : l'adaptateur branché sur un fournisseur qui ne répond jamais.

Les règles s'exécutent alors sans rien réécrire : la lecture attendue avec ses 6 champs, `DOCUMENT_NON_RECONNU` pour
un document qui n'est pas une CNI, un échec pour un contenu vide ou qui n'est pas du type annoncé, jamais d'exception,
le délai respecté, et `DELAI_DEPASSE` dans ce délai face à un fournisseur muet. Le contrat de l'adaptateur réel tourne
contre un bouchon HTTP (WireMock ou équivalent), jamais contre l'API réelle en CI.

### Lecture automatique des dossiers

Après le dépôt, un traitement de fond lit la pièce de chaque dossier, sans action de l'agent (#8). Il tourne toutes
les 5 secondes, lit au plus un lot de dossiers prêts (les plus anciens d'abord) et enregistre le résultat. Deux
traitements, même parallèles, ne lisent jamais le même dossier.

```text
SOUMIS ──► OCR_EN_COURS ──► OCR_TERMINE    lecture réussie : les 6 valeurs lues et leur comparaison sont gardées
   ▲             │
   │             ├──► OCR_ECHEC            document non reconnu, pièce introuvable, ou essais épuisés
   └─────────────┘                         échec passager (fournisseur indisponible, délai dépassé) :
                                           nouvel essai 10 s plus tard
```

Une lecture qui reste en cours plus de 2 minutes (arrêt de l'application pendant la lecture, par exemple) est
abandonnée puis relancée comme un échec `DELAI_DEPASSE`.

| Variable | Propriété | Défaut | Rôle |
| --- | --- | --- | --- |
| `OCRNATIVE_OCR_TRAITEMENT_ACTIF` | `ocrnative.ocr.traitement.actif` | `true` | `false` : les dossiers déposés restent `SOUMIS` |
| `OCRNATIVE_OCR_TRAITEMENT_PERIODE` | `ocrnative.ocr.traitement.periode` | `5s` | attente entre deux cycles, qui ne se chevauchent pas |
| `OCRNATIVE_OCR_TRAITEMENT_LOT` | `ocrnative.ocr.traitement.lot` | `5` | dossiers lus au plus par cycle |
| `OCRNATIVE_OCR_TRAITEMENT_ESSAIS_MAX` | `ocrnative.ocr.traitement.essais-max` | `3` | essais au plus par dossier, puis `OCR_ECHEC` |
| `OCRNATIVE_OCR_TRAITEMENT_DELAI_ENTRE_ESSAIS` | `ocrnative.ocr.traitement.delai-entre-essais` | `10s` | attente avant un nouvel essai |
| `OCRNATIVE_OCR_TRAITEMENT_DELAI_ABANDON` | `ocrnative.ocr.traitement.delai-abandon` | `2m` | durée au-delà de laquelle une lecture en cours est relancée |

Une durée nulle ou négative, un lot ou un nombre d'essais inférieur à 1 empêchent le démarrage, avec un message
qui nomme la propriété.

**Suivre un dossier**, en attendant la vue agent (#10, #11). Chaque transition est journalisée, sans aucune donnée
d'identité ni valeur lue :

```bash
docker compose logs -f backend | grep -E "Lecture OCR|comparé"
# Lecture OCR : dossier OCR-2026-000001 OCR_EN_COURS, essai 1
# Lecture OCR : dossier OCR-2026-000001 OCR_TERMINE, essai 1
# Dossier OCR-2026-000001 comparé : 0 champ(s) en erreur
```

Ou directement dans la base :

```bash
docker compose exec postgres psql -U ocrnative -d ocrnative -c "
  SELECT numero, statut, essais_ocr, cause_echec_ocr, prochaine_tentative_ocr, debut_ocr, fin_ocr
  FROM dossier ORDER BY annee DESC, sequence DESC LIMIT 10;"
```

Pour voir les relances en démo : `OCRNATIVE_OCR_FACTICE_CAS_PAR_DEFAUT=indisponible docker compose up --build --wait`,
puis déposer une image qui n'est pas une carte de démo. Le journal montre 3 essais espacés d'environ 10 s, puis
`OCR_ECHEC, essai 3, cause FOURNISSEUR_INDISPONIBLE`.

#### Comparaison de la saisie et de la lecture

Quand une lecture réussit, les 6 champs lus sont comparés à la saisie (#9), dans la même écriture que la lecture :
un dossier `OCR_TERMINE` a toujours sa comparaison, un dossier `OCR_ECHEC` n'en a pas. Le nom d'usage n'est pas
comparé. Chaque champ est `CONFORME` ou `EN_ERREUR`, avec un motif : `VALEURS_DIFFERENTES` (après normalisation,
voir `docs/regles-comparaison.csv`), `NON_LU_ABSENT`, `NON_LU_ILLISIBLE` ou `DATE_NON_INTERPRETABLE`. Un dossier lu
avant cette version est comparé au cycle de traitement suivant. Une comparaison enregistrée est **figée** : si
`docs/regles-comparaison.csv` évolue, les dossiers déjà comparés gardent leur verdict, sans recalcul. C'est voulu pour
la traçabilité : on sait ce que l'agent a vu, et un dossier tranché ne bouge plus (décision du BO sur #9).

Voir la comparaison d'un dossier, en attendant la vue agent (#10, #11) :

```bash
docker compose exec postgres psql -U ocrnative -d ocrnative -c "
  SELECT c.champ, c.valeur_saisie, c.valeur_lue, c.verdict, c.motif
  FROM comparaison_champ c JOIN dossier d ON d.id = c.dossier_id
  WHERE d.numero = 'OCR-2026-000001' ORDER BY c.ordre;"
```

Avec la carte `carte-ecarts.png` et la saisie Dupont / Marie, Louise, on obtient 3 champs en erreur : `prenoms`
(`VALEURS_DIFFERENTES`), `lieuDeNaissance` (`NON_LU_ILLISIBLE`) et `numeroDocument` (`VALEURS_DIFFERENTES`).

#### Validation par l'agent

L'agent tranche chaque écart (saisie, lecture ou correction) et valide le dossier (#12). La validation écrit, dans une
seule transaction, le statut `VALIDE`, l'instant `valide_le` et une ligne `valeur_retenue` par champ comparé (origine
`SAISIE`, `LECTURE` ou `CORRECTION`, avec la saisie brute de l'agent pour une correction). La saisie, la lecture et la
comparaison ne sont jamais réécrites. Une validation est journalisée sans valeur :
`Dossier OCR-2026-000003 validé : 1 correction(s), 1 lecture(s) retenue(s)`.

Voir les valeurs retenues d'un dossier validé, à côté de la saisie et de la lecture comparées :

```bash
docker compose exec postgres psql -U ocrnative -d ocrnative -c "
  SELECT v.champ, c.valeur_saisie, c.valeur_lue, v.origine, v.valeur, v.correction_brute, d.valide_le
  FROM valeur_retenue v JOIN dossier d ON d.id = v.dossier_id
  LEFT JOIN comparaison_champ c ON c.dossier_id = v.dossier_id AND c.champ = v.champ
  WHERE d.numero = 'OCR-2026-000003' ORDER BY v.ordre;"
```

Un dossier validé après un échec de lecture n'a pas de comparaison (colonnes saisie et lue vides) et garde sa cause
d'échec.

### API de la liste des dossiers (agent)

`GET /api/agent/dossiers` renvoie tous les dossiers, du plus récent au plus ancien (#10). Le paramètre `statut`
filtre sur un statut : `SOUMIS`, `OCR_EN_COURS`, `OCR_TERMINE` ou `OCR_ECHEC`. La réponse ne contient aucune donnée
d'identité et n'est jamais mise en cache (`Cache-Control: no-store`). Pas d'authentification (POC).

```bash
curl -s http://localhost:3000/api/agent/dossiers?statut=OCR_TERMINE
# [{"numero":"OCR-2026-000002","deposeLe":"2026-12-20","statut":"OCR_TERMINE","champsEnErreur":3,"causeEchec":null}]
```

- `champsEnErreur` : de 0 à 6 pour un dossier lu et comparé, `null` sinon (en attente, en cours, en échec, ou
  comparaison pas encore faite) ;
- `causeEchec` : cause d'un dossier `OCR_ECHEC`, `null` sinon ;
- statut inconnu, vide ou répété : `400` avec `{"erreurs":[{"champ":"statut","code":"STATUT_INCONNU"}]}` ;
- aucun dossier : `200` avec `[]`.

### API du détail d'un dossier (agent)

`GET /api/agent/dossiers/{numero}` renvoie la saisie d'un dossier et sa comparaison, telle qu'elle a été enregistrée
(figée, sans recalcul) (#11). La réponse **contient des données d'identité** : elle n'est jamais mise en cache
(`Cache-Control: no-store`), et aucune valeur n'est écrite dans les journaux (le numéro seul). Pas d'authentification
(POC). Le contrat complet est rejoué par le backend et le front : `docs/contrat-detail-dossier.json`.

```bash
curl -s http://localhost:3000/api/agent/dossiers/OCR-2026-000003
# {"numero":"OCR-2026-000003","deposeLe":"2026-12-19","statut":"OCR_TERMINE","causeEchec":null,"typePiece":"PNG",
#  "nomDUsage":"Martin","comparee":true,"champsEnErreur":3,"champs":[{"champ":"nomDeNaissance",
#  "valeurSaisie":"Dupont","valeurLue":"DUPONT","verdict":"CONFORME","motif":null}, …]}
```

- `champs` : les 6 champs comparés, dans l'ordre du formulaire ; `valeurSaisie` est la valeur normalisée à la
  saisie (dates en jj/mm/aaaa), `valeurLue` le texte brut lu, `null` si le champ n'a pas été lu ;
- sans comparaison (en attente, en cours, en échec, ou pas encore comparé) : `comparee` vaut `false`, et
  `champsEnErreur`, `valeurLue`, `verdict` et `motif` valent `null` ;
- numéro inconnu ou mal formé : `404` avec `{"erreurs":[{"champ":"numero","code":"DOSSIER_INCONNU"}]}` ;
- dossier `VALIDE` (#12) : `valideLe` (instant ISO 8601 UTC) et, sur chaque champ, `valeurRetenue` et `origine`
  (`SAISIE`, `LECTURE` ou `CORRECTION`) ; ces clés valent `null` tant que le dossier n'est pas validé. Un dossier
  validé garde sa comparaison, ou sa `causeEchec` s'il a été validé en contrôle manuel après un échec de lecture.

### API de validation d'un dossier (agent)

`POST /api/agent/dossiers/{numero}/validation` enregistre la décision de l'agent (#12) : pour chaque écart, la saisie,
la lecture ou une correction ; les champs conformes sont facultatifs (la saisie est retenue). Après un échec de
lecture, `controleManuelAtteste` doit valoir `true`. Contrat complet : `docs/contrat-validation-dossier.json`.

```bash
curl -s -X POST http://localhost:3000/api/agent/dossiers/OCR-2026-000003/validation \
  -H 'Content-Type: application/json' \
  -d '{"champs":[{"champ":"prenoms","retenue":"SAISIE"},
               {"champ":"lieuDeNaissance","retenue":"CORRECTION","correction":"Lyon 3e (69)"},
               {"champ":"numeroDocument","retenue":"LECTURE"}],
       "controleManuelAtteste":false}'
# 200 : le détail du dossier, statut VALIDE, avec valideLe, valeurRetenue et origine
```

- une date se corrige en `{"jour":"3","mois":"05","annee":"2034"}`, un texte en chaîne ;
- `400` par champ (`CorpsErreurs`) : codes de `docs/regles-saisie-identite.csv` (règles de date à la date de dépôt),
  `CHOIX_OBLIGATOIRE` (écart non tranché), `CHOIX_INATTENDU` (lecture ou correction sur un champ conforme, qui
  garde la saisie ; une correction y est acceptée si la saisie seule est refusée par les règles à la date de dépôt,
  sauf carte expirée au dépôt, toujours refusée en `DOCUMENT_EXPIRE`), `LECTURE_INDISPONIBLE`, `CONTROLE_MANUEL_OBLIGATOIRE` ;
- `400` `{"message":"Requête mal formée"}` : champ inconnu ou répété, retenue inconnue, correction absente, en trop
  ou du mauvais type ;
- `404` `DOSSIER_INCONNU` ; `409` `DOSSIER_DEJA_VALIDE` ou `DOSSIER_NON_VALIDABLE` (champ `statut`) ;
- `Cache-Control: no-store` ; aucune valeur dans les journaux. La liste accepte `?statut=VALIDE`.

`GET /api/agent/dossiers/{numero}/document` renvoie toujours une **image** de la pièce déposée : un JPEG ou un PNG
tel quel, un PDF (une seule page) rendu en PNG à 150 dpi par le backend. En-têtes : `Cache-Control: no-store`,
`X-Content-Type-Options: nosniff`, `Content-Disposition: inline`.

```bash
curl -s -o recto.png -w '%{http_code} %{content_type}\n' http://localhost:3000/api/agent/dossiers/OCR-2026-000003/document
# 200 image/png
```

- numéro inconnu ou mal formé : `404` `DOSSIER_INCONNU` ;
- fichier absent du stockage : `404` avec `{"erreurs":[{"champ":"document","code":"PIECE_INTROUVABLE"}]}` ;
- PDF impossible à rendre : `500`, sans détail ni contenu dans les journaux.

### Configuration

Les identifiants de la base sont des valeurs de démo, utilisées par défaut. Pour les changer, ou changer le port :

```bash
cp .env.example .env   # puis modifier .env, qui n'est pas versionné
```

La version de PostgreSQL est écrite une seule fois, dans `docker-compose.yml` : les tests d'intégration du backend
lisent la même image.

## Vérifier la démo de bout en bout

Avec la démo lancée (`docker compose up --build --wait`), les tests Playwright traversent front, backend et base :

```bash
cd e2e && npm ci && npx playwright install chromium && npm test
```

Voir [`e2e/README.md`](e2e/README.md). Node 24 (`.nvmrc` à la racine, partagé par `frontend/` et `e2e/`).

## Intégration continue

Un seul workflow, [`.github/workflows/ci.yml`](.github/workflows/ci.yml), et un seul check à exiger avant la fusion : **`ci-ok`**.

| Job | Lancé quand la PR touche |
| --- | --- |
| `changements` | toujours : liste les fichiers modifiés depuis la base de la PR ([`detecter-changements.sh`](.github/scripts/detecter-changements.sh), testé par son `.test.sh`) |
| `backend` | `backend/`, `docker-compose.yml` (image PostgreSQL des tests) |
| `frontend` | `frontend/` |
| `e2e` | `backend/`, `frontend/`, `e2e/`, un fichier compose : images construites et vérifiées, démo lancée, Playwright, puis backend arrêté (#35) ; traces en artefact si échec |
| `ci-ok` | toujours : échoue si un job lancé a échoué ou a été annulé ; un job sauté est accepté |

La CI elle-même (`.github/`), `.gitattributes` et `.nvmrc` lancent tout, comme chaque push sur `main` et chaque lancement manuel (`workflow_dispatch`, onglet Actions).
