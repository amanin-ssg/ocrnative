import type { ResumeDossier } from "../../shared/dossiers/ConsultationDossiers";
import { PageTitle } from "../../shared/page/PageTitle";
import { compterDossiers } from "./libelles";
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

/** Page /agent : tableau des dossiers déposés (US-10.3). */
export function ListeDossiers() {
  const { data, refetch } = useDossiers();
  const actualiser = () => void refetch();
  const enPanne = data?.issue === "panne";

  return (
    <>
      <PageTitle>{enPanne ? `Erreur : ${TITRE}` : TITRE}</PageTitle>
      <h1>Dossiers à vérifier</h1>
      <p className="fr-text--lead">
        Ouvrez un dossier pour comparer la carte aux informations saisies par l'usager.
      </p>
      {data === undefined ? (
        <p role="status">Chargement de la liste des dossiers…</p>
      ) : data.issue === "panne" ? (
        <AlertePanne reessayer={actualiser} />
      ) : (
        <Dossiers dossiers={data.dossiers} actualiser={actualiser} />
      )}
    </>
  );
}

function Dossiers({
  dossiers,
  actualiser,
}: {
  dossiers: readonly ResumeDossier[];
  actualiser: () => void;
}) {
  const boutonActualiser = (
    <button type="button" className="fr-btn fr-btn--secondary fr-btn--sm" onClick={actualiser}>
      Actualiser la liste
    </button>
  );
  if (dossiers.length === 0) {
    return (
      <>
        <div className="fr-alert fr-alert--info fr-mt-3w">
          <p className="fr-alert__title" role="status">
            Aucun dossier pour le moment
          </p>
          <p>Les dossiers déposés par les usagers apparaîtront ici.</p>
        </div>
        <p className="fr-mt-2w">{boutonActualiser}</p>
      </>
    );
  }
  return (
    <>
      <div className="fr-mt-3w fr-mb-2w" style={ENTETE_DE_LISTE}>
        <p role="status" className="fr-text--bold fr-mb-0">
          {compterDossiers(dossiers.length)}
        </p>
        {boutonActualiser}
      </div>
      <TableauDossiers dossiers={dossiers} />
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
