/** Codes de la pièce jointe, partagés avec le domaine backend (US-6.1). */
export type CodeFichier =
  | "FICHIER_OBLIGATOIRE"
  | "FORMAT_NON_ACCEPTE"
  | "FICHIER_TROP_LOURD"
  | "PDF_PLUSIEURS_PAGES"
  | "FICHIER_ILLISIBLE";

const CODES_FICHIER: readonly string[] = [
  "FICHIER_OBLIGATOIRE",
  "FORMAT_NON_ACCEPTE",
  "FICHIER_TROP_LOURD",
  "PDF_PLUSIEURS_PAGES",
  "FICHIER_ILLISIBLE",
] satisfies readonly CodeFichier[];

/** Le code renvoyé par le serveur est-il un code de fichier connu du front ? */
export function estCodeFichier(code: string): code is CodeFichier {
  return CODES_FICHIER.includes(code);
}

/** Ce que le navigateur déclare d'un fichier choisi : nom, taille, type MIME (peut être vide). */
export type FichierDeclare = { name: string; size: number; type: string };

const KO = 1024;
const MO = 1024 * KO;

/**
 * Extensions acceptées et types déclarés qui leur correspondent, alias compris : certains
 * systèmes déclarent image/pjpeg ou application/x-pdf, que le backend accepte (il détecte le
 * type par le contenu).
 */
const JPEG = ["image/jpeg", "image/pjpeg", "image/jpg"];
const FORMATS: Record<string, readonly string[]> = {
  jpg: JPEG,
  jpeg: JPEG,
  png: ["image/png", "image/x-png"],
  pdf: ["application/pdf", "application/x-pdf"],
};

/** Valeur de l'attribut `accept` : une aide au choix, jamais une validation. */
export const EXTENSIONS_ACCEPTEES = Object.keys(FORMATS)
  .map((extension) => `.${extension}`)
  .join(",");

const decimale = (valeur: number) =>
  (Math.round(valeur * 10) / 10).toLocaleString("fr-FR", { maximumFractionDigits: 1 });

/**
 * Taille lisible arrondie au plus proche, en base 1024 comme le backend : « 10 Mo », « 512 Ko »,
 * « 800 octets ». Pour la taille maximale, un nombre rond.
 */
export function formaterTaille(octets: number): string {
  if (octets >= MO) return `${decimale(octets / MO)} Mo`;
  if (octets >= KO) return `${decimale(octets / KO)} Ko`;
  return `${String(octets)} ${octets > 1 ? "octets" : "octet"}`;
}

/**
 * Taille d'un fichier choisi, arrondie au dixième supérieur : un fichier à peine trop lourd
 * ne s'affiche jamais « 10 Mo » sous le message « dépasse 10 Mo ». Calcul en entiers, sans
 * erreur de flottant (2 516 582 octets restent « 2,4 Mo »).
 */
export function formaterTailleFichier(octets: number): string {
  const enDixiemes = (unite: number) => Math.ceil((octets * 10) / unite) / 10;
  if (octets >= MO) return `${enDixiemes(MO).toLocaleString("fr-FR")} Mo`;
  if (octets >= KO) return `${enDixiemes(KO).toLocaleString("fr-FR")} Ko`;
  return formaterTaille(octets);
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
  const typesAttendus = FORMATS[extension];
  // Un type non déclaré (selon le navigateur ou le système) ne contredit pas l'extension.
  if (
    typesAttendus === undefined ||
    (fichier.type !== "" && !typesAttendus.includes(fichier.type))
  ) {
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
