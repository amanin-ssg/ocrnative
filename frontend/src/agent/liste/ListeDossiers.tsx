import { useEffect, useRef } from "react";
import { Link, useSearchParams } from "react-router";
import {
  estStatutDossier,
  type ResumeDossier,
  type StatutDossier,
} from "../../shared/dossiers/ConsultationDossiers";
import { PageTitle } from "../../shared/page/PageTitle";
import { FiltreStatut } from "./FiltreStatut";
import { compterDossiers, LIBELLES_STATUT } from "./libelles";
import { TableauDossiers } from "./TableauDossiers";
import { useDossiers } from "./useDossiers";

const TITRE = "Dossiers à vérifier – Espace agent";

/** Compte à gauche, « Actualiser la liste » à droite, l'un sous l'autre en 320 px. */
const ENTETE_DE_LISTE = {
  display: "flex",
  flexWrap: "wrap",
  gap: "0.75rem 1.5rem",
  alignItems: "center",
  justifyContent: "space-between",
} as const;

/** Statut filtré par l'adresse (`?statut=`) ; une valeur inconnue vaut « Tous les statuts ». */
function useStatutFiltre() {
  const [parametres, setParametres] = useSearchParams();
  const valeur = parametres.get("statut");
  const statut = estStatutDossier(valeur) ? valeur : undefined;
  const filtrer = (choix: StatutDossier | undefined) => {
    setParametres(choix === undefined ? {} : { statut: choix });
  };
  return [statut, filtrer] as const;
}

/** Page /agent : tableau des dossiers déposés (US-10.3), filtrable par statut (US-10.4). */
export function ListeDossiers() {
  const [statut, filtrer] = useStatutFiltre();
  const { data, refetch } = useDossiers(statut);
  const actualiser = () => void refetch();
  const enPanne = data?.issue === "panne";
  // Arrivée sur la liste, au retour d'un dossier compris (lien ou retour arrière) : le titre
  // annonce la page (#113). Un changement de filtre ne remonte pas la page : « Filtrer » garde
  // le focus.
  const titre = useRef<HTMLHeadingElement>(null);
  useEffect(() => {
    titre.current?.focus();
  }, []);

  return (
    <>
      <PageTitle>{enPanne ? `Erreur : ${TITRE}` : TITRE}</PageTitle>
      <h1 ref={titre} tabIndex={-1}>
        Dossiers à vérifier
      </h1>
      <p className="fr-text--lead">
        Ouvrez un dossier pour comparer la carte aux informations saisies par l'usager.
      </p>
      {/* Hors du chargement : le formulaire, et le focus sur « Filtrer », restent en place. */}
      <FiltreStatut statut={statut} filtrer={filtrer} />
      {data === undefined ? (
        <p role="status">Chargement de la liste des dossiers…</p>
      ) : data.issue === "panne" ? (
        <AlertePanne reessayer={actualiser} />
      ) : (
        <Dossiers dossiers={data.dossiers} statut={statut} actualiser={actualiser} />
      )}
    </>
  );
}

function Dossiers({
  dossiers,
  statut,
  actualiser,
}: {
  dossiers: readonly ResumeDossier[];
  statut: StatutDossier | undefined;
  actualiser: () => void;
}) {
  const precision = statut === undefined ? "" : ` « ${LIBELLES_STATUT[statut]} »`;
  const boutonActualiser = (
    <button type="button" className="fr-btn fr-btn--secondary fr-btn--sm" onClick={actualiser}>
      Actualiser la liste
    </button>
  );
  const afficherTout = statut !== undefined && (
    <p className="fr-mt-2w">
      <Link to="/agent">Afficher tous les dossiers</Link>
    </p>
  );
  if (dossiers.length === 0) {
    return (
      <>
        <div className="fr-alert fr-alert--info">
          <p className="fr-alert__title" role="status">
            {statut === undefined ? "Aucun dossier pour le moment" : `Aucun dossier${precision}`}
          </p>
          {statut === undefined && <p>Les dossiers déposés par les usagers apparaîtront ici.</p>}
        </div>
        {afficherTout}
        <p className="fr-mt-2w">{boutonActualiser}</p>
      </>
    );
  }
  return (
    <>
      <div className="fr-mb-2w" style={ENTETE_DE_LISTE}>
        <p role="status" className="fr-text--bold fr-mb-0">
          {compterDossiers(dossiers.length)}
          {precision}
        </p>
        {boutonActualiser}
      </div>
      <TableauDossiers
        dossiers={dossiers}
        legende={
          statut === undefined
            ? "Dossiers déposés, du plus récent au plus ancien"
            : `Dossiers${precision}, du plus récent au plus ancien`
        }
      />
      {afficherTout}
    </>
  );
}

function AlertePanne({ reessayer }: { reessayer: () => void }) {
  return (
    <div className="fr-alert fr-alert--error" role="alert">
      <h2 className="fr-alert__title">La liste des dossiers n'a pas pu être chargée</h2>
      <p>Le service ne répond pas. Réessayez dans quelques instants.</p>
      <button type="button" className="fr-btn fr-mt-2w" onClick={reessayer}>
        Réessayer
      </button>
    </div>
  );
}
