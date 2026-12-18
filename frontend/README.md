# Frontend OcérisationNative

React + Vite + TypeScript (strict), design système de l'État (DSFR) via [`@codegouvfr/react-dsfr`](https://react-dsfr.codegouv.studio/).

## Prérequis

Node 24 LTS (voir `.nvmrc`, `nvm use`). `engine-strict` refuse les autres versions.

## Commandes

| Commande | Rôle |
| --- | --- |
| `npm ci` | installe les dépendances et copie les ressources DSFR dans `public/dsfr` |
| `npm run dev` | serveur de développement |
| `npm test` | tests Vitest + Testing Library + vitest-axe |
| `npm run build` | contrôle de types puis build de production |

## Organisation

- `src/routes.tsx` : arbre des routes (React Router, mode SPA), partagé par l'application et les tests
- `src/shared/` : mise en page commune, briques transverses
- `src/usager/`, `src/agent/` : un dossier par espace
- `src/test/` : configuration et utilitaires de test (`renderRoute` rend l'application à une adresse donnée)

## Conventions de test

- TDD : commit rouge puis commit vert
- Requêtes Testing Library par rôle ou libellé, jamais par classe CSS
- Chaque page passe `axe` sans violation
