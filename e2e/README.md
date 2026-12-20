# Tests de bout en bout

Tests de fumée Playwright (Chromium) qui traversent le front, le backend et la base réels de la démo
docker-compose. Ils ne lancent rien eux-mêmes : la démo doit déjà tourner.

Prérequis : Node 24 (`.nvmrc` à la racine du dépôt, `nvm use`).

```bash
# à la racine du dépôt
docker compose up --build --wait

cd e2e
npm ci
npx playwright install --with-deps chromium   # --with-deps : dépendances système (Linux, CI)
npm test
```

Si la démo ne répond pas, les tests s'arrêtent tout de suite avec un message qui l'indique.

| Commande                                      | Rôle                                                                                       |
| --------------------------------------------- | ------------------------------------------------------------------------------------------ |
| `npm test`                                    | scénarios de fumée et accessibilité (axe), démo complète                                   |
| `npm run test:backend-arrete`                 | après `docker compose stop backend` : l'indisponibilité est signalée en moins de 5 s (#35) |
| `npm run typecheck` / `lint` / `format:check` | TypeScript, ESLint (typescript-eslint, eslint-plugin-playwright), Prettier                 |

## Cible

`BASE_URL` (par défaut `http://localhost:3000`) choisit la démo testée, par exemple
`BASE_URL=http://localhost:3001 npm test` si `FRONT_PORT=3001`.

## Scénarios

| Fichier                         | Vérifie                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| ------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `tests/fumee.spec.ts`           | `/` mène à `/usager` avec « Service disponible » (front, back et base répondent) ; rechargement direct de `/agent` ; page inconnue ; `/actuator/env` en 404                                                                                                                                                                                                                                                                                                                                                                                                     |
| `tests/accessibilite.spec.ts`   | aucune violation axe sur `/usager`, `/agent` et la page 404, contrastes réels du DSFR compris (ce que jsdom ne peut pas vérifier)                                                                                                                                                                                                                                                                                                                                                                                                                               |
| `tests/backend-arrete.spec.ts`  | tag `@backend-arrete`, exclu de `npm test`                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| `tests/parcours-usager.spec.ts` | saisie au clavier jusqu'à l'étape 2, en 1280 et 320 px (US-5.6)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| `tests/depot-dossier.spec.ts`   | dépôt complet au clavier (US-6.6) : numéro affiché, dossier en base et pièce identique sur le volume `documents` ; lecture automatique (US-8.5) : `OCR_TERMINE` en 20 s au plus avec les 6 valeurs lues de `carte-conforme.png`, puis comparaison (US-9.4) : 0 écart pour `carte-conforme.png`, 3 écarts pour `carte-ecarts.png` saisie avec Marie, Louise (prénoms, lieu illisible, numéro) ; `carte-echec.png` en `OCR_ECHEC` (`DOCUMENT_NON_RECONNU`), sans comparaison ; PDF de 2 pages refusé ; 12 Mo refusé à l'écran et en 413 par nginx ; axe et 320 px |

`tests/depot-dossier.spec.ts` lit la base et le volume avec `docker compose exec` (fichier
`docker-compose.yml` de la racine) : il demande la démo docker compose, pas seulement une
`BASE_URL`. Les fichiers déposés sont synthétiques, jamais une vraie pièce d'identité : la carte
fictive de démo `demo/cartes/carte-conforme.png`, saisie avec l'identité de démo du README
(Dupont / Hélène, Louise…), et un PDF vide de deux pages (`fichiers/`). La démo doit
tourner sous le nom de projet par défaut (pas de `-p` ni de `COMPOSE_PROJECT_NAME`), sinon
`exec` ne trouve pas les conteneurs. Chaque exécution laisse ses dossiers en base et ses pièces
sur le volume (pas de purge) : `docker compose down -v` repart de zéro.

## En cas d'échec

Traces, captures et vidéos sont conservées uniquement pour les tests en échec, dans `test-results/` :

```bash
npx playwright show-trace test-results/<test>/trace.zip
```
