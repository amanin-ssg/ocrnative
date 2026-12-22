import { useEffect, useId, useRef } from "react";
import { LIBELLES_CHAMP, libelleDOrigine } from "../libellesDuDetail";
import type { ValeurRetenueAffichee } from "../decision/decision";

type FenetreDeConfirmationProps = {
  numero: string;
  valeurs: readonly ValeurRetenueAffichee[];
  enCours: boolean;
  confirmer: () => void;
  /** « Revenir à la décision », « Fermer » ou Échap : rien n'est envoyé. */
  revenir: () => void;
};

/**
 * Confirmation de la validation (US-12.5) : fenêtre modale native, comme « Agrandir le
 * document » (#118). Focus sur son titre ; elle se ferme avant que le focus ne soit rendu.
 */
export function FenetreDeConfirmation({
  numero,
  valeurs,
  enCours,
  confirmer,
  revenir,
}: FenetreDeConfirmationProps) {
  const fenetre = useRef<HTMLDialogElement>(null);
  const titre = useRef<HTMLHeadingElement>(null);
  const titreId = useId();

  useEffect(() => {
    const dialogue = fenetre.current;
    dialogue?.showModal();
    titre.current?.focus();
    return () => dialogue?.close();
  }, []);

  const revenirALaDecision = () => {
    if (enCours) return;
    fenetre.current?.close();
    revenir();
  };

  return (
    <dialog
      ref={fenetre}
      aria-labelledby={titreId}
      onCancel={(evenement) => {
        evenement.preventDefault();
        revenirALaDecision();
      }}
      onKeyDown={(evenement) => {
        if (evenement.key !== "Escape") return;
        evenement.preventDefault();
        revenirALaDecision();
      }}
      className="confirmation"
    >
      <div style={{ display: "flex", justifyContent: "flex-end" }}>
        <button
          type="button"
          className="fr-btn--close fr-btn"
          title="Fermer la fenêtre"
          onClick={revenirALaDecision}
        >
          Fermer
        </button>
      </div>
      <h1 ref={titre} id={titreId} tabIndex={-1} className="fr-h4 fr-mb-1w">
        Valider le dossier {numero} ?
      </h1>
      <p>
        Les valeurs retenues seront enregistrées.{" "}
        <strong>Un dossier validé n'est plus modifiable.</strong>
      </p>
      <ul className="confirmation__valeurs">
        {valeurs.map(({ ligne, valeur, origine }) => (
          <li key={ligne.champ}>
            <span>{LIBELLES_CHAMP[ligne.champ]}</span>
            <span>
              <strong>{valeur}</strong>
              <span className="fr-text--sm fr-text-mention--grey">
                {` · ${libelleDOrigine(ligne, origine)}`}
              </span>
            </span>
          </li>
        ))}
      </ul>
      <p role="status" className="fr-text--sm fr-mb-1w">
        {enCours ? "Validation en cours…" : ""}
      </p>
      <div className="confirmation__actions">
        <button
          type="button"
          className="fr-btn fr-btn--secondary"
          onClick={revenirALaDecision}
          disabled={enCours}
        >
          Revenir à la décision
        </button>
        <button type="button" className="fr-btn" onClick={confirmer} disabled={enCours}>
          Confirmer la validation
        </button>
      </div>
    </dialog>
  );
}
