import { Alert } from "@codegouvfr/react-dsfr/Alert";
import { Badge } from "@codegouvfr/react-dsfr/Badge";
import { useEtatDuService } from "./useEtatDuService";

/**
 * Indique si le service fonctionne, avant de commencer une démarche.
 * - vérification et disponibilité : zone `status`, annoncée sans interrompre ;
 * - panne : alerte DSFR `alert`, annoncée immédiatement.
 */
export function IndicateurService() {
  const { data: etat } = useEtatDuService();

  if (etat === "indisponible" || etat === "injoignable") {
    return (
      <Alert
        severity="error"
        small
        description="Service momentanément indisponible. Réessayez dans quelques minutes."
      />
    );
  }

  return (
    <div role="status">
      {etat === "disponible" ? (
        <Badge severity="success" small>
          Service disponible
        </Badge>
      ) : (
        <p className="fr-text--sm fr-mb-0">Vérification du service…</p>
      )}
    </div>
  );
}
