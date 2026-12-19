import { describe, expect, it } from "vitest";
import {
  fichierDeTest,
  IDENTITE_DE_TEST,
  verifierContratDepotDossier,
} from "../../../test/contrats/depotDossierContract";
import { DepotDossierEnMemoire } from "./DepotDossierEnMemoire";

verifierContratDepotDossier(
  "Le faux en mémoire",
  (resultat) => new DepotDossierEnMemoire(resultat),
);

describe("DepotDossierEnMemoire", () => {
  it("garde les dépôts reçus, pour les tests de composants", async () => {
    const depot = new DepotDossierEnMemoire();
    const fichier = fichierDeTest();

    await depot.deposer(IDENTITE_DE_TEST, fichier);

    expect(depot.depots).toEqual([{ identite: IDENTITE_DE_TEST, fichier }]);
  });

  it("dépose par défaut avec le numéro OCR-2026-000042", async () => {
    await expect(
      new DepotDossierEnMemoire().deposer(IDENTITE_DE_TEST, fichierDeTest()),
    ).resolves.toEqual({
      issue: "depose",
      numero: "OCR-2026-000042",
    });
  });
});
