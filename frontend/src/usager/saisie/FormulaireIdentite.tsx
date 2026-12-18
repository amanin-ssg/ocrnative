import { Button } from "@codegouvfr/react-dsfr/Button";
import { Input } from "@codegouvfr/react-dsfr/Input";
import type { InputHTMLAttributes, SyntheticEvent } from "react";
import { ChampDeDate } from "./ChampDeDate";
import type { ChampTexte, SaisieIdentite } from "./saisieIdentite";

type ChampTexteProps = {
  champ: ChampTexte;
  libelle: string;
  aide: string;
  valeur: string;
  onChange: (valeur: string) => void;
  attributs?: InputHTMLAttributes<HTMLInputElement>;
};

/** Champ texte DSFR dont l'aide de format est annoncée avec le champ (aria-describedby). */
function ChampTexte({ champ, libelle, aide, valeur, onChange, attributs }: ChampTexteProps) {
  const aideId = `${champ}-aide`;
  return (
    <Input
      label={libelle}
      hintText={<span id={aideId}>{aide}</span>}
      nativeInputProps={{
        ...attributs,
        id: champ,
        name: champ,
        value: valeur,
        "aria-describedby": aideId,
        onChange: (event) => {
          onChange(event.target.value);
        },
      }}
    />
  );
}

type FormulaireIdentiteProps = {
  /** Identifiant du titre qui nomme le formulaire. */
  titreId: string;
  saisie: SaisieIdentite;
  onChange: (saisie: SaisieIdentite) => void;
  onSubmit: () => void;
};

/** Formulaire de l'étape 1 : les champs de la CNI, dans l'ordre où ils figurent sur la carte. */
export function FormulaireIdentite({
  titreId,
  saisie,
  onChange,
  onSubmit,
}: FormulaireIdentiteProps) {
  const modifier =
    <C extends keyof SaisieIdentite>(champ: C) =>
    (valeur: SaisieIdentite[C]) => {
      onChange({ ...saisie, [champ]: valeur });
    };

  const soumettre = (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    onSubmit();
  };

  return (
    <form aria-labelledby={titreId} noValidate onSubmit={soumettre} className="fr-mb-4w">
      <p className="fr-text--sm">Tous les champs sont obligatoires sauf mention contraire.</p>
      <ChampTexte
        champ="nomDeNaissance"
        libelle="Nom de naissance"
        aide="Ligne « Nom » de votre carte."
        valeur={saisie.nomDeNaissance}
        onChange={modifier("nomDeNaissance")}
        attributs={{ autoComplete: "family-name" }}
      />
      <ChampTexte
        champ="nomDUsage"
        libelle="Nom d'usage (facultatif)"
        aide="Seulement s'il figure sur votre carte."
        valeur={saisie.nomDUsage}
        onChange={modifier("nomDUsage")}
        attributs={{ autoComplete: "off" }}
      />
      <ChampTexte
        champ="prenoms"
        libelle="Prénoms"
        aide="Tous vos prénoms, dans l'ordre de la carte. Exemple : Marie, Louise"
        valeur={saisie.prenoms}
        onChange={modifier("prenoms")}
        attributs={{ autoComplete: "given-name" }}
      />
      <ChampDeDate
        id="dateDeNaissance"
        legende="Date de naissance"
        aide="Exemple : 14 07 1990"
        valeur={saisie.dateDeNaissance}
        onChange={modifier("dateDeNaissance")}
        autocomplete="bday"
      />
      <ChampTexte
        champ="lieuDeNaissance"
        libelle="Lieu de naissance"
        aide="Comme sur la carte, avec ce qui est entre parenthèses. Exemple : Lyon (69)"
        valeur={saisie.lieuDeNaissance}
        onChange={modifier("lieuDeNaissance")}
        attributs={{ autoComplete: "off" }}
      />
      <ChampTexte
        champ="numeroDocument"
        libelle="Numéro du document"
        aide="9 lettres ou chiffres, en haut à droite de la carte. Exemple : AB12CD345"
        valeur={saisie.numeroDocument}
        onChange={modifier("numeroDocument")}
        attributs={{ autoComplete: "off", autoCapitalize: "characters", spellCheck: false }}
      />
      <ChampDeDate
        id="dateExpiration"
        legende="Date d'expiration"
        aide="Exemple : 03 05 2033"
        valeur={saisie.dateExpiration}
        onChange={modifier("dateExpiration")}
      />
      <Button type="submit">Continuer vers le dépôt de la carte</Button>
    </form>
  );
}
