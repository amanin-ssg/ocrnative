# Frontend OcérisationNative

React + Vite + TypeScript (strict), design système de l'État (DSFR) via [`@codegouvfr/react-dsfr`](https://react-dsfr.codegouv.studio/).

## Prérequis

Node 24 LTS (voir `.nvmrc`, `nvm use`) ou plus récent : `engines` impose `>=24` et `engine-strict` refuse les versions antérieures.

## Commandes

| Commande | Rôle |
| --- | --- |
| `npm ci` | installe les dépendances et copie les ressources DSFR dans `public/dsfr` |
| `npm run dev` | serveur de développement |
| `npm test` | tests Vitest + Testing Library + vitest-axe |
| `npm run build` | contrôle de types puis build de production |

## Ressources DSFR et `index.html`

- `public/dsfr/` est copié à chaque installation (`postinstall`) et n'est pas versionné ; `public/` est gardé dans git par `.gitkeep`, sans quoi la copie échoue sur un clone propre.
- Ces scripts réécrivent les liens de `index.html` : `?v=<version DSFR>` (`postinstall`) et `?hash=…` sur `icons.min.css` (`predev`, `prebuild`, qui ne gardent que les icônes utilisées). La version versionnée est déjà à jour : `npm ci` puis `npm run build` laissent l'arbre propre. Un diff sur `index.html` n'apparaît qu'après une montée de version du DSFR ou l'usage d'une nouvelle icône ; il faut alors le committer.

## Organisation

- `src/routes.tsx` : arbre des routes (React Router, mode SPA), partagé par l'application et les tests
- `src/shared/` : mise en page commune, briques transverses
- `src/usager/`, `src/agent/` : un dossier par espace
- `src/test/` : configuration et utilitaires de test (`renderRoute` rend l'application à une adresse donnée)

## Conventions de test

- TDD : commit rouge puis commit vert
- Requêtes Testing Library par rôle ou libellé, jamais par classe CSS
- Chaque page passe `axe` sans violation
