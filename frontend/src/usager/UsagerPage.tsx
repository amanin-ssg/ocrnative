import { Stepper } from "@codegouvfr/react-dsfr/Stepper";
import { useId, useState } from "react";
import { useHorloge } from "../shared/horloge/useHorloge";
import { PageTitle } from "../shared/page/PageTitle";
import { AideCarte } from "./saisie/AideCarte";
import { FormulaireIdentite } from "./saisie/FormulaireIdentite";
import { SAISIE_VIDE, type SaisieIdentite } from "./saisie/saisieIdentite";
import { useEstPetitEcran } from "./saisie/useEstPetitEcran";
import {
  CHAMPS_DANS_L_ORDRE,
  type Champ,
  type ErreursSaisie,
  validerChamp,
  validerSaisie,
} from "./saisie/validation/validerSaisie";

/** Étape 1 du parcours usager : saisie de l'identité telle qu'elle figure sur la carte. */
export function UsagerPage() {
  const titreId = useId();
  // En mémoire seulement : ni localStorage ni sessionStorage (arbitrage du business owner).
  const [saisie, setSaisie] = useState<SaisieIdentite>(SAISIE_VIDE);
  const horloge = useHorloge();
  // Validés à la soumission ; ensuite, les champs signalés à la dernière soumission sont
  // revalidés à chaque modification (l'erreur disparaît dès que le champ est corrigé).
  const [erreurs, setErreurs] = useState<ErreursSaisie>({});
  const [champsSignales, setChampsSignales] = useState<readonly Champ[]>([]);

  const revalider = (nouvelle: SaisieIdentite, champs: readonly Champ[]) => {
    const revalidees: ErreursSaisie = {};
    for (const champ of champs) {
      const code = validerChamp(nouvelle, champ, horloge.aujourdhui());
      if (code !== undefined) revalidees[champ] = code;
    }
    return revalidees;
  };

  const modifier = (nouvelle: SaisieIdentite) => {
    setSaisie(nouvelle);
    setErreurs(revalider(nouvelle, champsSignales));
  };

  const soumettre = () => {
    const trouvees = validerSaisie(saisie, horloge.aujourdhui());
    setErreurs(trouvees);
    setChampsSignales(CHAMPS_DANS_L_ORDRE.filter((champ) => trouvees[champ] !== undefined));
  };

  const petitEcran = useEstPetitEcran();

  return (
    <>
      <PageTitle>Vos informations d'identité – Espace usager</PageTitle>
      {/* Le h1 précède le Stepper, dont react-dsfr rend le titre en h2. */}
      <h1 id={titreId}>Vos informations d'identité</h1>
      <Stepper
        currentStep={1}
        stepCount={2}
        title="Vos informations"
        nextTitle="Votre carte d'identité"
      />
      <p className="fr-text--lead">
        Recopiez les informations exactement comme elles figurent au recto de votre carte d'identité
        (format carte bancaire, délivrée depuis 2021).
      </p>
      {/* Petit écran : l'aide repliée vient avant le formulaire (maquette « 4. Mobile »). */}
      {petitEcran && <AideCarte repliee />}
      <div className="fr-grid-row fr-grid-row--gutters">
        <div className="fr-col-12 fr-col-md-8">
          <FormulaireIdentite
            titreId={titreId}
            saisie={saisie}
            erreurs={erreurs}
            onChange={modifier}
            onSubmit={soumettre}
          />
        </div>
        {!petitEcran && (
          <div className="fr-col-12 fr-col-md-4">
            <AideCarte repliee={false} />
          </div>
        )}
      </div>
    </>
  );
}
