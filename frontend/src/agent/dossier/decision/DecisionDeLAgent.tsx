import { useEffect, useId, useState, type SyntheticEvent } from "react";
import type {
  ChampDuDossier,
  DetailDossier,
  LigneDuDossier,
  OrigineValeur,
} from "../../../shared/dossiers/ConsultationDossier";
import { AlerteErreurs, type LienErreur } from "../../../shared/formulaire/AlerteErreurs";
import { ChampDeDate } from "../../../shared/identite/ChampDeDate";
import type { DateSaisie } from "../../../shared/identite/saisieIdentite";
import type { CodeErreur } from "../../../shared/identite/validation/codes";
import { partiesEnErreur } from "../../../shared/identite/validation/validationDate";
import { LIBELLES_CHAMP } from "../libellesDuDetail";
import {
  champsADecider,
  CIBLES_DANS_L_ORDRE,
  CONTROLE_MANUEL,
  decisionInitiale,
  estChampDate,
  libelleDeCible,
  correctionFermee,
  estErreurDeSaisie,
  messageDeDecision,
  modeDeDecision,
  validerDecision,
  type CibleDErreur,
  type CodeDecision,
  type Correction,
  type Decision,
  type ErreursDecision,
} from "./decision";

/** Erreurs renvoyées par le backend (400), à afficher comme les erreurs locales. */
export type ErreursDuServeur = { soumission: number; erreurs: ErreursDecision };

type DecisionDeLAgentProps = {
  dossier: DetailDossier;
  /** Décision sans erreur locale : la confirmation prend le relais (US-12.5). */
  demanderConfirmation: (decision: Decision) => void;
  /** Vrai tant que des erreurs sont affichées, pour le titre de l'onglet (« Erreur : »). */
  signalerErreurs: (enErreur: boolean) => void;
  erreursDuServeur?: ErreursDuServeur;
};

const ID_CONTROLE = "decision-controle";
/** « Valider le dossier… », où revient le focus quand la confirmation se referme. */
export const ID_VALIDER = "decision-valider";
const idRadio = (champ: ChampDuDossier, origine: OrigineValeur) => `decision-${champ}-${origine}`;
const idCorrection = (champ: ChampDuDossier) => `decision-${champ}-correction`;
const idMessage = (cible: CibleDErreur) => `decision-${cible}-message`;

/**
 * Décision de l'agent (US-12.4) : un groupe de boutons radio par champ à trancher, hors du
 * tableau. Erreurs à la soumission : récapitulatif focalisé, message lié à chaque groupe.
 */
