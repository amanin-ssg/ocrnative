# Frontend OcérisationNative

React + Vite + TypeScript (strict), design système de l'État (DSFR) via [`@codegouvfr/react-dsfr`](https://react-dsfr.codegouv.studio/).

## Prérequis

Node 24 LTS (voir le `.nvmrc` à la racine du dépôt, `nvm use`) ou plus récent : `engines` impose `>=24` et `engine-strict` refuse les versions antérieures.

## Commandes

| Commande            | Rôle                                                                                                                          |
| ------------------- | ----------------------------------------------------------------------------------------------------------------------------- |
| `npm ci`            | installe les dépendances et copie les ressources DSFR dans `public/dsfr`                                                      |
| `npm run dev`       | serveur de développement ; `/api` et `/actuator` sont transmis au backend (`BACKEND_URL`, par défaut `http://localhost:8080`) |
| `npm test`          | tests Vitest : projet `interface` (jsdom, Testing Library, vitest-axe, MSW) et projet `architecture` (règles ci-dessous)      |
| `npm run lint:deps` | règles d'architecture : dependency-cruiser puis ESLint (`eslint.architecture.config.js`)                                      |
| `npm run build`     | contrôle de types puis build de production                                                                                    |

## Intégration continue

Le job `frontend` de `.github/workflows/ci.yml` tourne sur chaque PR qui touche `frontend/` : installation, types, lint, mise en forme, dépendances, tests puis build, une étape par contrôle pour que la CI nomme celui qui échoue. `eslint.config.js` importe `eslint.architecture.config.js` : une seule source pour les règles d'architecture.

## Image Docker (nginx)

`frontend/Dockerfile` construit l'application sur Node 24, puis la sert avec `nginx-unprivileged` (non root, port 8080).
La configuration `nginx/default.conf.template` est rendue au démarrage : `BACKEND_ORIGIN` (défaut `http://backend:8080`).

- **repli SPA** : toute adresse inconnue sert `index.html`, et l'application affiche sa page 404 (« soft 404 », code 200, assumé pour le POC) ;
- **proxy** : `/api/` et **uniquement** `/actuator/health` vers le backend ; le reste de `/actuator` répond 404 ;
- **cache** : `index.html` en `no-cache`, `/assets/` (noms hachés) en `immutable` 1 an, `/dsfr/` 7 jours ; un fichier statique absent répond 404 ;
- **en-têtes** : `nosniff`, `Referrer-Policy: same-origin`, `X-Frame-Options: DENY`, version de nginx masquée ; gzip ;
- **CSP à étudier** : non posée pour le POC, react-dsfr injectant un script de thème ;
- `client_max_body_size` sera fixé avec la règle métier du dépôt (#6).

```bash
frontend/docker/verifier-image.sh   # image lancée seule, backend injoignable : /api et /actuator/health en 502
```

## Ressources DSFR et `index.html`

- `public/dsfr/` est copié à chaque installation (`postinstall`) et n'est pas versionné ; `public/` est gardé dans git par `.gitkeep`, sans quoi la copie échoue sur un clone propre.
- Ces scripts réécrivent les liens de `index.html` : `?v=<version DSFR>` (`postinstall`) et `?hash=…` sur `icons.min.css` (`predev`, `prebuild`, qui ne gardent que les icônes utilisées). La version versionnée est déjà à jour : `npm ci` puis `npm run build` laissent l'arbre propre. Un diff sur `index.html` n'apparaît qu'après une montée de version du DSFR ou l'usage d'une nouvelle icône ; il faut alors le committer.

## Organisation

- `src/routes.tsx` : arbre des routes (React Router, mode SPA), partagé par l'application et les tests
- `src/shared/` : mise en page commune, briques transverses
- `src/usager/`, `src/agent/` : un dossier par espace
- `src/test/` : configuration et utilitaires de test (`renderRoute` rend l'application à une adresse donnée, avec un faux backend en mémoire par défaut)

## Ports et adaptateurs

- **Port** `src/shared/backend/BackendGateway.ts` : seule porte vers le backend, injectée par `BackendGatewayProvider` et lue par `useBackendGateway()`.
- **Adaptateurs** `src/shared/adapters/` : `http/` (`fetch`, seul endroit autorisé) et `memoire/` (faux pour les tests). Les deux passent la même suite de contrat (`src/test/contrats/backendGatewayContract.ts`).
- **Racine de composition** `src/main.tsx` : seul fichier de l'application qui choisit un adaptateur.

Règles vérifiées par `npm run lint:deps` :

| Règle                                                                                           | Outil              |
| ----------------------------------------------------------------------------------------------- | ------------------ |
| pas de `fetch`, `XMLHttpRequest`, `WebSocket`, `EventSource` hors de `src/shared/adapters/http` | ESLint             |
| `usager` et `agent` indépendants l'un de l'autre                                                | dependency-cruiser |
| `shared` ne dépend d'aucun espace                                                               | dependency-cruiser |
| les composants n'importent pas d'adaptateur (sauf `main.tsx` et les tests)                      | dependency-cruiser |
| pas de dépendance circulaire                                                                    | dependency-cruiser |

`architecture/architecture.test.ts` vérifie que chaque règle passe sur `src` et échoue, en nommant le fichier, sur les fixtures fautives de `architecture/fixtures`.

## Conventions de test

- TDD : commit rouge puis commit vert
- Requêtes Testing Library par rôle ou libellé, jamais par classe CSS
- Chaque page passe `axe` sans violation
