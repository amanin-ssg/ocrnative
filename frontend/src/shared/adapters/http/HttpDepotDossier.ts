import type {
  DepotDossier,
  ErreurDepot,
  IdentiteDeposee,
  ResultatDepot,
} from "../../depot/DepotDossier";

const PANNE: ResultatDepot = { issue: "panne" };
const TROP_LOURD: ResultatDepot = {
  issue: "refuse",
  erreurs: [{ champ: "fichier", code: "FICHIER_TROP_LOURD" }],
};

/**
 * Adaptateur HTTP du port : `POST /api/dossiers` en multipart (partie `identite` en JSON,
 * partie `fichier`). Seul endroit, avec HttpBackendGateway, autorisé à appeler `fetch`.
 */
export class HttpDepotDossier implements DepotDossier {
  private readonly baseUrl: string;

  constructor(baseUrl: string = document.baseURI) {
    this.baseUrl = baseUrl;
  }

  async deposer(identite: IdentiteDeposee, fichier: File): Promise<ResultatDepot> {
    const corps = new FormData();
    corps.append("identite", new Blob([JSON.stringify(identite)], { type: "application/json" }));
    corps.append("fichier", fichier, fichier.name);
    let reponse: Response;
    try {
      reponse = await fetch(new URL("/api/dossiers", this.baseUrl), {
        method: "POST",
        headers: { Accept: "application/json" },
        body: corps,
      });
    } catch {
      return PANNE;
    }
    // Tout 413 vient d'un fichier trop lourd, même quand nginx répond en HTML.
    if (reponse.status === 413) return TROP_LOURD;
    const contenu = await lireJson(reponse);
    if (reponse.status === 201) {
      return aUnNumero(contenu) ? { issue: "depose", numero: contenu.numero } : PANNE;
    }
    if (reponse.status === 400) {
      const erreurs = erreursDuContrat(contenu);
      return erreurs === undefined ? PANNE : { issue: "refuse", erreurs };
    }
    return PANNE;
  }
}

async function lireJson(reponse: Response): Promise<unknown> {
  try {
    return await reponse.json();
  } catch {
    return undefined;
  }
}

function aUnNumero(contenu: unknown): contenu is { numero: string } {
  return (
    typeof contenu === "object" &&
    contenu !== null &&
    "numero" in contenu &&
    typeof contenu.numero === "string"
  );
}

/** Erreurs `{ champ, code }` du contrat, ou `undefined` si le corps n'est pas ce contrat. */
function erreursDuContrat(contenu: unknown): ErreurDepot[] | undefined {
  if (typeof contenu !== "object" || contenu === null || !("erreurs" in contenu)) return undefined;
  const erreurs: unknown = contenu.erreurs;
  if (!Array.isArray(erreurs) || erreurs.length === 0) return undefined;
  const valides = (erreurs as unknown[]).filter(
    (erreur): erreur is ErreurDepot =>
      typeof erreur === "object" &&
      erreur !== null &&
      "champ" in erreur &&
      "code" in erreur &&
      typeof erreur.champ === "string" &&
      typeof erreur.code === "string",
  );
  if (valides.length !== erreurs.length) return undefined;
  return valides.map(({ champ, code }) => ({ champ, code }));
}
