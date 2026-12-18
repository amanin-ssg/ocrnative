import { QueryClient } from "@tanstack/react-query";

/**
 * Cache des données serveur (TanStack Query), avec les options par défaut.
 * Chaque requête règle elle-même ce qui lui est propre (ex. `retry`).
 */
export function creerQueryClient() {
  return new QueryClient();
}
