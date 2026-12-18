import { Input } from "@codegouvfr/react-dsfr/Input";
import type { DateSaisie } from "./saisieIdentite";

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
  id: string;
  legende: string;
  aide: string;
  valeur: DateSaisie;
  onChange: (valeur: DateSaisie) => void;
  /** Préfixe d'autocomplete (« bday » pour la naissance), sinon aucun. */
  autocomplete?: string;
};

/** Date en trois champs (jour, mois, année) regroupés sous une légende (RGAA 11.5). */
export function ChampDeDate({
  id,
  legende,
  aide,
  valeur,
  onChange,
  autocomplete,
}: ChampDeDateProps) {
  const aideId = `${id}-aide`;
  return (
    <fieldset className="fr-fieldset" aria-describedby={aideId}>
      <legend className="fr-fieldset__legend fr-fieldset__legend--regular">
        {legende}
        <span className="fr-hint-text" id={aideId}>
          {aide}
        </span>
      </legend>
      {PARTIES.map(({ partie, libelle, autocomplete: suffixe, classe }) => (
        <div key={partie} className={`fr-fieldset__element fr-fieldset__element--inline ${classe}`}>
          <Input
            label={libelle}
            nativeInputProps={{
              id: `${id}-${partie}`,
              name: `${id}-${partie}`,
              inputMode: "numeric",
              autoComplete: autocomplete ? `${autocomplete}-${suffixe}` : "off",
              value: valeur[partie],
              onChange: (event) => {
                onChange({ ...valeur, [partie]: event.target.value });
              },
            }}
          />
        </div>
      ))}
    </fieldset>
  );
}
