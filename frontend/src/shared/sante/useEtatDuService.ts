import { useQuery } from "@tanstack/react-query";
import { useBackendGateway } from "../backend/BackendGatewayContext";

/** Intervalle de rafraîchissement de l'état du service. */
export const RAFRAICHISSEMENT_SANTE_MS = 30_000;

/** État du service, vérifié au chargement puis toutes les 30 secondes. */
export function useEtatDuService() {
  const gateway = useBackendGateway();
  return useQuery({
    queryKey: ["sante"],
    queryFn: () => gateway.etatDuService(),
    refetchInterval: RAFRAICHISSEMENT_SANTE_MS,
    // Le port ne rejette jamais : une panne est une réponse, pas un échec à réessayer.
    retry: false,
  });
}
