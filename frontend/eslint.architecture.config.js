import { defineConfig } from "eslint/config";
import tseslint from "typescript-eslint";

/**
 * Règle d'architecture (US-3.4) : aucun appel réseau hors de l'adaptateur HTTP.
 * Les composants passent par le port BackendGateway.
 */
const APPELS_RESEAU = ["fetch", "XMLHttpRequest", "WebSocket", "EventSource"];
const MESSAGE =
  "Appel réseau interdit hors de src/shared/adapters/http : passer par le port BackendGateway (useBackendGateway).";

export default defineConfig(
  {
    files: ["**/*.{ts,tsx}"],
    languageOptions: { parser: tseslint.parser },
    // déclaré pour que les directives eslint-disable des règles TypeScript restent valides
    plugins: { "@typescript-eslint": tseslint.plugin },
    linterOptions: { reportUnusedDisableDirectives: "off" },
    rules: {
      "no-restricted-globals": [
        "error",
        ...APPELS_RESEAU.map((name) => ({ name, message: MESSAGE })),
      ],
      "no-restricted-properties": [
        "error",
        ...["window", "globalThis", "self"].flatMap((object) =>
          APPELS_RESEAU.map((property) => ({ object, property, message: MESSAGE })),
        ),
      ],
    },
  },
  {
    files: ["**/src/shared/adapters/http/**"],
    rules: { "no-restricted-globals": "off", "no-restricted-properties": "off" },
  },
);
