import { Input } from "@codegouvfr/react-dsfr/Input";
import type { ChampDate, DateSaisie } from "./saisieIdentite";
import type { CodeErreur } from "./validation/codes";
import { messageErreur } from "./validation/messages";
import { partiesEnErreur } from "./validation/validationDate";

type Partie = keyof DateSaisie;

/** Motif DSFR « date en trois champs » : largeurs données par les classes du fieldset. */
const PARTIES: { partie: Partie; libelle: string; autocomplete: string; classe: string }[] = [
  { partie: "jour", libelle: "Jour", autocomplete: "day", classe: "fr-fieldset__element--number" },
  {
    partie: "mois",
    libelle: "Mois",
    autocomplete: "month",
    classe: "fr-fieldset__element--number",
  },
  { partie: "annee", libelle: "Année", autocomplete: "year", classe: "fr-fieldset__element--year" },
];

type ChampDeDateProps = {
  id: ChampDate;
  legende: string;
  aide: string;
  valeur: DateSaisie;
  erreur: CodeErreur | undefined;
  onChange: (valeur: DateSaisie) => void;
  /** Préfixe d'autocomplete (« bday » pour la naissance), sinon aucun. */
  autocomplete?: string;
  /** Message de l'erreur, quand il diffère de celui de la saisie de l'usager. */
  message?: string;
};

/**
 * Date en trois champs (jour, mois, année) regroupés sous une légende (RGAA 11.5). L'erreur
 * porte sur le groupe : message sous les champs, relié au fieldset ; seuls les champs fautifs
 * sont marqués invalides.
 */
export function ChampDeDate({
  id,
  legende,
  aide,
  valeur,
  erreur,
  onChange,
  autocomplete,
  message,
}: ChampDeDateProps) {
  const aideId = `${id}-aide`;
  const messageId = `${id}-message`;
  const fautives = erreur === undefined ? [] : partiesEnErreur(valeur, erreur);
  return (
    <fieldset
      className={erreur === undefined ? "fr-fieldset" : "fr-fieldset fr-fieldset--error"}
      aria-describedby={erreur === undefined ? aideId : `${aideId} ${messageId}`}
    >
      <legend className="fr-fieldset__legend fr-fieldset__legend--regular">
        {legende}
        <span className="fr-hint-text" id={aideId}>
          {aide}
        </span>
      </legend>
      {PARTIES.map(({ partie, libelle, autocomplete: suffixe, classe }) => {
        const fautive = fautives.includes(partie);
        return (
          <div
            key={partie}
            className={`fr-fieldset__element fr-fieldset__element--inline ${classe}`}
          >
            <Input
              label={libelle}
              // react-dsfr écrase le className de nativeInputProps : la classe passe par classes.
              classes={{ nativeInputOrTextArea: fautive ? "fr-input--error" : undefined }}
              nativeInputProps={{
                id: `${id}-${partie}`,
                name: `${id}-${partie}`,
                inputMode: "numeric",
                autoComplete: autocomplete ? `${autocomplete}-${suffixe}` : "off",
                value: valeur[partie],
                "aria-invalid": fautive ? true : undefined,
                onChange: (event) => {
                  onChange({ ...valeur, [partie]: event.target.value });
                },
              }}
            />
          </div>
        );
      })}
      <div className="fr-messages-group" id={messageId} aria-live="polite">
        {erreur !== undefined && (
          <p className="fr-message fr-message--error">{message ?? messageErreur(id, erreur)}</p>
        )}
      </div>
    </fieldset>
  );
}
