import { Input } from "@codegouvfr/react-dsfr/Input";
import type { DateSaisie } from "./saisieIdentite";

type Partie = keyof DateSaisie;

const PARTIES: { partie: Partie; libelle: string; largeur: string }[] = [
  { partie: "jour", libelle: "Jour", largeur: "4rem" },
  { partie: "mois", libelle: "Mois", largeur: "4rem" },
  { partie: "annee", libelle: "Année", largeur: "6rem" },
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
      {PARTIES.map(({ partie, libelle, largeur }) => (
        <div
          key={partie}
          className="fr-fieldset__element fr-fieldset__element--inline fr-fieldset__element--number"
        >
          <Input
            label={libelle}
            style={{ width: largeur }}
            nativeInputProps={{
              id: `${id}-${partie}`,
              name: `${id}-${partie}`,
              inputMode: "numeric",
              autoComplete: autocomplete
                ? `${autocomplete}-${partie === "annee" ? "year" : partie === "mois" ? "month" : "day"}`
                : "off",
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