export function DecisionDeLAgent({
  dossier,
  demanderConfirmation,
  signalerErreurs,
  erreursDuServeur,
}: DecisionDeLAgentProps) {
  const titreId = useId();
  const mode = modeDeDecision(dossier);
  const champs = champsADecider(dossier);
  const [decision, setDecision] = useState(() =>
    ouvrirLesChampsFautifs(dossier, decisionInitiale(dossier), erreursDuServeur?.erreurs ?? {}),
  );
  const [erreurs, setErreurs] = useState<ErreursDecision>(() => erreursDuServeur?.erreurs ?? {});
  const [soumission, setSoumission] = useState(erreursDuServeur === undefined ? 0 : 1);
  // Nouvelles erreurs du backend : affichées comme celles d'une soumission locale.
  const [serveurAffiche, setServeurAffiche] = useState(erreursDuServeur);
  if (erreursDuServeur !== serveurAffiche) {
    setServeurAffiche(erreursDuServeur);
    if (erreursDuServeur !== undefined) {
      setDecision(ouvrirLesChampsFautifs(dossier, decision, erreursDuServeur.erreurs));
      setErreurs(erreursDuServeur.erreurs);
      setSoumission((n) => n + 1);
    }
  }
  const enErreur = Object.keys(erreurs).length > 0;
  useEffect(() => {
    signalerErreurs(enErreur);
  }, [enErreur, signalerErreurs]);
  // Une décision retirée (dossier validé) n'a plus d'erreur à signaler.
  useEffect(
    () => () => {
      signalerErreurs(false);
    },
    [signalerErreurs],
  );

  if (mode === undefined) return null;

  /** Applique un changement et retire l'erreur de la cible dès qu'elle est corrigée. */
  const modifier = (suivante: Decision) => {
    setDecision(suivante);
    if (Object.keys(erreurs).length === 0) return;
    // Les erreurs affichées suivent la décision : retirées une fois corrigées, et une erreur
    // croisée (E2) suit la date dont elle dépend.
    const toutes = validerDecision(dossier, suivante);
    setErreurs((courantes) =>
      Object.fromEntries(
        Object.keys(courantes).flatMap((c) => {
          const code = toutes[c as CibleDErreur];
          return code === undefined ? [] : [[c, code]];
        }),
      ),
    );
  };
  const choisir = (champ: ChampDuDossier, origine: OrigineValeur) => {
    modifier({ ...decision, choix: { ...decision.choix, [champ]: origine } });
  };
  const corriger = (champ: ChampDuDossier, correction: Correction) => {
    modifier({ ...decision, corrections: { ...decision.corrections, [champ]: correction } });
  };

  const soumettre = (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trouvees = validerDecision(dossier, decision);
    setErreurs(trouvees);
    if (Object.keys(trouvees).length > 0) {
      setDecision(ouvrirLesChampsFautifs(dossier, decision, trouvees));
      setSoumission((n) => n + 1);
      return;
    }
    demanderConfirmation(decision);
  };

  const liens: LienErreur[] = CIBLES_DANS_L_ORDRE.flatMap((cible) => {
    const code = erreurs[cible];
    if (code === undefined) return [];
    return [
      {
        cible: cibleDuLien(dossier, cible, code, decision),
        texte: `${libelleDeCible(cible)} : ${messageDeDecision(cible, code)}`,
      },
    ];
  });

  const manuel = mode === "controleManuel";
  return (
    <section aria-labelledby={titreId} className="decision fr-p-3w">
      <h2 id={titreId} className="fr-h4 fr-mb-1w">
        {manuel ? "Décision de l'agent : contrôle manuel" : "Décision de l'agent"}
      </h2>
      <p className="fr-text--sm fr-mb-2w">
        {manuel
          ? "La lecture automatique a échoué. Chaque champ garde la saisie de l'usager, sauf correction."
          : champs.length === 0
            ? "Aucun écart : les valeurs saisies par l'usager seront retenues."
            : "Pour chaque écart, choisissez la valeur à retenir. Les champs conformes gardent la saisie de l'usager."}
      </p>
      <form noValidate onSubmit={soumettre}>
        {liens.length > 0 && (
          <AlerteErreurs
            liens={liens}
            soumission={soumission}
            sujet="La décision"
            niveauDeTitre={3}
          />
        )}
        {dossier.champs
          .filter(
            (ligne) => champs.includes(ligne.champ) || decision.choix[ligne.champ] !== undefined,
          )
          .map((ligne) => (
            <GroupeDeChoix
              key={ligne.champ}
              ligne={ligne}
              manuel={manuel}
              choix={decision.choix[ligne.champ]}
              correction={decision.corrections[ligne.champ]}
              erreur={erreurs[ligne.champ]}
              choisir={(origine) => {
                choisir(ligne.champ, origine);
              }}
              corriger={(correction) => {
                corriger(ligne.champ, correction);
              }}
            />
          ))}
        {dossier.champs.map(({ champ, valeurSaisie }) => {
          const code = erreurs[champ];
          if (code === undefined || !correctionFermee(dossier, champ)) return null;
          return (
            <p
              key={champ}
              id={idMessage(champ)}
              tabIndex={-1}
              className="fr-message fr-message--error fr-mb-2w"
            >
              {LIBELLES_CHAMP[champ]} : la carte et la saisie concordent sur le {valeurSaisie}.{" "}
              {messageDeDecision(champ, code)}. Ce dossier ne peut pas être validé.
            </p>
          );
        })}
        <div className="decision__pied">
          {manuel && (
            <CaseDeControle
              cochee={decision.controleAtteste}
              erreur={erreurs[CONTROLE_MANUEL]}
              cocher={(controleAtteste) => {
                modifier({ ...decision, controleAtteste });
              }}
            />
          )}
          <button type="submit" id={ID_VALIDER} className="fr-btn decision__valider">
            Valider le dossier…
          </button>
          <p className="fr-text--sm fr-mt-1w fr-mb-0">
            Une confirmation vous sera demandée. Un dossier validé n'est plus modifiable.
          </p>
        </div>
      </form>
    </section>
  );
}

