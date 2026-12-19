import { Stepper } from "@codegouvfr/react-dsfr/Stepper";
import { useId } from "react";
import { Link, Navigate } from "react-router";
import { PageTitle } from "../../shared/page/PageTitle";
import { useParcoursUsager } from "../parcours/useParcoursUsager";
import { CHANGEMENT_D_ETAPE, useTitreFocalise } from "../parcours/useTitreFocalise";
import {
  LIBELLES,
  type ChampDate,
  type ChampTexte,
  type DateSaisie,
  type SaisieIdentite,
} from "../saisie/saisieIdentite";
import { normaliserNumeroDocument, normaliserTexte } from "../saisie/validation/validationTexte";
import { CHAMPS_DANS_L_ORDRE } from "../saisie/validation/validerSaisie";

const deuxChiffres = (valeur: string) => normaliserTexte(valeur).padStart(2, "0");

function formaterDate(date: DateSaisie): string {
  return `${deuxChiffres(date.jour)}/${deuxChiffres(date.mois)}/${normaliserTexte(date.annee)}`;
}

/** Valeur telle que le domaine la comparera : normalisée, date au format jj/mm/aaaa. */
function valeurAffichee(saisie: SaisieIdentite, champ: ChampTexte | ChampDate): string {
  if (champ === "dateDeNaissance" || champ === "dateExpiration") return formaterDate(saisie[champ]);
  if (champ === "numeroDocument") return normaliserNumeroDocument(saisie[champ]);
  return normaliserTexte(saisie[champ]);
}

/**
 * Étape 2 du parcours usager : emplacement du dépôt de la carte, que #6 complétera. Récapitule
 * la saisie validée ; sans elle (accès direct, rechargement), renvoie à l'étape 1.
 */
export function CartePage() {
  const recapId = useId();
  const { saisieValidee } = useParcoursUsager();
  const titre = useTitreFocalise<HTMLHeadingElement>();
  if (saisieValidee === undefined) return <Navigate to="/usager" replace />;

  const champs = CHAMPS_DANS_L_ORDRE.filter(
    (champ) => !(champ === "nomDUsage" && valeurAffichee(saisieValidee, champ) === ""),
  );

  return (
    <>
      <PageTitle>Votre carte d'identité – Espace usager</PageTitle>
      {/* Le h1 précède le Stepper, dont react-dsfr rend le titre en h2. */}
      <h1 ref={titre} tabIndex={-1}>
        Votre carte d'identité
      </h1>
      <Stepper currentStep={2} stepCount={2} title="Votre carte d'identité" />
      <p className="fr-text--lead">
        Le dépôt de la photo du recto de votre carte arrive dans une prochaine version.
      </p>
      <section aria-labelledby={recapId} className="fr-mb-4w">
        <h2 id={recapId} className="fr-h4">
          Vos informations
        </h2>
        <dl>
          {champs.map((champ) => (
            <div key={champ} className="fr-mb-2w">
              <dt className="fr-text--bold fr-mb-0">{LIBELLES[champ]}</dt>
              <dd className="fr-ml-0">{valeurAffichee(saisieValidee, champ)}</dd>
            </div>
          ))}
        </dl>
        <Link
          to="/usager"
          state={CHANGEMENT_D_ETAPE}
          className="fr-link fr-icon-arrow-left-line fr-link--icon-left"
        >
          Modifier mes informations
        </Link>
      </section>
    </>
  );
}
