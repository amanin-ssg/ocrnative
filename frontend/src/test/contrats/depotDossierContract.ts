import { describe, expect, it } from "vitest";
import type { DepotDossier, IdentiteDeposee, ResultatDepot } from "../../shared/depot/DepotDossier";

export const IDENTITE_DE_TEST: IdentiteDeposee = {
  nomDeNaissance: "Dupont",
  nomDUsage: "",
  prenoms: "Marie, Louise",
  dateDeNaissance: { jour: "14", mois: "07", annee: "1990" },
  lieuDeNaissance: "Lyon (69)",
  numeroDocument: "ab12 cd345",
  dateExpiration: { jour: "03", mois: "05", annee: "2033" },
};

export const fichierDeTest = () => new File(["recto"], "carte-recto.jpg", { type: "image/jpeg" });

/**
 * Suite de tests du port, jouée par le faux en mémoire et par l'adaptateur HTTP : ils doivent
 * se comporter de la même façon.
 *
 * @param preparer met le backend (réel ou simulé) dans l'état voulu et renvoie le port.
 */
export function verifierContratDepotDossier(
  nom: string,
  preparer: (resultat: ResultatDepot) => DepotDossier,
) {
  describe(`${nom} respecte le contrat de DepotDossier`, () => {
    it.each<[string, ResultatDepot]>([
      ["un dossier déposé", { issue: "depose", numero: "OCR-2026-000042" }],
      [
        "un refus",
        {
          issue: "refuse",
          erreurs: [
            { champ: "prenoms", code: "OBLIGATOIRE" },
            { champ: "fichier", code: "PDF_PLUSIEURS_PAGES" },
          ],
        },
      ],
      ["une panne", { issue: "panne" }],
    ])("renvoie %s", async (_cas, attendu) => {
      const depot = preparer(attendu);

      await expect(depot.deposer(IDENTITE_DE_TEST, fichierDeTest())).resolves.toEqual(attendu);
    });
  });
}
