import { defineConfig, devices } from "@playwright/test";

/** Adresse de la démo à tester ; par défaut, la démo docker-compose. */
export const BASE_URL = process.env.BASE_URL ?? "http://localhost:3000";

/**
 * Tests de bout en bout contre une démo déjà lancée (pas de `webServer`) :
 * `docker compose up --build --wait` à la racine, puis `npm test`.
 */
export default defineConfig({
  testDir: "./tests",
  globalSetup: "./global-setup.ts",
  forbidOnly: !!process.env.CI,
  retries: 0,
  reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL: BASE_URL,
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
    video: "retain-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
});
