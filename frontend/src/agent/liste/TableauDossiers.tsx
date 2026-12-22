import { Link, useLocation } from "react-router";
import type { RetourALaListe } from "../dossier/retourALaListe";
import type { ResumeDossier } from "../../shared/dossiers/ConsultationDossiers";
import {
  CHAMPS_COMPARES,
  formaterDateDeDepot,
  LIBELLES_CAUSE,
  LIBELLES_STATUT,
  SEVERITE_STATUT,
} from "./libelles";

/** Tableau de données DSFR : seul le tableau défile dans son cadre en 320 px. */
export function TableauDossiers({
  dossiers,
  legende,
}: {
  dossiers: readonly ResumeDossier[];
  legende: string;
}) {
  return (
    <div className="fr-table">
      <div className="fr-table__wrapper">
        {/* Positionné : les textes fr-sr-only (absolus) restent dans le cadre qui défile. */}
        <div className="fr-table__container" style={{ position: "relative" }}>
          <div className="fr-table__content">
            <table>
              <caption>{legende}</caption>
              <thead>
                <tr>
                  <th scope="col">Numéro</th>
                  <th scope="col">Déposé le</th>
                  <th scope="col">Statut</th>
                  <th scope="col">Champs en erreur</th>
                </tr>
              </thead>
              <tbody>
                {dossiers.map((dossier) => (
                  <LigneDossier key={dossier.numero} dossier={dossier} />
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}

function LigneDossier({ dossier }: { dossier: ResumeDossier }) {
  // La page du dossier ramène à cette liste, filtre compris.
  const { pathname, search } = useLocation();
  const retour: RetourALaListe = { retour: `${pathname}${search}` };
  return (
    <tr>
      <th scope="row">
        <Link to={`/agent/dossiers/${dossier.numero}`} state={retour}>
          {dossier.numero}
        </Link>
      </th>
      <td>{formaterDateDeDepot(dossier.deposeLe)}</td>
      <td>
        <Statut dossier={dossier} />
      </td>
      <td>
        <ChampsEnErreur dossier={dossier} />
      </td>
    </tr>
  );
}

function Statut({ dossier: { statut, causeEchec } }: { dossier: ResumeDossier }) {
  return (
    <>
      <span className={`fr-badge fr-badge--sm fr-badge--no-icon ${SEVERITE_STATUT[statut]}`}>
        {LIBELLES_STATUT[statut]}
      </span>
      {causeEchec !== null && (
        <span className="fr-hint-text fr-mt-1v">Cause : {LIBELLES_CAUSE[causeEchec]}</span>
      )}
    </>
  );
}

function ChampsEnErreur({ dossier: { causeEchec, champsEnErreur } }: { dossier: ResumeDossier }) {
  if (champsEnErreur === null) {
    return (
      <>
        <span aria-hidden="true">–</span>
        <span className="fr-sr-only">
          {causeEchec !== null ? "non comparé" : "pas encore comparé"}
        </span>
      </>
    );
  }
  const texte = `${String(champsEnErreur)} sur ${String(CHAMPS_COMPARES)}`;
  if (champsEnErreur === 0) return <>{texte}</>;
  return (
    <span className="fr-text--bold" style={{ color: "var(--text-default-error)" }}>
      <span className="fr-icon-error-fill fr-icon--sm fr-mr-1v" aria-hidden="true" />
      {texte}
    </span>
  );
}
