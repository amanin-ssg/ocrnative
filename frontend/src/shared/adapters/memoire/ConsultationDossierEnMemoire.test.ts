import { describe, expect, it } from "vitest";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  verifierContratConsultationDossier,
  verifierContratDocumentDuDossier,
} from "../../../test/contrats/consultationDossierContract";
import { ConsultationDossierEnMemoire } from "./ConsultationDossierEnMemoire";

verifierContratConsultationDossier("Le faux en mémoire", (_numero, resultat) => {
  const faux = new ConsultationDossierEnMemoire([]);
  if (resultat.issue === "detail") faux.ajouter(resultat.dossier);
  if (resultat.issue === "panne") faux.tomberEnPanne();
  return faux;
});

verifierContratDocumentDuDossier("Le faux en mémoire", (numero, resultat) => {
  const faux = new ConsultationDossierEnMemoire();
  if (resultat.issue === "document") faux.deposerDocument(numero, resultat.image);
  if (resultat.issue === "introuvable") faux.perdreDocument(numero);
  if (resultat.issue === "panne") faux.documentEnPanne();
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

  it("a par défaut un recto pour chaque dossier du contrat, en image comme le backend", async () => {
    const faux = new ConsultationDossierEnMemoire();

    const types = [];
    for (const numero of ["OCR-2026-000003", "OCR-2026-000002", "OCR-2026-000001"]) {
      const resultat = await faux.document(numero);
      types.push(resultat.issue === "document" ? resultat.image.type : resultat.issue);
    }

    // 000003 est un PNG, 000002 un JPEG, 000001 un PDF, rendu en PNG par le backend.
    expect(types).toEqual(["image/png", "image/jpeg", "image/png"]);
  });

  it("compte les documents demandés et sort de panne avec retablirDocument()", async () => {
    const faux = new ConsultationDossierEnMemoire();
    faux.documentEnPanne();
    await faux.document("OCR-2026-000003");

    faux.retablirDocument();

    await expect(faux.document("OCR-2026-000003")).resolves.toMatchObject({ issue: "document" });
    expect(faux.documentsDemandes).toEqual(["OCR-2026-000003", "OCR-2026-000003"]);
  });

  it("répond « introuvable » pour un dossier sans pièce", async () => {
    await expect(new ConsultationDossierEnMemoire([]).document("OCR-2026-000003")).resolves.toEqual(
      {
        issue: "introuvable",
      },
    );
  });
});
