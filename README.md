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
