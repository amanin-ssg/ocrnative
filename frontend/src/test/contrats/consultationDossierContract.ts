import { describe, expect, it } from "vitest";
import contratBrut from "../../../../docs/contrat-detail-dossier.json?raw";
import type {
  ConsultationDossier,
  DetailDossier,
  ResultatDetail,
  ResultatDocument,
} from "../../shared/dossiers/ConsultationDossier";

type Echange = { cas: string; requete: string; statut: number; corps: unknown };

/** Échanges de docs/contrat-detail-dossier.json, partagé avec le backend (US-11.2). */
export const ECHANGES_DU_DETAIL = (JSON.parse(contratBrut) as { echanges: Echange[] }).echanges;

function detail(cas: string): DetailDossier {
  const trouve = ECHANGES_DU_DETAIL.find((e) => e.cas === cas);
  if (trouve === undefined) throw new Error(`Échange « ${cas} » absent du contrat`);
  return trouve.corps as DetailDossier;
}

/** Dossiers du contrat : 000003 (3 écarts), 000002 (sans écart), 000004 (attente), 000001 (échec). */
export const DETAIL_AVEC_ECARTS = detail("lecture terminée avec écarts");
export const DETAIL_SANS_ECART = detail("lecture terminée sans écart");
export const DETAIL_EN_ATTENTE = detail("en attente de lecture");
export const DETAIL_EN_ECHEC = detail("lecture en échec");
export const DETAILS_DU_CONTRAT = [
  DETAIL_AVEC_ECARTS,
  DETAIL_SANS_ECART,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
];

/**
 * Suite de tests du port, jouée par le faux en mémoire et par l'adaptateur HTTP.
 *
 * @param preparer met le backend (réel ou simulé) dans l'état voulu pour ce numéro.
 */
export function verifierContratConsultationDossier(
  nom: string,
  preparer: (numero: string, resultat: ResultatDetail) => ConsultationDossier,
) {
  describe(`${nom} respecte le contrat de ConsultationDossier`, () => {
    it.each<[string, string, ResultatDetail]>([
      ...DETAILS_DU_CONTRAT.map(
        (dossier) =>
          [`le dossier ${dossier.numero}`, dossier.numero, { issue: "detail", dossier }] as [
            string,
            string,
            ResultatDetail,
          ],
      ),
      ["un dossier inconnu", "OCR-2026-000999", { issue: "inconnu" }],
      ["une panne", "OCR-2026-000003", { issue: "panne" }],
    ])("renvoie %s", async (_cas, numero, attendu) => {
      const consultation = preparer(numero, attendu);

      await expect(consultation.consulter(numero)).resolves.toEqual(attendu);
    });
  });
}

/** Octets d'un PNG minimal (signature), pour les tests du document. */
export const OCTETS_PNG = Uint8Array.of(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a);

/**
 * Suite de tests du document d'un dossier (`GET /api/agent/dossiers/{numero}/document`, US-11.3),
 * jouée par le faux en mémoire et par l'adaptateur HTTP.
 */
export function verifierContratDocumentDuDossier(
  nom: string,
  preparer: (numero: string, resultat: ResultatDocument) => ConsultationDossier,
) {
  const numero = DETAIL_AVEC_ECARTS.numero;

  describe(`${nom} respecte le contrat du document d'un dossier`, () => {
    it("rend le recto déposé, en image", async () => {
      const image = new Blob([OCTETS_PNG], { type: "image/png" });

      const resultat = await preparer(numero, { issue: "document", image }).document(numero);

      if (resultat.issue !== "document") throw new Error(`Issue inattendue : ${resultat.issue}`);
      expect(resultat.image.type).toBe("image/png");
      expect(resultat.image.size).toBe(OCTETS_PNG.length);
    });

    it.each<[string, ResultatDocument]>([
      ["une pièce introuvable", { issue: "introuvable" }],
      ["une panne", { issue: "panne" }],
    ])("signale %s", async (_cas, attendu) => {
      await expect(preparer(numero, attendu).document(numero)).resolves.toEqual(attendu);
    });
  });
}
