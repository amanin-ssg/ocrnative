import { useQuery } from "@tanstack/react-query";
import { useConsultationDossier } from "../../shared/dossiers/useConsultationDossier";

/**
 * Recto déposé, téléchargé une fois à l'ouverture de la page (RGESN) : la fenêtre « Agrandir »
 * réutilise la même image. Il n'est gardé en cache que tant que la page l'affiche.
 */
export function useDocumentDuDossier(numero: string) {
  const consultation = useConsultationDossier();
  return useQuery({
    queryKey: ["agent", "dossier", numero, "document"],
    queryFn: () => consultation.document(numero),
    // Une pièce déposée ne change pas ; une panne se réessaie à la demande de l'agent.
    staleTime: Infinity,
    gcTime: 0,
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
