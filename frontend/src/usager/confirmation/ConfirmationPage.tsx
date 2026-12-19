import { useId } from "react";
import { Link, Navigate } from "react-router";
import { PageTitle } from "../../shared/page/PageTitle";
import { useParcoursUsager } from "../parcours/useParcoursUsager";
import { useTitreFocalise } from "../parcours/useTitreFocalise";

/**
 * Fin du parcours usager (US-6.5, maquette « 8. Confirmation ») : le numéro du dossier déposé.
 * Le POC n'offre pas de suivi : on ne le promet pas. Sans dossier déposé, renvoie à l'étape 1.
 */
export function ConfirmationPage() {
  const { numeroDepose } = useParcoursUsager();
  const titre = useTitreFocalise<HTMLHeadingElement>();
  const ensuiteId = useId();
  if (numeroDepose === undefined) return <Navigate to="/usager" replace />;

  return (
    <>
      <PageTitle>Dossier envoyé – Espace usager</PageTitle>
      <h1 ref={titre} tabIndex={-1}>
        Dossier envoyé
      </h1>
      <div className="fr-alert fr-alert--success fr-mb-4w">
        <p className="fr-alert__title">Votre dossier est enregistré sous le numéro</p>
        <p className="fr-h5 fr-mb-1w" style={{ whiteSpace: "nowrap" }}>
          {numeroDepose}
        </p>
        <p>Conservez ce numéro : il identifie votre dossier.</p>
      </div>
      <section aria-labelledby={ensuiteId} className="fr-mb-4w">
        <h2 id={ensuiteId} className="fr-h4">
          Et ensuite ?
        </h2>
        <ol>
          <li>La photo de votre carte est lue automatiquement.</li>
          <li>Un agent compare cette lecture avec les informations que vous avez saisies.</li>
          <li>Il valide votre dossier ou corrige les écarts.</li>
        </ol>
      </section>
      <p>
        <Link to="/usager" className="fr-link">
          Revenir à l'accueil de l'espace usager
        </Link>
      </p>
    </>
  );
}
