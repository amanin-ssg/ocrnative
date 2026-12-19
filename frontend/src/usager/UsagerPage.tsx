import { Stepper } from "@codegouvfr/react-dsfr/Stepper";
import { useId } from "react";
import { useNavigate } from "react-router";
import { PageTitle } from "../shared/page/PageTitle";
import { useParcoursUsager } from "./parcours/useParcoursUsager";
import { CHANGEMENT_D_ETAPE, useTitreFocalise } from "./parcours/useTitreFocalise";
import { AideCarte } from "./saisie/AideCarte";
import { FormulaireIdentite } from "./saisie/FormulaireIdentite";
import { RecapitulatifErreurs } from "./saisie/RecapitulatifErreurs";
import { useEstPetitEcran } from "./saisie/useEstPetitEcran";
import { useValidationSaisie } from "./saisie/useValidationSaisie";

/** Étape 1 du parcours usager : saisie de l'identité telle qu'elle figure sur la carte. */
export function UsagerPage() {
  const titreId = useId();
  const { saisie, erreurs, soumission, modifier, soumettre } = useValidationSaisie();
  const { valider } = useParcoursUsager();
  const naviguer = useNavigate();
  const titre = useTitreFocalise<HTMLHeadingElement>();
  const petitEcran = useEstPetitEcran();

  return (
    <>
      <PageTitle>
        {`${soumission === undefined ? "" : "Erreur : "}Vos informations d'identité – Espace usager`}
      </PageTitle>
      {/* Le h1 précède le Stepper, dont react-dsfr rend le titre en h2. */}
      <h1 id={titreId} ref={titre} tabIndex={-1}>
        Vos informations d'identité
      </h1>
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
          {soumission !== undefined && (
            <RecapitulatifErreurs
              erreurs={soumission.erreurs}
              saisie={soumission.saisie}
              soumission={soumission.numero}
            />
          )}
          <FormulaireIdentite
            titreId={titreId}
            saisie={saisie}
            erreurs={erreurs}
            onChange={modifier}
            onSubmit={() => {
              const trouvees = soumettre();
              if (Object.keys(trouvees).length === 0) {
                valider(saisie);
                void naviguer("/usager/carte", { state: CHANGEMENT_D_ETAPE });
              }
            }}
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
