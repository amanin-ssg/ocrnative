/// <reference types="vitest/config" />
import { defineConfig, loadEnv, searchForWorkspaceRoot } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig(({ mode }) => {
  // Adresse du backend Spring Boot en développement (surchargée par BACKEND_URL).
  const { BACKEND_URL: backend = "http://localhost:8080" } = loadEnv(mode, process.cwd(), "");

  return {
    plugins: [react()],
    server: {
      // La table unique des règles (docs/) est hors de frontend/ : seul ce fichier est autorisé,
      // pour le contrat front / back que les tests importent en `?raw` (fs.strict par défaut).
      fs: {
        allow: [searchForWorkspaceRoot(process.cwd()), "../docs/regles-saisie-identite.csv"],
      },
      // Même origine pour le navigateur : pas de CORS. nginx fera de même dans docker-compose (#4).
      proxy: {
        "/api": backend,
        "/actuator": backend,
      },
    },
    test: {
      projects: [
        {
          extends: true,
          test: {
            name: "interface",
            include: ["src/**/*.test.{ts,tsx}"],
            environment: "jsdom",
            setupFiles: ["./src/test/setup.ts"],
            css: false,
          },
        },
        {
          test: {
            name: "architecture",
            include: ["architecture/**/*.test.ts"],
            environment: "node",
            // lance dependency-cruiser et ESLint en sous-processus
            testTimeout: 30_000,
          },
        },
        {
          test: {
            name: "outils",
            include: ["scripts/**/*.test.ts"],
            environment: "node",
          },
        },
      ],
    },
  };
});
