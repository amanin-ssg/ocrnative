import { QueryClient } from "@tanstack/react-query";

/**
 * Cache des données serveur (TanStack Query).
 * Le port BackendGateway ne rejette jamais : pas de nouvel essai automatique.
 */
export function creerQueryClient() {
  return new QueryClient({ defaultOptions: { queries: { retry: false } } });
}
