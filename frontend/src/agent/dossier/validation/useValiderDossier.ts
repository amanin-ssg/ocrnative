import { useMutation, useQueryClient } from "@tanstack/react-query";
import type {
  DemandeDeValidation,
  ResultatValidation,
} from "../../../shared/dossiers/ValidationDossier";
import { useValidationDossier } from "../../../shared/dossiers/useValidationDossier";

/**
 * Envoi de la validation (US-12.5). Le détail validé remplace celui du cache ; la liste est
 * invalidée (statut et filtre « Validé ») ; après un 409 ou un 404, le détail est relu.
 */
export function useValiderDossier(numero: string) {
  const validation = useValidationDossier();
  const client = useQueryClient();
  return useMutation({
    mutationFn: (demande: DemandeDeValidation) => validation.valider(numero, demande),
    // Le port ne rejette jamais : une panne est une réponse, l'agent choisit de réessayer.
    retry: false,
    onSuccess: async (resultat: ResultatValidation) => {
      if (resultat.issue === "valide") {
        client.setQueryData(["agent", "dossier", numero], {
          issue: "detail",
          dossier: resultat.dossier,
        });
        await client.invalidateQueries({ queryKey: ["agent", "dossiers"] });
      }
      if (
        resultat.issue === "dejaValide" ||
        resultat.issue === "nonValidable" ||
        resultat.issue === "inconnu"
      ) {
        await client.invalidateQueries({ queryKey: ["agent", "dossier", numero] });
        await client.invalidateQueries({ queryKey: ["agent", "dossiers"] });
      }
    },
  });
}
