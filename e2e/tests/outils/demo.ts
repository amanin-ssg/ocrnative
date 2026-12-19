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

export type DossierEnBase = { statut: string; reference: string; taille: number };

/** Dossier portant ce numéro, lu dans PostgreSQL ; `undefined` s'il n'existe pas. */
export function dossierEnBase(numero: string): DossierEnBase | undefined {
  if (!/^OCR-\d{4}-\d{6}$/.test(numero)) throw new Error(`Numéro inattendu : ${numero}`);
  const ligne = compose(
    "exec",
    "-T",
    "postgres",
    "sh",
    "-c",
    'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tA -F ";" -c "$0"',
    `SELECT statut, piece_reference, piece_taille FROM dossier WHERE numero = '${numero}'`,
  );
  if (ligne === "") return undefined;
  const [statut = "", reference = "", taille = ""] = ligne.split(";");
  return { statut, reference, taille: Number(taille) };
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
