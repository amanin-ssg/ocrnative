import { Stepper } from "@codegouvfr/react-dsfr/Stepper";
import { Button } from "@codegouvfr/react-dsfr/Button";
import { useId, useState, type SyntheticEvent } from "react";
import { Link, Navigate } from "react-router";
import { AlerteErreurs } from "../../shared/formulaire/AlerteErreurs";
import { PageTitle } from "../../shared/page/PageTitle";
import { ChampFichier, ID_CHAMP_FICHIER, LIBELLE_FICHIER } from "../depot/ChampFichier";
import { TAILLE_MAX_DEPOT } from "../depot/configurationDepot";
import { messageFichier, type CodeFichier } from "../depot/reglesFichier";
import { useDepotFichier } from "../depot/useDepotFichier";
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
 * Étape 2 du parcours usager : dépôt du recto de la carte (US-6.4), contrôlé localement avant
 * tout envoi. Récapitule la saisie validée ; sans elle (accès direct, rechargement), renvoie à
 * l'étape 1.
 */
export function CartePage() {
  const recapId = useId();
  const { saisieValidee } = useParcoursUsager();
  const titre = useTitreFocalise<HTMLHeadingElement>();
  const formulaireId = useId();
  const depot = useDepotFichier(TAILLE_MAX_DEPOT);
  // Dernière tentative d'envoi refusée localement, pour le récapitulatif d'erreurs.
  const [soumission, setSoumission] = useState<{ code: CodeFichier; numero: number }>();
  if (saisieValidee === undefined) return <Navigate to="/usager" replace />;

  const envoyer = (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    const code = depot.verifier();
    // L'envoi au backend viendra avec le port DepotDossier (US-6.5, #60).
    setSoumission(code === undefined ? undefined : { code, numero: depot.tentatives + 1 });
  };

  const champs = CHAMPS_DANS_L_ORDRE.filter(
    (champ) => !(champ === "nomDUsage" && valeurAffichee(saisieValidee, champ) === ""),
  );

  return (
    <>
      {/* Comme à l'étape 1 : l'onglet signale l'erreur tant que le récapitulatif est affiché. */}
      <PageTitle>
        {`${soumission === undefined ? "" : "Erreur : "}Votre carte d'identité – Espace usager`}
      </PageTitle>
      {/* Le h1 précède le Stepper, dont react-dsfr rend le titre en h2. */}
      <h1 ref={titre} tabIndex={-1}>
        Votre carte d'identité
      </h1>
      <Stepper currentStep={2} stepCount={2} title="Votre carte d'identité" />
      {soumission !== undefined && (
        <AlerteErreurs
          liens={[
            {
              cible: ID_CHAMP_FICHIER,
              texte: `${LIBELLE_FICHIER} : ${messageFichier(soumission.code, TAILLE_MAX_DEPOT)}`,
            },
          ]}
          soumission={soumission.numero}
        />
      )}
      <form aria-labelledby={formulaireId} noValidate onSubmit={envoyer} className="fr-mb-6w">
        <h2 id={formulaireId} className="fr-h4">
          Le recto de votre carte
        </h2>
        <ChampFichier
          fichier={depot.fichier}
          erreur={depot.erreur}
          tailleMax={TAILLE_MAX_DEPOT}
          onChange={depot.choisir}
        />
        <Button type="submit">Envoyer mon dossier</Button>
      </form>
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