/**
 * Un champ sans écart mais en erreur (règle revalidée, E2, erreur du backend) devient un groupe,
 * saisie préchoisie, pour que l'agent puisse le corriger. Il le reste ensuite. Sauf une carte
 * expirée au dépôt (#144) : l'erreur est affichée seule, sans correction.
 */
function ouvrirLesChampsFautifs(
  dossier: DetailDossier,
  decision: Decision,
  erreurs: ErreursDecision,
): Decision {
  const aDecider = champsADecider(dossier);
  const choix = { ...decision.choix };
  for (const { champ } of dossier.champs) {
    if (erreurs[champ] === undefined || aDecider.includes(champ)) continue;
    if (!correctionFermee(dossier, champ)) choix[champ] ??= "SAISIE";
  }
  return { ...decision, choix };
}

/** Élément que le lien du récapitulatif focalise : bouton radio, correction ou case. */
function cibleDuLien(
  dossier: DetailDossier,
  cible: CibleDErreur,
  code: CodeDecision,
  decision: Decision,
): string {
  if (cible === CONTROLE_MANUEL) return ID_CONTROLE;
  if (correctionFermee(dossier, cible)) return idMessage(cible);
  if (!estErreurDeSaisie(code) || decision.choix[cible] !== "CORRECTION") {
    return idRadio(cible, "SAISIE");
  }
  if (!estChampDate(cible)) return idCorrection(cible);
  const correction = decision.corrections[cible];
  const date = typeof correction === "object" ? correction : DATE_VIDE;
  return `${cible}-${partiesEnErreur(date, code)[0] ?? "jour"}`;
}

const DATE_VIDE: DateSaisie = { jour: "", mois: "", annee: "" };

const NON_LU: Partial<Record<NonNullable<LigneDuDossier["motif"]>, string>> = {
  NON_LU_ILLISIBLE: "non lu (illisible)",
  NON_LU_ABSENT: "non lu (absent de la carte)",
};

type GroupeDeChoixProps = {
  ligne: LigneDuDossier;
  manuel: boolean;
  choix: OrigineValeur | undefined;
  correction: Correction | undefined;
  erreur: CodeDecision | undefined;
  choisir: (origine: OrigineValeur) => void;
  corriger: (correction: Correction) => void;
};

/** Un champ à trancher : saisie, lecture si lue, ou correction ; aucun choix par défaut. */
function GroupeDeChoix({
  ligne,
  manuel,
  choix,
  correction,
  erreur,
  choisir,
  corriger,
}: GroupeDeChoixProps) {
  const { champ, valeurSaisie, valeurLue, motif } = ligne;
  const corrige = choix === "CORRECTION";
  // Une erreur de saisie va sous la valeur corrigée quand elle est ouverte, sinon sous le groupe.
  const erreurDuGroupe =
    erreur !== undefined && !(corrige && estErreurDeSaisie(erreur)) ? erreur : undefined;
  const erreurDeCorrection =
    erreur !== undefined && corrige && estErreurDeSaisie(erreur) ? erreur : undefined;
  const messageId = idMessage(champ);
  const nom = `decision-${champ}`;

  const radio = (origine: OrigineValeur, libelle: string, valeur?: string) => (
    <div className="fr-fieldset__element">
      <div className="fr-radio-group">
        <input
          type="radio"
          id={idRadio(champ, origine)}
          name={nom}
          value={origine}
          checked={choix === origine}
          onChange={() => {
            choisir(origine);
          }}
        />
        <label className="fr-label" htmlFor={idRadio(champ, origine)}>
          {/* Un seul nœud : le libellé DSFR est en flex et passerait la valeur à la ligne. */}
          <span>
            {libelle}
            {valeur !== undefined && (
              <>
                {" : "}
                <strong>{valeur}</strong>
              </>
            )}
          </span>
        </label>
      </div>
    </div>
  );

  return (
    <fieldset
      className={`fr-fieldset decision__groupe${erreur === undefined ? "" : " fr-fieldset--error"}`}
      aria-describedby={erreurDuGroupe === undefined ? undefined : messageId}
    >
      <legend className="fr-fieldset__legend">{LIBELLES_CHAMP[champ]} : valeur à retenir</legend>
      {radio("SAISIE", "Saisie de l'usager", valeurSaisie)}
      {/* Un champ conforme ouvert pour une erreur : sa lecture égale sa saisie, le backend la
          refuserait (CHOIX_INATTENDU, #144). */}
      {!manuel &&
        ligne.verdict !== "CONFORME" &&
        (valeurLue === null ? (
          <div className="fr-fieldset__element">
            <p className="fr-hint-text decision__non-lu">
              Lecture de la carte : {(motif === null ? undefined : NON_LU[motif]) ?? "non lu"}
            </p>
          </div>
        ) : (
          radio("LECTURE", "Lecture de la carte", valeurLue)
        ))}
      {radio("CORRECTION", "Autre valeur (correction)")}
      {corrige && (
        <div className="fr-fieldset__element decision__correction">
          {estChampDate(champ) ? (
            <ChampDeDate
              id={champ}
              legende="Valeur corrigée"
              aide="Comme sur la carte, par exemple 14 07 1990. Mêmes règles que la saisie de l'usager."
              valeur={typeof correction === "object" ? correction : DATE_VIDE}
              erreur={erreurDeCorrection}
              message={
                erreurDeCorrection === undefined
                  ? undefined
                  : messageDeDecision(champ, erreurDeCorrection)
              }
              onChange={corriger}
            />
          ) : (
            <CorrectionTexte
              champ={champ}
              valeur={typeof correction === "string" ? correction : ""}
              erreur={erreurDeCorrection}
              corriger={corriger}
            />
          )}
        </div>
      )}
      <div className="fr-messages-group" id={messageId} aria-live="polite">
        {erreurDuGroupe !== undefined && (
          <p className="fr-message fr-message--error">{messageDeDecision(champ, erreurDuGroupe)}</p>
        )}
      </div>
    </fieldset>
  );
}

