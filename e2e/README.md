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

| Fichier                        | Vérifie                                                                                                                                                     |
| ------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `tests/fumee.spec.ts`          | `/` mène à `/usager` avec « Service disponible » (front, back et base répondent) ; rechargement direct de `/agent` ; page inconnue ; `/actuator/env` en 404 |
| `tests/accessibilite.spec.ts`  | aucune violation axe sur `/usager`, contrastes réels du DSFR compris (ce que jsdom ne peut pas vérifier)                                                    |
| `tests/backend-arrete.spec.ts` | tag `@backend-arrete`, exclu de `npm test`                                                                                                                  |

Les parcours métier viendront avec #6 et #12.

## En cas d'échec

Traces, captures et vidéos sont conservées uniquement pour les tests en échec, dans `test-results/` :

```bash
npx playwright show-trace test-results/<test>/trace.zip
```
