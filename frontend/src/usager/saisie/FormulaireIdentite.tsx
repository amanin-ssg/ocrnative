import { Button } from "@codegouvfr/react-dsfr/Button";
import { Input } from "@codegouvfr/react-dsfr/Input";
import type { InputHTMLAttributes, SyntheticEvent } from "react";
import { ChampDeDate } from "../../shared/identite/ChampDeDate";
import {
  LIBELLES,
  type ChampTexte,
  type SaisieIdentite,
} from "../../shared/identite/saisieIdentite";
import type { CodeErreur } from "../../shared/identite/validation/codes";
import { messageErreur } from "../../shared/identite/validation/messages";
import type { ErreursSaisie } from "../../shared/identite/validation/validerSaisie";

type ChampTexteProps = {
  champ: ChampTexte;
  libelle: string;
  aide: string;
  valeur: string;
  erreur: CodeErreur | undefined;
  onChange: (valeur: string) => void;
  attributs?: InputHTMLAttributes<HTMLInputElement>;
};

/** Champ texte DSFR dont l'aide de format est annoncée avec le champ (aria-describedby). */
function ChampTexte({
  champ,
  libelle,
  aide,
  valeur,
  erreur,
  onChange,
  attributs,
}: ChampTexteProps) {
  const aideId = `${champ}-aide`;
  return (
    <Input
      label={libelle}
      hintText={<span id={aideId}>{aide}</span>}
      // Erreur DSFR : texte et icône sous le champ, pas seulement la couleur (RGAA 3.1).
      state={erreur === undefined ? "default" : "error"}
      stateRelatedMessage={erreur === undefined ? undefined : messageErreur(champ, erreur)}
      nativeInputProps={{
        ...attributs,
        id: champ,
        name: champ,
        value: valeur,
        "aria-invalid": erreur === undefined ? undefined : true,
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
  erreurs: ErreursSaisie;
  onChange: (saisie: SaisieIdentite) => void;
  onSubmit: () => void;
};

/** Formulaire de l'étape 1 : les champs de la CNI, dans l'ordre où ils figurent sur la carte. */
export function FormulaireIdentite({
  titreId,
  saisie,
  erreurs,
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
        libelle={LIBELLES.nomDeNaissance}
        aide="Ligne « Nom » de votre carte."
        valeur={saisie.nomDeNaissance}
        erreur={erreurs.nomDeNaissance}
        onChange={modifier("nomDeNaissance")}
        attributs={{ autoComplete: "family-name" }}
      />
      <ChampTexte
        champ="nomDUsage"
        libelle={`${LIBELLES.nomDUsage} (facultatif)`}
        aide="Seulement s'il figure sur votre carte."
        valeur={saisie.nomDUsage}
        erreur={erreurs.nomDUsage}
        onChange={modifier("nomDUsage")}
        attributs={{ autoComplete: "off" }}
      />
      <ChampTexte
        champ="prenoms"
        libelle={LIBELLES.prenoms}
        aide="Tous vos prénoms, dans l'ordre de la carte. Exemple : Marie, Louise"
        valeur={saisie.prenoms}
        erreur={erreurs.prenoms}
        onChange={modifier("prenoms")}
        attributs={{ autoComplete: "given-name" }}
      />
      <ChampDeDate
        id="dateDeNaissance"
        legende={LIBELLES.dateDeNaissance}
        aide="Exemple : 14 07 1990"
        valeur={saisie.dateDeNaissance}
        erreur={erreurs.dateDeNaissance}
        onChange={modifier("dateDeNaissance")}
        autocomplete="bday"
      />
      <ChampTexte
        champ="lieuDeNaissance"
        libelle={LIBELLES.lieuDeNaissance}
        aide="Comme sur la carte, avec ce qui est entre parenthèses. Exemple : Lyon (69)"
        valeur={saisie.lieuDeNaissance}
        erreur={erreurs.lieuDeNaissance}
        onChange={modifier("lieuDeNaissance")}
        attributs={{ autoComplete: "off" }}
      />
      <ChampTexte
        champ="numeroDocument"
        libelle={LIBELLES.numeroDocument}
        aide="9 lettres ou chiffres, en haut à droite de la carte. Exemple : AB12CD345"
        valeur={saisie.numeroDocument}
        erreur={erreurs.numeroDocument}
        onChange={modifier("numeroDocument")}
        attributs={{ autoComplete: "off", autoCapitalize: "characters", spellCheck: false }}
      />
      <ChampDeDate
        id="dateExpiration"
        legende={LIBELLES.dateExpiration}
        aide="Exemple : 03 05 2033"
        valeur={saisie.dateExpiration}
        erreur={erreurs.dateExpiration}
        onChange={modifier("dateExpiration")}
      />
      <Button type="submit">Continuer vers le dépôt de la carte</Button>
    </form>
  );
}
