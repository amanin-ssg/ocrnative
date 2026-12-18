import { QueryClient } from "@tanstack/react-query";

/** Client neuf par test, sans nouvel essai : un échec se voit tout de suite. */
export function creerQueryClientDeTest() {
  return new QueryClient({ defaultOptions: { queries: { retry: false } } });
}
