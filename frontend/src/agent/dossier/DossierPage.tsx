import { useCallback, useEffect, useRef, useState, type ReactNode, type RefObject } from "react";
import { Link, useLocation, useParams } from "react-router";
import type { DetailDossier } from "../../shared/dossiers/ConsultationDossier";
import { PageNonTrouvee } from "../../shared/erreur/PageNonTrouvee";
import { PageTitle } from "../../shared/page/PageTitle";
import {
  formaterDateDeDepot,
  LIBELLES_CAUSE,
  LIBELLES_STATUT,
  SEVERITE_STATUT,
} from "../liste/libelles";
import { DecisionDeLAgent } from "./decision/DecisionDeLAgent";
import { DocumentDuDossier } from "./DocumentDuDossier";
import "./DossierPage.css";
import { syntheseDesEcarts } from "./libellesDuDetail";
import { adresseDeRetour } from "./retourALaListe";
import {
  TableauDeComparaison,
  TableauDesSaisies,
  TableauDesValeursRetenues,
} from "./TableauDuDossier";
import { valeursAConfirmer } from "./decision/decision";
import { AlerteDeValidation } from "./validation/AlerteDeValidation";
import { FenetreDeConfirmation } from "./validation/FenetreDeConfirmation";
import { useValidationDuDossier } from "./validation/useValidationDuDossier";
import { useDetailDossier } from "./useDetailDossier";

const NUMERO_DE_DOSSIER = /^OCR-\d{4}-\d{6}$/;

/**
 * Page d'un dossier (US-11.4) : comparaison figée champ par champ, ou saisies seules tant
 * qu'il n'y a pas de comparaison. Un numéro mal formé mène à « Page non trouvée ».
 */
export function DossierPage() {
  const { numero = "" } = useParams();
  if (!NUMERO_DE_DOSSIER.test(numero)) return <PageNonTrouvee />;
  return <Dossier numero={numero} />;
}

function Dossier({ numero }: { numero: string }) {
  const { data, refetch } = useDetailDossier(numero);
  // « Actualiser » et « Réessayer » disparaissent quand le rechargement aboutit (#126).
  const focusARendreRef = useRef(false);
  const recharger = () => {
    focusARendreRef.current = true;
    void refetch();
  };
  // Erreurs de la décision affichées : titre d'onglet « Erreur : … » (RGAA 8.6).
  const [decisionEnErreur, setDecisionEnErreur] = useState(false);
  const signalerErreurs = useCallback((enErreur: boolean) => {
    setDecisionEnErreur(enErreur);
  }, []);
  if (data?.issue === "inconnu") return <DossierIntrouvable numero={numero} />;
  const enPanne = data?.issue === "panne";
  const titre = `Dossier ${numero} – Espace agent`;

  return (
    <EnTeteDePage
      titreOnglet={enPanne || decisionEnErreur ? `Erreur : ${titre}` : titre}
      titre={`Dossier ${numero}`}
      resultat={data}
      focusARendreRef={focusARendreRef}
    >
      {data === undefined ? (
        <p role="status">Chargement du dossier…</p>
      ) : data.issue === "panne" ? (
        <AlertePanne reessayer={recharger} />
      ) : (
        <ContenuDuDossier
          dossier={data.dossier}
          actualiser={recharger}
          signalerErreurs={signalerErreurs}
        />
      )}
    </EnTeteDePage>
  );
}

/** Lien de retour (filtre compris) et h1 focalisé à l'arrivée (RGAA 12.7). */
function EnTeteDePage({
  titreOnglet,
  titre,
  resultat,
  focusARendreRef,
  children,
}: {
  titreOnglet: string;
  titre: string;
  /** Résultat affiché : le focus n'est vérifié que lorsqu'il change. */
  resultat?: unknown;
  /** Vrai après « Actualiser » ou « Réessayer » : si le bouton a disparu, le focus revient ici. */
  focusARendreRef?: RefObject<boolean>;
  children: ReactNode;
}) {
  const { state } = useLocation() as { state: unknown };
  const h1 = useRef<HTMLHeadingElement>(null);
  useEffect(() => {
    h1.current?.focus();
  }, [titre]);
  // Quand le résultat rechargé s'affiche : un bouton retiré du DOM laisse le focus sur body
  // (RGAA 12.13). Le drapeau est désarmé dans tous les cas, pour ne jamais déplacer plus tard
  // un focus que l'agent aurait posé ailleurs (relecture de la PR 127).
  useEffect(() => {
    if (focusARendreRef?.current !== true) return;
    focusARendreRef.current = false;
    const actif = document.activeElement;
    if (actif === null || actif === document.body) h1.current?.focus();
  }, [resultat, focusARendreRef]);

  return (
    <>
      <PageTitle>{titreOnglet}</PageTitle>
      <p className="fr-mb-2w">
        <Link
          to={adresseDeRetour(state)}
          className="fr-link fr-icon-arrow-left-line fr-link--icon-left"
        >
          Retour à la liste des dossiers
        </Link>
      </p>
      <h1 ref={h1} tabIndex={-1} className="fr-mb-2w">
        {titre}
      </h1>
      {children}
    </>
  );
}

function DossierIntrouvable({ numero }: { numero: string }) {
  return (
    <EnTeteDePage titreOnglet="Dossier introuvable – Espace agent" titre="Dossier introuvable">
      <p className="fr-text--lead fr-mb-1w">Aucun dossier ne porte le numéro {numero}.</p>
      <p>Vérifiez le numéro, ou retrouvez le dossier dans la liste.</p>
    </EnTeteDePage>
  );
}

