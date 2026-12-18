import js from "@eslint/js";
import prettier from "eslint-config-prettier";
import reactHooks from "eslint-plugin-react-hooks";
import reactRefresh from "eslint-plugin-react-refresh";
import { defineConfig, globalIgnores } from "eslint/config";
import globals from "globals";
import tseslint from "typescript-eslint";
import architecture from "./eslint.architecture.config.js";

/**
 * Configuration ESLint principale (US-3.6, `npm run lint`).
 * Elle reprend les règles d'architecture (`eslint.architecture.config.js`),
 * également lancées seules par `npm run lint:deps` : une seule source de vérité.
 */
export default defineConfig(
  globalIgnores(["dist", "coverage", "public/dsfr", "architecture/fixtures"]),
  {
    files: ["**/*.{ts,tsx}"],
    extends: [
      js.configs.recommended,
      tseslint.configs.strictTypeChecked,
      tseslint.configs.stylisticTypeChecked,
      reactHooks.configs.flat["recommended-latest"],
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      ecmaVersion: 2023,
      globals: globals.browser,
      parserOptions: {
        projectService: true,
        tsconfigRootDir: import.meta.dirname,
      },
    },
    rules: {
      // `type` et `interface` sont tous deux admis (les props sont des `type`).
      "@typescript-eslint/consistent-type-definitions": "off",
      // `() => expect(…)` reste lisible dans les tests.
      "@typescript-eslint/no-confusing-void-expression": ["error", { ignoreArrowShorthand: true }],
    },
  },
  {
    files: ["**/*.js"],
    extends: [js.configs.recommended],
    languageOptions: { globals: globals.node },
  },
  architecture,
  // désactive les règles de mise en forme : Prettier s'en charge
  prettier,
);
