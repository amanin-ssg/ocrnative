/** Codes de la pièce jointe, partagés avec le domaine backend (US-6.1). */
export type CodeFichier =
  | "FICHIER_OBLIGATOIRE"
  | "FORMAT_NON_ACCEPTE"
  | "FICHIER_TROP_LOURD"
  | "PDF_PLUSIEURS_PAGES"
  | "FICHIER_ILLISIBLE";

/** Ce que le navigateur déclare d'un fichier choisi : nom, taille, type MIME (peut être vide). */
export type FichierDeclare = { name: string; size: number; type: string };

const KO = 1024;
const MO = 1024 * KO;

/** Extensions acceptées et types déclarés qui leur correspondent. */
const FORMATS: Record<string, string> = {
  jpg: "image/jpeg",
  jpeg: "image/jpeg",
  png: "image/png",
  pdf: "application/pdf",
};

/** Valeur de l'attribut `accept` : une aide au choix, jamais une validation. */
export const EXTENSIONS_ACCEPTEES = Object.keys(FORMATS)
  .map((extension) => `.${extension}`)
  .join(",");

const decimale = (valeur: number) =>
  (Math.round(valeur * 10) / 10).toLocaleString("fr-FR", { maximumFractionDigits: 1 });

/** Taille lisible, en base 1024 comme le backend : « 2,4 Mo », « 512 Ko », « 800 octets ». */
export function formaterTaille(octets: number): string {
  if (octets >= MO) return `${decimale(octets / MO)} Mo`;
  if (octets >= KO) return `${decimale(octets / KO)} Ko`;
  return `${String(octets)} ${octets > 1 ? "octets" : "octet"}`;
}

/**
 * Contrôles locaux, avant tout envoi : présence, format (extension et type déclaré), fichier
 * vide, taille. Le type réel et le nombre de pages d'un PDF ne sont vérifiés que par le backend.
 */
export function validerFichier(
  fichier: FichierDeclare | undefined,
  tailleMax: number,
): CodeFichier | undefined {
  if (fichier === undefined) return "FICHIER_OBLIGATOIRE";
  const extension = /\.([^.]+)$/.exec(fichier.name)?.[1]?.toLowerCase() ?? "";
  const typeAttendu = FORMATS[extension];
  // Un type non déclaré (selon le navigateur ou le système) ne contredit pas l'extension.
  if (typeAttendu === undefined || (fichier.type !== "" && fichier.type !== typeAttendu)) {
    return "FORMAT_NON_ACCEPTE";
  }
  if (fichier.size === 0) return "FICHIER_ILLISIBLE";
  if (fichier.size > tailleMax) return "FICHIER_TROP_LOURD";
  return undefined;
}

/** Messages exacts d'US-6.1 ; la taille maximale y est un paramètre, jamais écrite en dur. */
export function messageFichier(code: CodeFichier, tailleMax: number): string {
  const messages: Record<CodeFichier, string> = {
    FICHIER_OBLIGATOIRE: "Ajoutez la photo ou le scan du recto de votre carte",
    FORMAT_NON_ACCEPTE: "Le fichier doit être au format JPG, PNG ou PDF",
    FICHIER_TROP_LOURD: `Le fichier dépasse ${formaterTaille(tailleMax)} : choisissez un fichier plus léger`,
    PDF_PLUSIEURS_PAGES: "Le PDF doit contenir une seule page : le recto de votre carte",
    FICHIER_ILLISIBLE: "Le fichier est vide ou illisible : choisissez un autre fichier",
  };
  return messages[code];
}