function CorrectionTexte({
  champ,
  valeur,
  erreur,
  corriger,
}: {
  champ: ChampDuDossier;
  valeur: string;
  erreur: CodeErreur | undefined;
  corriger: (correction: string) => void;
}) {
  const id = idCorrection(champ);
  const aideId = `${id}-aide`;
  const messageId = `${id}-message`;
  return (
    <div className={`fr-input-group${erreur === undefined ? "" : " fr-input-group--error"}`}>
      <label className="fr-label" htmlFor={id}>
        Valeur corrigée
        <span className="fr-hint-text" id={aideId}>
          Comme sur la carte. Mêmes règles que la saisie de l'usager.
        </span>
      </label>
      <input
        className={`fr-input${erreur === undefined ? "" : " fr-input--error"}`}
        id={id}
        name={id}
        value={valeur}
        autoComplete="off"
        aria-invalid={erreur === undefined ? undefined : true}
        aria-describedby={erreur === undefined ? aideId : `${aideId} ${messageId}`}
        onChange={(event) => {
          corriger(event.target.value);
        }}
      />
      {erreur !== undefined && (
        <p className="fr-error-text" id={messageId}>
          {messageDeDecision(champ, erreur)}
        </p>
      )}
    </div>
  );
}

function CaseDeControle({
  cochee,
  erreur,
  cocher,
}: {
  cochee: boolean;
  erreur: CodeDecision | undefined;
  cocher: (cochee: boolean) => void;
}) {
  const messageId = idMessage(CONTROLE_MANUEL);
  return (
    <div
      className={`fr-checkbox-group fr-mb-3w${erreur === undefined ? "" : " fr-checkbox-group--error"}`}
    >
      <input
        type="checkbox"
        id={ID_CONTROLE}
        name={ID_CONTROLE}
        checked={cochee}
        aria-describedby={erreur === undefined ? undefined : messageId}
        onChange={(event) => {
          cocher(event.target.checked);
        }}
      />
      <label className="fr-label" htmlFor={ID_CONTROLE}>
        J'ai contrôlé ces informations sur le document déposé (obligatoire, aucune lecture
        automatique)
      </label>
      <div className="fr-messages-group" id={messageId} aria-live="polite">
        {erreur !== undefined && (
          <p className="fr-message fr-message--error">
            {messageDeDecision(CONTROLE_MANUEL, erreur)}
          </p>
        )}
      </div>
    </div>
  );
}
