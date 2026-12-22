import { describe, expect, it } from "vitest";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  verifierContratConsultationDossier,
} from "../../../test/contrats/consultationDossierContract";
import { ConsultationDossierEnMemoire } from "./ConsultationDossierEnMemoire";

verifierContratConsultationDossier("Le faux en mémoire", (_numero, resultat) => {
  const faux = new ConsultationDossierEnMemoire([]);
  if (resultat.issue === "detail") faux.ajouter(resultat.dossier);
  if (resultat.issue === "panne") faux.tomberEnPanne();
  return faux;
});

describe("ConsultationDossierEnMemoire", () => {
  it("connaît par défaut les dossiers du contrat", async () => {
    await expect(new ConsultationDossierEnMemoire().consulter("OCR-2026-000003")).resolves.toEqual({
      issue: "detail",
      dossier: DETAIL_AVEC_ECARTS,
    });
  });

  it("remplace un dossier et compte les consultations", async () => {
    const faux = new ConsultationDossierEnMemoire([DETAIL_EN_ATTENTE]);
    await faux.consulter(DETAIL_EN_ATTENTE.numero);

    faux.ajouter({ ...DETAIL_EN_ATTENTE, statut: "OCR_EN_COURS" });

    await expect(faux.consulter(DETAIL_EN_ATTENTE.numero)).resolves.toMatchObject({
      dossier: { statut: "OCR_EN_COURS" },
    });
    expect(faux.consultations).toEqual([DETAIL_EN_ATTENTE.numero, DETAIL_EN_ATTENTE.numero]);
  });

  it("sort de panne avec retablir()", async () => {
    const faux = new ConsultationDossierEnMemoire();
    faux.tomberEnPanne();
    await expect(faux.consulter("OCR-2026-000003")).resolves.toEqual({ issue: "panne" });

    faux.retablir();

    await expect(faux.consulter("OCR-2026-000003")).resolves.toMatchObject({ issue: "detail" });
  });
});
