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

/**
 * Détail attendu pour un corps du contrat : un dossier non validé peut omettre `valideLe`,
 * `valeurRetenue` et `origine` (contrat d'avant #135), l'adaptateur les rend alors à `null`.
 */
export function detailAttendu(corps: unknown): DetailDossier {
  const dossier = corps as DetailDossier;
  return {
    ...dossier,
    valideLe: dossier.valideLe ?? null,
    champs: dossier.champs.map((ligne) => ({
      ...ligne,
      valeurRetenue: ligne.valeurRetenue ?? null,
      origine: ligne.origine ?? null,
    })),
  };
}

function detail(cas: string): DetailDossier {
  const trouve = ECHANGES_DU_DETAIL.find((e) => e.cas === cas);
  if (trouve === undefined) throw new Error(`Échange « ${cas} » absent du contrat`);
  return detailAttendu(trouve.corps);
}

/** Dossiers du contrat : 000003 (3 écarts), 000002 (sans écart), 000004 (attente), 000001 (échec). */
export const DETAIL_AVEC_ECARTS = detail("lecture terminée avec écarts");
export const DETAIL_SANS_ECART = detail("lecture terminée sans écart");
export const DETAIL_EN_ATTENTE = detail("en attente de lecture");
export const DETAIL_EN_ECHEC = detail("lecture en échec");

/** 000005 : les écarts de 000003, validés (prénoms saisis, lieu corrigé, numéro lu) (#135). */
export const DETAIL_VALIDE: DetailDossier = {
  ...DETAIL_AVEC_ECARTS,
  numero: "OCR-2026-000005",
  statut: "VALIDE",
  valideLe: "2026-12-22T13:05:00Z",
  champs: DETAIL_AVEC_ECARTS.champs.map((ligne) => {
    if (ligne.champ === "lieuDeNaissance")
      return { ...ligne, valeurRetenue: "Lyon 3e (69)", origine: "CORRECTION" };
    if (ligne.champ === "numeroDocument")
      return { ...ligne, valeurRetenue: ligne.valeurLue, origine: "LECTURE" };
    return { ...ligne, valeurRetenue: ligne.valeurSaisie, origine: "SAISIE" };
  }),
};

/** 000006 : validé en contrôle manuel après un échec de lecture, qui garde sa cause (#135). */
export const DETAIL_VALIDE_APRES_ECHEC: DetailDossier = {
  ...DETAIL_EN_ECHEC,
  numero: "OCR-2026-000006",
  statut: "VALIDE",
  valideLe: "2026-12-22T13:06:00Z",
  champs: DETAIL_EN_ECHEC.champs.map((ligne) => ({
    ...ligne,
    valeurRetenue: ligne.valeurSaisie,
    origine: "SAISIE",
  })),
};

export const DETAILS_DU_CONTRAT = [
  DETAIL_AVEC_ECARTS,
  DETAIL_SANS_ECART,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_VALIDE,
  DETAIL_VALIDE_APRES_ECHEC,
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
