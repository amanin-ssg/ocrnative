import { useEffect, useRef } from "react";
import { Link, useLocation, useParams } from "react-router";
import { PageNonTrouvee } from "../../shared/erreur/PageNonTrouvee";
import { PageTitle } from "../../shared/page/PageTitle";
import { adresseDeRetour } from "./retourALaListe";

const NUMERO_DE_DOSSIER = /^OCR-\d{4}-\d{6}$/;

/**
 * Page d'un dossier (US-10.5) : emplacement du détail, qui relève de #11. Un numéro mal
 * formé mène à « Page non trouvée » ; un numéro inconnu sera traité par #11.
 */
export function DossierPage() {
  const { numero = "" } = useParams();
  if (!NUMERO_DE_DOSSIER.test(numero)) return <PageNonTrouvee />;
  return <EmplacementDuDossier numero={numero} />;
}

function EmplacementDuDossier({ numero }: { numero: string }) {
  const { state } = useLocation() as { state: unknown };
  const titre = useRef<HTMLHeadingElement>(null);
  // Le titre reçoit le focus à l'arrivée : changement de page annoncé (RGAA 12.7).
  useEffect(() => {
    titre.current?.focus();
  }, [numero]);

  return (
    <>
      <PageTitle>{`Dossier ${numero} – Espace agent`}</PageTitle>
      <p className="fr-mb-2w">
        <Link
          to={adresseDeRetour(state)}
          className="fr-link fr-icon-arrow-left-line fr-link--icon-left"
        >
          Retour à la liste des dossiers
        </Link>
      </p>
      <h1 ref={titre} tabIndex={-1}>
        Dossier {numero}
      </h1>
      <p className="fr-text--sm fr-text-mention--grey">
        Le document et la comparaison des informations s'afficheront ici.
      </p>
    </>
  );
}
