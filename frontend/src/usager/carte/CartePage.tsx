import { Stepper } from "@codegouvfr/react-dsfr/Stepper";
import { Button } from "@codegouvfr/react-dsfr/Button";
import { useEffect, useId, useRef, useState, type SyntheticEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router";
import type { ResultatDepot } from "../../shared/depot/DepotDossier";
import { useDepotDossier } from "../../shared/depot/useDepotDossier";
import { AlerteErreurs } from "../../shared/formulaire/AlerteErreurs";
import { PageTitle } from "../../shared/page/PageTitle";
import { ChampFichier, ID_CHAMP_FICHIER, LIBELLE_FICHIER } from "../depot/ChampFichier";
import { TAILLE_MAX_DEPOT } from "../depot/configurationDepot";
import { interpreterRefus } from "../depot/interpreterRefus";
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
} from "../../shared/identite/saisieIdentite";
import {
  normaliserNumeroDocument,
  normaliserTexte,
} from "../../shared/identite/validation/validationTexte";
import { CHAMPS_DANS_L_ORDRE } from "../../shared/identite/validation/validerSaisie";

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
 * l'envoi au backend par le port DepotDossier (US-6.5). Récapitule la saisie validée ; sans elle
 * (accès direct, rechargement, parcours terminé), renvoie à l'étape 1.
 */
export function CartePage() {
  const recapId = useId();
  const { saisieValidee } = useParcoursUsager();
  const titre = useTitreFocalise<HTMLHeadingElement>();
  const formulaireId = useId();
  const depot = useDepotFichier(TAILLE_MAX_DEPOT);
  // Dernière tentative d'envoi refusée localement, pour le récapitulatif d'erreurs.
  const [soumission, setSoumission] = useState<{ code: CodeFichier; numero: number }>();
  const { envoiEnCours, panne, depose, envoyerDossier } = useEnvoiDossier();
  if (saisieValidee === undefined) {
    // Juste après le dépôt, la saisie est effacée pendant la navigation vers la confirmation.
    return depose ? null : <Navigate to="/usager" replace />;
  }

  const signalerFichier = (code: CodeFichier) => {
    setSoumission((precedente) => ({ code, numero: (precedente?.numero ?? 0) + 1 }));
  };

  const envoyer = (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (envoiEnCours) return;
    const code = depot.verifier();
    if (code !== undefined) {
      signalerFichier(code);
      return;
    }
    setSoumission(undefined);
    if (depot.fichier === undefined) return;
    void envoyerDossier(saisieValidee, depot.fichier, (refus) => {
      depot.signaler(refus);
      signalerFichier(refus);
    });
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
        {panne !== undefined && <AlertePanne numero={panne} />}
        <ChampFichier
          fichier={depot.fichier}
          erreur={depot.erreur}
          tailleMax={TAILLE_MAX_DEPOT}
          onChange={depot.choisir}
        />
        <Button type="submit" disabled={envoiEnCours}>
          Envoyer mon dossier
        </Button>
        {/* Zone présente dès l'affichage, pour que son changement soit annoncé. */}
        <p role="status" className="fr-text--sm fr-mt-1w fr-mb-0">
          {envoiEnCours ? "Envoi en cours…" : ""}
        </p>
        <p className="fr-text--sm fr-mt-1w fr-mb-0">
          En envoyant, vous transmettez vos informations et la photo de votre carte pour
          vérification.
        </p>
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
          // Pendant l'envoi, quitter l'étape ferait arriver la confirmation depuis l'étape 1.
          aria-disabled={envoiEnCours ? true : undefined}
          onClick={(event) => {
            if (envoiEnCours) event.preventDefault();
          }}
          className="fr-link fr-icon-arrow-left-line fr-link--icon-left"
        >
          Modifier mes informations
        </Link>
      </section>
    </>
  );
}

/** Alerte d'échec d'envoi (maquette « 7. Échec de l'envoi »), focalisée à chaque échec. */
function AlertePanne({ numero }: { numero: number }) {
  const alerte = useRef<HTMLDivElement>(null);
  const titreId = useId();
  useEffect(() => {
    alerte.current?.focus();
  }, [numero]);
  return (
    <div
      ref={alerte}
      tabIndex={-1}
      role="alert"
      aria-labelledby={titreId}
      className="fr-alert fr-alert--error fr-mb-3w"
    >
      <h3 id={titreId} className="fr-alert__title">
        Envoi impossible
      </h3>
      <p>
        Votre dossier n'a pas pu être envoyé. Vos informations et votre fichier sont conservés :
        réessayez dans quelques instants.
      </p>
    </div>
  );
}

/**
 * Envoi du dossier par le port DepotDossier : un seul envoi à la fois, même sur un double clic.
 * Succès : fin du parcours et page de confirmation. Refus d'un champ d'identité : retour à
 * l'étape 1 avec ses erreurs. Panne ou refus incompréhensible : alerte, tout est conservé.
 */
function useEnvoiDossier() {
  const port = useDepotDossier();
  const { terminer, renvoyerErreurs } = useParcoursUsager();
  const naviguer = useNavigate();
  const [envoiEnCours, setEnvoiEnCours] = useState(false);
  // Numéro de l'échec, pour refocaliser l'alerte à chaque nouvel échec.
  const [panne, setPanne] = useState<number>();
  const [depose, setDepose] = useState(false);
  // Garde synchrone : l'état React n'est pas encore à jour au second clic d'un double clic.
  const verrou = useRef(false);

  const envoyerDossier = async (
    saisie: SaisieIdentite,
    fichier: File,
    refuserFichier: (code: CodeFichier) => void,
  ) => {
    if (verrou.current) return;
    verrou.current = true;
    setEnvoiEnCours(true);
    setPanne(undefined);
    let resultat: ResultatDepot;
    try {
      resultat = await port.deposer(saisie, fichier);
    } catch {
      // Le port ne doit pas rejeter ; si un bug le fait, l'usager peut au moins réessayer.
      resultat = { issue: "panne" };
    } finally {
      verrou.current = false;
      setEnvoiEnCours(false);
    }

    if (resultat.issue === "depose") {
      setDepose(true);
      terminer(resultat.numero);
      void naviguer("/usager/confirmation", { replace: true, state: CHANGEMENT_D_ETAPE });
      return;
    }
    const refus = resultat.issue === "refuse" ? interpreterRefus(resultat.erreurs) : undefined;
    if (refus === undefined) {
      setPanne((precedente) => (precedente ?? 0) + 1);
    } else if (Object.keys(refus.identite).length > 0) {
      renvoyerErreurs(refus.identite);
      void naviguer("/usager", { state: CHANGEMENT_D_ETAPE });
    } else if (refus.fichier !== undefined) {
      refuserFichier(refus.fichier);
    }
  };

  return { envoiEnCours, panne, depose, envoyerDossier };
}
