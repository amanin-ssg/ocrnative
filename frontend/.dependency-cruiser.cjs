/**
 * Règles d'architecture du front (US-3.4), lancées par `npm run lint:deps`.
 * Les chemins acceptent un préfixe pour s'appliquer aussi aux fixtures
 * fautives de `architecture/fixtures`, qui prouvent que chaque règle échoue.
 * L'interdiction de `fetch` hors des adaptateurs est portée par ESLint
 * (eslint.architecture.config.js) : un appel global n'est pas une dépendance.
 */
/** @type {import('dependency-cruiser').IConfiguration} */
module.exports = {
  forbidden: [
    {
      name: "usager-independant-de-agent",
      comment: "L'espace usager ne dépend pas de l'espace agent : passer par src/shared.",
      severity: "error",
      from: { path: "(^|/)src/usager/" },
      to: { path: "(^|/)src/agent/" },
    },
    {
      name: "agent-independant-de-usager",
      comment: "L'espace agent ne dépend pas de l'espace usager : passer par src/shared.",
      severity: "error",
      from: { path: "(^|/)src/agent/" },
      to: { path: "(^|/)src/usager/" },
    },
    {
      name: "shared-independant-des-espaces",
      comment: "Le socle partagé ne connaît aucun espace.",
      severity: "error",
      from: { path: "(^|/)src/shared/" },
      to: { path: "(^|/)src/(usager|agent)/" },
    },
    {
      name: "composants-sans-adaptateur",
      comment:
        "Les composants ne connaissent que le port BackendGateway. Seuls main.tsx (racine de composition) et les tests choisissent un adaptateur.",
      severity: "error",
      from: {
        path: "(^|/)src/",
        pathNot: [
          "(^|/)src/main\\.tsx$",
          "(^|/)src/test/",
          "\\.test\\.tsx?$",
          "(^|/)src/shared/adapters/",
        ],
      },
      to: { path: "(^|/)src/shared/adapters/" },
    },
    {
      name: "pas-de-cycle",
      severity: "error",
      from: {},
      to: { circular: true },
    },
  ],
  options: {
    doNotFollow: { path: "node_modules" },
    // compte aussi les imports de types (import type …)
    tsPreCompilationDeps: true,
    tsConfig: { fileName: "tsconfig.app.json" },
  },
};
