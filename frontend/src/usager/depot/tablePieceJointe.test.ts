import { describe, expect, it } from "vitest";
import table from "../../../../docs/regles-piece-jointe.csv?raw";
import { TAILLE_MAX_DEPOT } from "./configurationDepot";
import { validerFichier, type FichierDeclare } from "./reglesFichier";

/** Nom et type déclarés d'un fichier du type détecté par le backend. */
const DECLARE: Record<string, { name: string; type: string }> = {
  JPEG: { name: "carte.jpg", type: "image/jpeg" },
  PNG: { name: "carte.png", type: "image/png" },
  PDF: { name: "carte.pdf", type: "application/pdf" },
  AUTRE: { name: "carte.gif", type: "image/gif" },
};

type Ligne = {
  cas: string;
  taille: string;
  typeDetecte: string;
  lisible: string;
  pages: string;
  code: string;
};

const lignes: Ligne[] = table
  .split("\n")
  .slice(1)
  .filter((ligne) => ligne !== "")
  .map((ligne) => {
    const [cas = "", taille = "", typeDetecte = "", lisible = "", pages = "", code = ""] =
      ligne.split(";");
    return { cas, taille, typeDetecte, lisible, pages, code };
  });

/**
 * Le front ne lit pas le contenu : il rejoue les lignes que ses contrôles peuvent trancher,
 * c'est-à-dire sans fichier, vide, ou lisible d'une seule page (accord back/front, US-6.1).
 */
const rejouables = lignes.filter(
  (l) => l.taille === "" || l.taille === "0" || (l.lisible === "true" && l.pages === "1"),
);

function fichierDeLaLigne(ligne: Ligne): FichierDeclare | undefined {
  if (ligne.taille === "") return undefined;
  // Un fichier vide n'a pas de signature (AUTRE pour le backend) : on le déclare JPEG, le cas
  // de l'usager qui choisit une photo vide ; le front le refuse alors comme illisible.
  const declare = ligne.taille === "0" ? DECLARE.JPEG : DECLARE[ligne.typeDetecte];
  if (declare === undefined) throw new Error(`Type détecté inconnu : ${ligne.typeDetecte}`);
  return { ...declare, size: Number(ligne.taille) };
}

describe("Table des règles de la pièce jointe (docs/regles-piece-jointe.csv)", () => {
  it("est lue et contient des lignes rejouables par le front", () => {
    expect(lignes.length).toBeGreaterThan(0);
    expect(rejouables.length).toBeGreaterThanOrEqual(8);
  });

  it.each(rejouables.map((l) => [l.cas, l] as const))("%s", (_cas, ligne) => {
    const attendu = ligne.code === "" ? undefined : ligne.code;
    expect(validerFichier(fichierDeLaLigne(ligne), TAILLE_MAX_DEPOT)).toBe(attendu);
  });
});