const LIGNE_D_INFORMATIONS = {
  display: "flex",
  flexWrap: "wrap",
  gap: "0.5rem 1.5rem",
  alignItems: "center",
} as const;

function ContenuDuDossier({
  dossier,
  actualiser,
  signalerErreurs,
}: {
  dossier: DetailDossier;
  actualiser: () => void;
  signalerErreurs: (enErreur: boolean) => void;
}) {
  const validation = useValidationDuDossier(dossier);
  return (
    <>
      <div className="fr-mb-3w" style={LIGNE_D_INFORMATIONS}>
        <span
          className={`fr-badge fr-badge--sm fr-badge--no-icon ${SEVERITE_STATUT[dossier.statut]}`}
        >
          {LIBELLES_STATUT[dossier.statut]}
        </span>
        {dossier.causeEchec !== null && (
          <span className="fr-text--sm fr-mb-0">Cause : {LIBELLES_CAUSE[dossier.causeEchec]}</span>
        )}
        <span>Déposé le {formaterDateDeDepot(dossier.deposeLe)}</span>
        {dossier.champsEnErreur !== null && <Synthese ecarts={dossier.champsEnErreur} />}
      </div>
      {validation.alerte !== undefined && (
        <AlerteDeValidation
          issue={validation.alerte.issue}
          envoi={validation.alerte.envoi}
          dossier={dossier}
        />
      )}
      <div
        className={
          dossier.statut === "VALIDE"
            ? "dossier-colonnes dossier-colonnes--valide"
            : "dossier-colonnes"
        }
      >
        <div className="dossier-colonnes__comparaison">
          {dossier.statut === "VALIDE" ? (
            <TableauDesValeursRetenues dossier={dossier} />
          ) : dossier.comparee ? (
            <TableauDeComparaison champs={dossier.champs} />
          ) : (
            <>
              <SansComparaison dossier={dossier} actualiser={actualiser} />
              <TableauDesSaisies champs={dossier.champs} />
            </>
          )}
          {dossier.nomDUsage !== null && (
            <p className="fr-text--sm">
              Nom d'usage déclaré : <strong>{dossier.nomDUsage}</strong> (non comparé : il ne figure
              pas toujours sur la carte).
            </p>
          )}
        </div>
        <div className="dossier-colonnes__document">
          <DocumentDuDossier dossier={dossier} />
        </div>
        <div className="dossier-colonnes__decision">
          <DecisionDeLAgent
            dossier={dossier}
            demanderConfirmation={validation.demanderConfirmation}
            signalerErreurs={signalerErreurs}
            erreursDuServeur={validation.erreursDuServeur}
          />
        </div>
      </div>
      {validation.aConfirmer !== undefined && (
        <FenetreDeConfirmation
          numero={dossier.numero}
          valeurs={valeursAConfirmer(dossier, validation.aConfirmer)}
          enCours={validation.enCours}
          confirmer={validation.confirmer}
          revenir={validation.revenir}
        />
      )}
    </>
  );
}

function Synthese({ ecarts }: { ecarts: number }) {
  if (ecarts === 0) return <span>{syntheseDesEcarts(0)}</span>;
  return (
    <span className="fr-text--bold" style={{ color: "var(--text-default-error)" }}>
      <span className="fr-icon-error-fill fr-icon--sm fr-mr-1v" aria-hidden="true" />
      {syntheseDesEcarts(ecarts)}
    </span>
  );
}

const ATTENTES: Record<Exclude<DetailDossier["statut"], "OCR_ECHEC" | "VALIDE">, string> = {
  SOUMIS: "Lecture en attente",
  OCR_EN_COURS: "Lecture en cours",
  OCR_TERMINE: "Comparaison en préparation",
};

function SansComparaison({
  dossier,
  actualiser,
}: {
  dossier: DetailDossier;
  actualiser: () => void;
}) {
  // Validé après un échec : le contrôle manuel est fait, plus rien à annoncer (#12).
  if (dossier.statut === "VALIDE") return null;
  if (dossier.statut === "OCR_ECHEC") {
    const cause = dossier.causeEchec === null ? "" : ` : ${LIBELLES_CAUSE[dossier.causeEchec]}`;
    return (
      <div className="fr-alert fr-alert--warning fr-mb-3w" role="status">
        <p className="fr-alert__title">Lecture automatique impossible{cause}</p>
        <p>
          Aucune comparaison n'a été faite. Comparez vous-même le document aux informations saisies.
        </p>
      </div>
    );
  }
  return (
    <>
      <div className="fr-alert fr-alert--info fr-mb-2w" role="status">
        <p className="fr-alert__title">{ATTENTES[dossier.statut]}</p>
        <p>La comparaison s'affichera à la fin de la lecture automatique.</p>
      </div>
      <p className="fr-mb-3w">
        <button type="button" className="fr-btn fr-btn--secondary fr-btn--sm" onClick={actualiser}>
          Actualiser
        </button>
      </p>
    </>
  );
}

function AlertePanne({ reessayer }: { reessayer: () => void }) {
  return (
    <div className="fr-alert fr-alert--error" role="alert">
      <h2 className="fr-alert__title">Le dossier n'a pas pu être chargé</h2>
      <p>Le service ne répond pas. Réessayez dans quelques instants.</p>
      <button type="button" className="fr-btn fr-mt-2w" onClick={reessayer}>
        Réessayer
      </button>
    </div>
  );
}
