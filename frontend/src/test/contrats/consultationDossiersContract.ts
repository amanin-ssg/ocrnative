import { describe, expect, it } from "vitest";
import contratBrut from "../../../../docs/contrat-liste-dossiers.json?raw";
import type {
  ConsultationDossiers,
  ResultatConsultation,
  ResumeDossier,
} from "../../shared/dossiers/ConsultationDossiers";

type Echange = { cas: string; requete: string; statut: number; corps: unknown };

/** Échanges de docs/contrat-liste-dossiers.json, partagé avec le backend (US-10.2). */
export const ECHANGES_DU_CONTRAT = (JSON.parse(contratBrut) as { echanges: Echange[] }).echanges;

function echange(cas: string): Echange {
  const trouve = ECHANGES_DU_CONTRAT.find((e) => e.cas === cas);
  if (trouve === undefined) throw new Error(`Échange « ${cas} » absent du contrat`);
  return trouve;
}

/** Les 4 dossiers de US-10.1, du plus récent au plus ancien, tels que les renvoie l'API. */
export const DOSSIERS_DU_CONTRAT = echange("liste complète").corps as ResumeDossier[];

/**
 * Suite de tests du port, jouée par le faux en mémoire et par l'adaptateur HTTP : ils doivent
 * se comporter de la même façon.
 *
 * @param preparer met le backend (réel ou simulé) dans l'état voulu et renvoie le port.
 */
export function verifierContratConsultationDossiers(
  nom: string,
  preparer: (resultat: ResultatConsultation) => ConsultationDossiers,
) {
  describe(`${nom} respecte le contrat de ConsultationDossiers`, () => {
    it.each<[string, ResultatConsultation]>([
      ["la liste des dossiers", { issue: "liste", dossiers: DOSSIERS_DU_CONTRAT }],
      ["une liste vide", { issue: "liste", dossiers: [] }],
      ["une panne", { issue: "panne" }],
    ])("renvoie %s", async (_cas, attendu) => {
      const consultation = preparer(attendu);

      await expect(consultation.lister()).resolves.toEqual(attendu);
    });
  });
}
