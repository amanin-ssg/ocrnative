/// <reference types="vitest/config" />
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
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
    ],
  },
});
