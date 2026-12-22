import { describe, expect, it } from "vitest";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_VALIDE,
} from "../../../test/contrats/consultationDossierContract";
import {
  DEMANDE_ECARTS,
  DETAIL_ECARTS_VALIDE,
  verifierContratValidationDossier,
} from "../../../test/contrats/validationDossierContract";
import { ConsultationDossierEnMemoire } from "./ConsultationDossierEnMemoire";
import { ValidationDossierEnMemoire } from "./ValidationDossierEnMemoire";

verifierContratValidationDossier("Le faux en mémoire", (_numero, resultat) => {
  const validation = new ValidationDossierEnMemoire(new ConsultationDossierEnMemoire());
  validation.repondre(resultat);
  return validation;
});

describe("ValidationDossierEnMemoire", () => {
  it("valide le dossier comme le backend et le rend validé à la consultation", async () => {
    const consultation = new ConsultationDossierEnMemoire();
    const validation = new ValidationDossierEnMemoire(consultation, {
      valideLe: DETAIL_VALIDE.valideLe ?? "",
    });

    const resultat = await validation.valider(DETAIL_AVEC_ECARTS.numero, DEMANDE_ECARTS);

    expect(resultat).toEqual({ issue: "valide", dossier: DETAIL_ECARTS_VALIDE });
    await expect(consultation.consulter(DETAIL_AVEC_ECARTS.numero)).resolves.toEqual({
      issue: "detail",
      dossier: DETAIL_ECARTS_VALIDE,
    });
    expect(validation.demandes).toEqual([
      { numero: DETAIL_AVEC_ECARTS.numero, demande: DEMANDE_ECARTS },
    ]);
  });

  it("écrit une date corrigée au format jj/mm/aaaa et garde la cause d'un échec", async () => {
    const consultation = new ConsultationDossierEnMemoire();
    const validation = new ValidationDossierEnMemoire(consultation);

    const resultat = await validation.valider(DETAIL_EN_ECHEC.numero, {
      champs: [
        {
          champ: "dateExpiration",
          retenue: "CORRECTION",
          correction: { jour: "3", mois: "5", annee: "2034" },
        },
      ],
      controleManuelAtteste: true,
    });

    if (resultat.issue !== "valide") throw new Error(resultat.issue);
    expect(resultat.dossier.causeEchec).toBe("DOCUMENT_NON_RECONNU");
    expect(resultat.dossier.champs.at(-1)).toMatchObject({
      valeurRetenue: "03/05/2034",
      origine: "CORRECTION",
    });
    expect(resultat.dossier.champs[0]).toMatchObject({
      valeurRetenue: "Dupont",
      origine: "SAISIE",
    });
  });

  it("refuse un second envoi : déjà validé", async () => {
    const validation = new ValidationDossierEnMemoire(new ConsultationDossierEnMemoire());
    await validation.valider(DETAIL_AVEC_ECARTS.numero, DEMANDE_ECARTS);

    await expect(validation.valider(DETAIL_AVEC_ECARTS.numero, DEMANDE_ECARTS)).resolves.toEqual({
      issue: "dejaValide",
    });
  });

  it("refuse un dossier pas encore lu, et ignore un numéro inconnu", async () => {
    const validation = new ValidationDossierEnMemoire(new ConsultationDossierEnMemoire());

    await expect(validation.valider(DETAIL_EN_ATTENTE.numero, DEMANDE_ECARTS)).resolves.toEqual({
      issue: "nonValidable",
    });
    await expect(validation.valider("OCR-2026-000999", DEMANDE_ECARTS)).resolves.toEqual({
      issue: "inconnu",
    });
  });
});
