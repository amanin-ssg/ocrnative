import { useQuery } from "@tanstack/react-query";
import type { StatutDossier } from "../../shared/dossiers/ConsultationDossiers";
import { useConsultationDossiers } from "../../shared/dossiers/useConsultationDossiers";

/**
 * Liste des dossiers, chargée à l'ouverture de la page puis seulement à la demande de l'agent
 * (« Actualiser la liste », « Réessayer ») : pas de rafraîchissement automatique (RGESN).
 */
export function useDossiers(statut: StatutDossier | undefined) {
  const consultation = useConsultationDossiers();
  return useQuery({
    queryKey: ["agent", "dossiers", statut ?? "tous"],
    queryFn: () => consultation.lister(statut),
    // Le port ne rejette jamais : une panne est une réponse, l'agent choisit de réessayer.
    retry: false,
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
