import type {
  DemandeDeValidation,
  ErreurDeValidation,
  ResultatValidation,
  ValidationDossier,
} from "../../dossiers/ValidationDossier";
import { aLeCode, detailDuContrat, estObjet } from "./detailDuContrat";

/** Délai maximal de l'envoi, comme le dépôt : au-delà, la décision reste et l'agent réessaie. */
export const DELAI_MAXIMAL_VALIDATION_MS = 30_000;

const PANNE: ResultatValidation = { issue: "panne" };

/**
 * Adaptateur HTTP du port : `POST /api/agent/dossiers/{numero}/validation`
 * (contrat : docs/contrat-validation-dossier.json). Une réponse hors contrat est une panne.
 */
export class HttpValidationDossier implements ValidationDossier {
  private readonly baseUrl: string;
  private readonly delaiMaximalMs: number;

  constructor(
    baseUrl: string = document.baseURI,
    { delaiMaximalMs = DELAI_MAXIMAL_VALIDATION_MS }: { readonly delaiMaximalMs?: number } = {},
  ) {
    this.baseUrl = baseUrl;
    this.delaiMaximalMs = delaiMaximalMs;
  }

  async valider(numero: string, demande: DemandeDeValidation): Promise<ResultatValidation> {
    const adresse = new URL(
      `/api/agent/dossiers/${encodeURIComponent(numero)}/validation`,
      this.baseUrl,
    );
    try {
      const reponse = await fetch(adresse, {
        method: "POST",
        headers: { Accept: "application/json", "Content-Type": "application/json" },
        body: JSON.stringify(corpsDeLaDemande(demande)),
        signal: AbortSignal.timeout(this.delaiMaximalMs),
      });
      const contenu: unknown = await reponse.json();
      return resultatDeLaReponse(numero, reponse.status, contenu);
    } catch {
      return PANNE;
    }
  }
}

/** Corps du contrat : `correction` seulement pour une valeur corrigée. */
function corpsDeLaDemande({ champs, controleManuelAtteste }: DemandeDeValidation) {
  return {
    champs: champs.map(({ champ, retenue, correction }) =>
      retenue === "CORRECTION" ? { champ, retenue, correction } : { champ, retenue },
    ),
    controleManuelAtteste,
  };
}

function resultatDeLaReponse(numero: string, status: number, contenu: unknown): ResultatValidation {
  switch (status) {
    case 200: {
      const dossier = detailDuContrat(contenu);
      return dossier?.numero === numero && dossier.statut === "VALIDE"
        ? { issue: "valide", dossier }
        : PANNE;
    }
    case 400: {
      const erreurs = erreursDuContrat(contenu);
      return erreurs === undefined ? PANNE : { issue: "refusee", erreurs };
    }
    case 404:
      return aLeCode(contenu, "DOSSIER_INCONNU") ? { issue: "inconnu" } : PANNE;
    case 409:
      if (aLeCode(contenu, "DOSSIER_DEJA_VALIDE")) return { issue: "dejaValide" };
      return aLeCode(contenu, "DOSSIER_NON_VALIDABLE") ? { issue: "nonValidable" } : PANNE;
    default:
      return PANNE;
  }
}

/** Erreurs par champ d'un 400 ; `undefined` pour un corps mal formé ({ message }) ou vide. */
function erreursDuContrat(contenu: unknown): ErreurDeValidation[] | undefined {
  if (!estObjet(contenu) || !Array.isArray(contenu.erreurs)) return undefined;
  const erreurs: ErreurDeValidation[] = [];
  for (const erreur of contenu.erreurs as unknown[]) {
    if (!estObjet(erreur) || typeof erreur.champ !== "string" || typeof erreur.code !== "string")
      return undefined;
    erreurs.push({ champ: erreur.champ, code: erreur.code });
  }
  return erreurs.length === 0 ? undefined : erreurs;
}
