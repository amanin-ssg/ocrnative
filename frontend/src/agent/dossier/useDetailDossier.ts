import { useQuery } from "@tanstack/react-query";
import { useConsultationDossier } from "../../shared/dossiers/useConsultationDossier";

/**
 * Détail d'un dossier, chargé à l'ouverture de la page puis seulement à la demande de l'agent
 * (« Actualiser », « Réessayer ») : ni intervalle, ni rechargement au retour sur l'onglet (RGESN).
 */
export function useDetailDossier(numero: string) {
  const consultation = useConsultationDossier();
  return useQuery({
    queryKey: ["agent", "dossier", numero],
    queryFn: () => consultation.consulter(numero),
    // Le port ne rejette jamais : une panne est une réponse, l'agent choisit de réessayer.
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
