import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

/**
 * Accès en lecture à la démo docker compose, pour vérifier ce que l'interface ne montre pas :
 * le dossier en base et sa pièce sur le volume « documents » (US-6.6).
 */
const COMPOSE = fileURLToPath(new URL("../../../docker-compose.yml", import.meta.url));
const REPERTOIRE_DOCUMENTS = "/var/lib/ocrnative/documents";

function compose(...args: string[]): string {
  try {
    return execFileSync("docker", ["compose", "-f", COMPOSE, ...args], { encoding: "utf8" }).trim();
  } catch (cause) {
    throw new Error(
      "Ce scénario lit la base et le volume de la démo docker compose (docker-compose.yml de la " +
        "racine, projet par défaut) : lancez-la avec « docker compose up --build --wait ».",
      { cause },
    );
  }
}

/** Lignes d'une requête SQL lue dans PostgreSQL, colonnes séparées par « | ». */
function requete(sql: string): string[][] {
  const sortie = compose(
    "exec",
    "-T",
    "postgres",
    "sh",
    "-c",
    'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tA -F "|" -c "$0"',
    sql,
  );
  return sortie === "" ? [] : sortie.split("\n").map((ligne) => ligne.split("|"));
}

function verifierNumero(numero: string) {
  if (!/^OCR-\d{4}-\d{6}$/.test(numero)) throw new Error(`Numéro inattendu : ${numero}`);
}

export type DossierEnBase = {
  statut: string;
  reference: string;
  taille: number;
  /** Cause d'un dossier OCR_ECHEC (#8), vide sinon. */
  causeEchec: string;
};

/** Dossier portant ce numéro, lu dans PostgreSQL ; `undefined` s'il n'existe pas. */
export function dossierEnBase(numero: string): DossierEnBase | undefined {
  verifierNumero(numero);
  const [ligne] = requete(
    "SELECT statut, piece_reference, piece_taille, coalesce(cause_echec_ocr, '') " +
      `FROM dossier WHERE numero = '${numero}'`,
  );
  if (ligne === undefined) return undefined;
  const [statut = "", reference = "", taille = "", causeEchec = ""] = ligne;
  return { statut, reference, taille: Number(taille), causeEchec };
}

/**
 * Textes lus par l'OCR pour ce dossier (table lecture_ocr, #8), dans l'ordre : nom, prénoms,
 * date de naissance, lieu, numéro du document, date d'expiration ; `undefined` sans lecture.
 */
export function lectureOcr(numero: string): string[] | undefined {
  verifierNumero(numero);
  const [ligne] = requete(
    "SELECT l.nom_de_naissance_texte, l.prenoms_texte, l.date_de_naissance_texte, " +
      "l.lieu_de_naissance_texte, l.numero_document_texte, l.date_expiration_texte " +
      `FROM lecture_ocr l JOIN dossier d ON d.id = l.dossier_id WHERE d.numero = '${numero}'`,
  );
  return ligne;
}

export type ChampCompare = { champ: string; verdict: string; motif: string };

/**
 * Comparaison saisie / lecture du dossier (table comparaison_champ, #9), dans l'ordre du
 * formulaire ; vide si le dossier n'en a pas (lecture pas finie ou en échec).
 */
export function comparaison(numero: string): ChampCompare[] {
  verifierNumero(numero);
  return requete(
    "SELECT c.champ, c.verdict, coalesce(c.motif, '') FROM comparaison_champ c " +
      `JOIN dossier d ON d.id = c.dossier_id WHERE d.numero = '${numero}' ORDER BY c.ordre`,
  ).map(([champ = "", verdict = "", motif = ""]) => ({ champ, verdict, motif }));
}

/** Empreinte SHA-256 de la pièce stockée sur le volume des documents, vue du backend. */
export function empreinteDeLaPiece(reference: string): string {
  if (!/^[0-9a-f-]{36}$/.test(reference)) throw new Error(`Référence inattendue : ${reference}`);
  const sortie = compose(
    "exec",
    "-T",
    "backend",
    "sha256sum",
    `${REPERTOIRE_DOCUMENTS}/${reference}`,
  );
  return sortie.split(/\s+/)[0] ?? "";
}

export type ValeurRetenue = {
  champ: string;
  origine: string;
  valeur: string;
  correctionBrute: string;
};

/**
 * Valeurs retenues par l'agent pour ce dossier (table valeur_retenue, #12), dans l'ordre du
 * formulaire ; vide tant que le dossier n'est pas validé.
 */
export function valeursRetenues(numero: string): ValeurRetenue[] {
  verifierNumero(numero);
  return requete(
    "SELECT v.champ, v.origine, v.valeur, coalesce(v.correction_brute, '') FROM valeur_retenue v " +
      `JOIN dossier d ON d.id = v.dossier_id WHERE d.numero = '${numero}' ORDER BY v.ordre`,
  ).map(([champ = "", origine = "", valeur = "", correctionBrute = ""]) => ({
    champ,
    origine,
    valeur,
    correctionBrute,
  }));
}
