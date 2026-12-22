import { describe, expect, it } from "vitest";
import contratBrut from "../../../../docs/contrat-validation-dossier.json?raw";
import type {
  DemandeDeValidation,
  ResultatValidation,
  ValidationDossier,
} from "../../shared/dossiers/ValidationDossier";
import { DETAIL_AVEC_ECARTS, DETAIL_VALIDE } from "./consultationDossierContract";

type Echange = {
  cas: string;
  methode: string;
  requete: string;
  corpsRequete: DemandeDeValidation;
  statut: number;
  corps: unknown;
};

/** Échanges de docs/contrat-validation-dossier.json, partagé avec le backend (#135). */
export const ECHANGES_DE_LA_VALIDATION = (JSON.parse(contratBrut) as { echanges: Echange[] })
  .echanges;

/** Décision du scénario de démo sur 000003 : prénoms saisis, lieu corrigé, numéro lu (#135). */
export const DEMANDE_ECARTS: DemandeDeValidation = {
  champs: [
    { champ: "prenoms", retenue: "SAISIE" },
    { champ: "lieuDeNaissance", retenue: "CORRECTION", correction: "Lyon 3e (69)" },
    { champ: "numeroDocument", retenue: "LECTURE" },
  ],
  controleManuelAtteste: false,
};

/** 000003 une fois validé avec DEMANDE_ECARTS. */
export const DETAIL_ECARTS_VALIDE = { ...DETAIL_VALIDE, numero: DETAIL_AVEC_ECARTS.numero };

/**
 * Suite de tests du port, jouée par le faux en mémoire et par l'adaptateur HTTP.
 *
 * @param preparer met le backend (réel ou simulé) dans l'état voulu pour ce numéro.
 */
export function verifierContratValidationDossier(
  nom: string,
  preparer: (numero: string, resultat: ResultatValidation) => ValidationDossier,
) {
  const numero = DETAIL_AVEC_ECARTS.numero;
  describe(`${nom} respecte le contrat de ValidationDossier`, () => {
    it.each<[string, ResultatValidation]>([
      ["le dossier validé", { issue: "valide", dossier: DETAIL_ECARTS_VALIDE }],
      [
        "les erreurs par champ",
        { issue: "refusee", erreurs: [{ champ: "prenoms", code: "CHOIX_OBLIGATOIRE" }] },
      ],
      ["un dossier déjà validé", { issue: "dejaValide" }],
      ["un dossier non validable", { issue: "nonValidable" }],
      ["un dossier inconnu", { issue: "inconnu" }],
      ["une panne", { issue: "panne" }],
    ])("renvoie %s", async (_cas, attendu) => {
      const validation = preparer(numero, attendu);

      await expect(validation.valider(numero, DEMANDE_ECARTS)).resolves.toEqual(attendu);
    });
  });
}
