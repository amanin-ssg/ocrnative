import { Alert } from "@codegouvfr/react-dsfr/Alert";
import { Badge } from "@codegouvfr/react-dsfr/Badge";
import { useEtatDuService } from "./useEtatDuService";

/**
 * Indique si le service fonctionne, avant de commencer une démarche.
 * - vérification et disponibilité : zone `status` toujours présente, dont seul le
 *   contenu change (une région insérée déjà remplie n'est pas toujours annoncée) ;
 * - panne : alerte DSFR `alert`, annoncée dès son insertion.
 */
export function IndicateurService() {
  const { data: etat } = useEtatDuService();
  const enPanne = etat === "indisponible" || etat === "injoignable";

  return (
    <>
      <div role="status">
        {etat === undefined && <p className="fr-text--sm fr-mb-0">Vérification du service…</p>}
        {etat === "disponible" && (
          <Badge severity="success" small>
            Service disponible
          </Badge>
        )}
      </div>
      {enPanne && (
        <Alert
          severity="error"
          small
          description="Service momentanément indisponible. Réessayez dans quelques minutes."
        />
      )}
    </>
  );
}
