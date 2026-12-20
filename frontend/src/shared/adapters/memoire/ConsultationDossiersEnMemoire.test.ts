import { describe, expect, it } from "vitest";
import {
  DOSSIERS_DU_CONTRAT,
  verifierContratConsultationDossiers,
} from "../../../test/contrats/consultationDossiersContract";
import { ConsultationDossiersEnMemoire } from "./ConsultationDossiersEnMemoire";

verifierContratConsultationDossiers(
  "Le faux en mémoire",
  (resultat) => new ConsultationDossiersEnMemoire(resultat),
);

describe("ConsultationDossiersEnMemoire", () => {
  it("renvoie par défaut une liste vide", async () => {
    await expect(new ConsultationDossiersEnMemoire().lister()).resolves.toEqual({
      issue: "liste",
      dossiers: [],
    });
  });

  it("change de réponse pour les consultations suivantes et les compte", async () => {
    const consultation = new ConsultationDossiersEnMemoire({ issue: "panne" });
    await consultation.lister();

    consultation.repondre({ issue: "liste", dossiers: DOSSIERS_DU_CONTRAT });

    await expect(consultation.lister()).resolves.toEqual({
      issue: "liste",
      dossiers: DOSSIERS_DU_CONTRAT,
    });
    expect(consultation.consultations).toBe(2);
  });

  it("filtre la liste sur un statut, comme l'API, et garde les filtres demandés", async () => {
    const consultation = new ConsultationDossiersEnMemoire({
      issue: "liste",
      dossiers: DOSSIERS_DU_CONTRAT,
    });

    const resultat = await consultation.lister("OCR_TERMINE");

    expect(resultat).toEqual({
      issue: "liste",
      dossiers: DOSSIERS_DU_CONTRAT.filter((d) => d.statut === "OCR_TERMINE"),
    });
    expect(consultation.demandes).toEqual(["OCR_TERMINE"]);
  });
});
