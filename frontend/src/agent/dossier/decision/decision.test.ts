import { describe, expect, it } from "vitest";
import type { DetailDossier } from "../../../shared/dossiers/ConsultationDossier";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_SANS_ECART,
  DETAIL_VALIDE,
} from "../../../test/contrats/consultationDossierContract";
import { lireTableCommune } from "../../../test/tableCommune";
import { ECHANGES_DE_LA_VALIDATION } from "../../../test/contrats/validationDossierContract";
import {
  champsADecider,
  decisionInitiale,
  erreursDuBackend,
  messageDeDecision,
  modeDeDecision,
  validerDecision,
  type Decision,
} from "./decision";

const avecChoix = (dossier: DetailDossier, decision: Partial<Decision>): Decision => ({
  ...decisionInitiale(dossier),
  ...decision,
});

describe("Décision de l'agent : champs à trancher (US-12.4)", () => {
  it("propose les seuls écarts d'une lecture comparée, dans l'ordre du formulaire", () => {
    expect(modeDeDecision(DETAIL_AVEC_ECARTS)).toBe("ecarts");
    expect(champsADecider(DETAIL_AVEC_ECARTS)).toEqual([
      "prenoms",
      "lieuDeNaissance",
      "numeroDocument",
    ]);
  });

  it("ne propose aucun groupe quand tout concorde, mais permet de valider", () => {
    expect(modeDeDecision(DETAIL_SANS_ECART)).toBe("ecarts");
    expect(champsADecider(DETAIL_SANS_ECART)).toEqual([]);
    expect(validerDecision(DETAIL_SANS_ECART, decisionInitiale(DETAIL_SANS_ECART))).toEqual({});
  });

  it("propose les 6 champs en contrôle manuel après un échec de lecture", () => {
    expect(modeDeDecision(DETAIL_EN_ECHEC)).toBe("controleManuel");
    expect(champsADecider(DETAIL_EN_ECHEC)).toHaveLength(6);
  });

  it.each([
    ["en attente de lecture", DETAIL_EN_ATTENTE],
    ["déjà validé", DETAIL_VALIDE],
    ["terminé mais pas encore comparé", { ...DETAIL_AVEC_ECARTS, comparee: false }],
  ])("ne propose aucune décision pour un dossier %s", (_cas, dossier) => {
    expect(modeDeDecision(dossier)).toBeUndefined();
    expect(champsADecider(dossier)).toEqual([]);
  });

  it("n'a aucun choix par défaut pour les écarts", () => {
    expect(decisionInitiale(DETAIL_AVEC_ECARTS)).toEqual({
      choix: {},
      corrections: {},
      controleAtteste: false,
    });
  });

  it("préchoisit la saisie de l'usager pour les 6 champs en contrôle manuel, case non cochée", () => {
    const decision = decisionInitiale(DETAIL_EN_ECHEC);

    expect(Object.values(decision.choix)).toEqual(Array(6).fill("SAISIE"));
    expect(decision.controleAtteste).toBe(false);
  });
});

describe("Décision de l'agent : contrôle local (US-12.4)", () => {
  it("exige un choix pour chaque écart", () => {
    const decision = avecChoix(DETAIL_AVEC_ECARTS, { choix: { numeroDocument: "LECTURE" } });

    expect(validerDecision(DETAIL_AVEC_ECARTS, decision)).toEqual({
      prenoms: "CHOIX_OBLIGATOIRE",
      lieuDeNaissance: "CHOIX_OBLIGATOIRE",
    });
  });

  it("refuse de retenir une lecture qui n'a rien lu", () => {
    const decision = avecChoix(DETAIL_AVEC_ECARTS, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "LECTURE", numeroDocument: "SAISIE" },
    });

    expect(validerDecision(DETAIL_AVEC_ECARTS, decision)).toEqual({
      lieuDeNaissance: "LECTURE_INDISPONIBLE",
    });
  });

  it("contrôle une correction avec les règles de la saisie de l'usager", () => {
    const decision = avecChoix(DETAIL_AVEC_ECARTS, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "CORRECTION", numeroDocument: "CORRECTION" },
      corrections: { lieuDeNaissance: "Lyon@", numeroDocument: "AB12" },
    });

    expect(validerDecision(DETAIL_AVEC_ECARTS, decision)).toEqual({
      lieuDeNaissance: "CARACTERES_INTERDITS",
      numeroDocument: "FORMAT_NUMERO_DOCUMENT",
    });
  });

  it("exige une valeur corrigée", () => {
    const decision = avecChoix(DETAIL_AVEC_ECARTS, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "CORRECTION", numeroDocument: "LECTURE" },
    });

    expect(validerDecision(DETAIL_AVEC_ECARTS, decision)).toEqual({
      lieuDeNaissance: "OBLIGATOIRE",
    });
  });

  it("accepte des écarts tranchés, correction « Lyon 3e (69) » comprise", () => {
    const decision = avecChoix(DETAIL_AVEC_ECARTS, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "CORRECTION", numeroDocument: "LECTURE" },
      corrections: { lieuDeNaissance: "Lyon 3e (69)" },
    });

    expect(validerDecision(DETAIL_AVEC_ECARTS, decision)).toEqual({});
  });

  it("évalue les règles de date à la date de dépôt (E1)", () => {
    // Déposé le 18/12/2026 : une carte expirée le 17/12/2026 l'était déjà au dépôt.
    const decision = avecChoix(DETAIL_EN_ECHEC, {
      choix: { ...decisionInitiale(DETAIL_EN_ECHEC).choix, dateExpiration: "CORRECTION" },
      corrections: { dateExpiration: { jour: "17", mois: "12", annee: "2026" } },
      controleAtteste: true,
    });

    expect(validerDecision(DETAIL_EN_ECHEC, decision)).toEqual({
      dateExpiration: "DOCUMENT_EXPIRE",
    });
  });

  it("compare une expiration corrigée à la naissance retenue (E2)", () => {
    const decision = avecChoix(DETAIL_EN_ECHEC, {
      choix: {
        ...decisionInitiale(DETAIL_EN_ECHEC).choix,
        dateDeNaissance: "CORRECTION",
        dateExpiration: "CORRECTION",
      },
      corrections: {
        dateDeNaissance: { jour: "1", mois: "1", annee: "2027" },
        dateExpiration: { jour: "1", mois: "1", annee: "2027" },
      },
      controleAtteste: true,
    });

    expect(validerDecision(DETAIL_EN_ECHEC, decision)).toEqual({
      dateDeNaissance: "DATE_NAISSANCE_FUTURE",
      dateExpiration: "EXPIRATION_AVANT_NAISSANCE",
    });
  });

  it("revalide toute l'identité retenue : une naissance corrigée rend l'expiration conforme fautive (E2)", () => {
    const decision = avecChoix(DETAIL_EN_ECHEC, {
      choix: { ...decisionInitiale(DETAIL_EN_ECHEC).choix, dateDeNaissance: "CORRECTION" },
      corrections: { dateDeNaissance: { jour: "1", mois: "1", annee: "2035" } },
      controleAtteste: true,
    });
    const ecarts = avecChoix(DETAIL_AVEC_ECARTS, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "SAISIE", numeroDocument: "SAISIE" },
    });
    const naissanceCorrigee = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "dateDeNaissance" ? { ...l, valeurSaisie: "01/01/2035" } : l,
      ),
    };

    expect(validerDecision(DETAIL_EN_ECHEC, decision)).toEqual({
      dateDeNaissance: "DATE_NAISSANCE_FUTURE",
      dateExpiration: "EXPIRATION_AVANT_NAISSANCE",
    });
    // Un champ conforme, donc sans groupe, reçoit aussi son erreur.
    expect(validerDecision(naissanceCorrigee, ecarts)).toEqual({
      dateDeNaissance: "DATE_NAISSANCE_FUTURE",
      dateExpiration: "EXPIRATION_AVANT_NAISSANCE",
    });
  });

  it("contrôle une lecture retenue avec les règles de la saisie", () => {
    const dossier = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "numeroDocument" ? { ...l, valeurLue: "AB12CD8" } : l,
      ),
    };
    const decision = avecChoix(dossier, {
      choix: { prenoms: "SAISIE", lieuDeNaissance: "SAISIE", numeroDocument: "LECTURE" },
    });

    expect(validerDecision(dossier, decision)).toEqual({
      numeroDocument: "FORMAT_NUMERO_DOCUMENT",
    });
  });

  it("revalide une saisie conforme à la date de dépôt", () => {
    const dossier = { ...DETAIL_SANS_ECART, deposeLe: "2034-01-02" };

    expect(validerDecision(dossier, decisionInitiale(dossier))).toEqual({
      dateExpiration: "DOCUMENT_EXPIRE",
    });
  });

  it("exige la case de contrôle manuel après un échec de lecture", () => {
    expect(validerDecision(DETAIL_EN_ECHEC, decisionInitiale(DETAIL_EN_ECHEC))).toEqual({
      controleManuelAtteste: "CONTROLE_MANUEL_OBLIGATOIRE",
    });
    expect(
      validerDecision(
        DETAIL_EN_ECHEC,
        avecChoix(DETAIL_EN_ECHEC, {
          choix: decisionInitiale(DETAIL_EN_ECHEC).choix,
          controleAtteste: true,
        }),
      ),
    ).toEqual({});
  });
});

describe("Décision de l'agent : messages (US-12.4)", () => {
  it.each([
    ["prenoms", "CHOIX_OBLIGATOIRE", "Choisissez la valeur à retenir pour « Prénoms »"],
    ["lieuDeNaissance", "OBLIGATOIRE", "Saisissez le lieu de naissance"],
    ["prenoms", "OBLIGATOIRE", "Saisissez les prénoms"],
    [
      "lieuDeNaissance",
      "LECTURE_INDISPONIBLE",
      "Rien n'a été lu sur la carte pour « Lieu de naissance » : choisissez une autre valeur",
    ],
    [
      "controleManuelAtteste",
      "CONTROLE_MANUEL_OBLIGATOIRE",
      "Cochez la case pour confirmer que vous avez contrôlé ces informations sur le document déposé",
    ],
    [
      "dateExpiration",
      "DOCUMENT_EXPIRE",
      "La carte était expirée au dépôt : la date d'expiration doit être celle du dépôt ou plus tard",
    ],
  ] as const)("%s / %s → « %s »", (champ, code, message) => {
    expect(messageDeDecision(champ, code)).toBe(message);
  });

  it("reprend tel quel le message de la saisie de l'usager pour les autres règles", () => {
    expect(messageDeDecision("lieuDeNaissance", "CARACTERES_INTERDITS")).toBe(
      "Le lieu ne peut contenir que des lettres de l'alphabet latin, chiffres, espaces, traits d'union, apostrophes et parenthèses",
    );
  });
});

/**
 * Table unique des règles (docs/regles-saisie-identite.csv) : une correction est contrôlée comme
 * la saisie de l'usager. Le dossier en échec est déposé le 18/12/2026, date de la table.
 */
describe("Contrat front / back : corrections et table unique des règles (US-12.4)", () => {
  const champs = new Set<string>(champsADecider(DETAIL_EN_ECHEC));
  const lignes = lireTableCommune().filter((ligne) => champs.has(ligne.champ));
  const enDate = (entree: string) => {
    const [jour = "", mois = "", annee = ""] = entree.split("/");
    return { jour, mois, annee };
  };

  it("couvre les champs comparés de la table", () => {
    expect(lignes.length).toBeGreaterThan(100);
  });

  it.each(lignes.map((l) => [l.champ, l.entree, l.code ?? "valide", l.dateDeNaissance] as const))(
    "%s corrigé en « %s » → %s",
    (champ, entree, code, naissance) => {
      const date = champ === "dateDeNaissance" || champ === "dateExpiration";
      const choix = { ...decisionInitiale(DETAIL_EN_ECHEC).choix, [champ]: "CORRECTION" as const };
      const corrections: Decision["corrections"] = { [champ]: date ? enDate(entree) : entree };
      if (naissance !== undefined) {
        choix.dateDeNaissance = "CORRECTION";
        corrections.dateDeNaissance = enDate(naissance);
      }
      const decision = { choix, corrections, controleAtteste: true };

      const erreurs: Record<string, string> = validerDecision(DETAIL_EN_ECHEC, decision);

      expect(erreurs[champ] ?? "valide").toBe(code);
    },
  );
});

describe("Décision de l'agent : erreurs 400 du backend (#135)", () => {
  const refus = ECHANGES_DE_LA_VALIDATION.filter(
    (e) => e.statut === 400 && Array.isArray((e.corps as { erreurs?: unknown }).erreurs),
  );

  it.each(
    refus.map((e) => [e.cas, e.corps as { erreurs: { champ: string; code: string }[] }] as const),
  )("sait afficher chaque erreur de l'échange « %s » du contrat", (_cas, { erreurs }) => {
    const traduites = erreursDuBackend(erreurs);

    expect(traduites).toBeDefined();
    for (const [cible, code] of Object.entries(traduites ?? {})) {
      expect(messageDeDecision(cible as never, code)).not.toBe("");
    }
  });

  it("traduit CHOIX_INATTENDU (#144) : seule la saisie d'un champ conforme peut être retenue", () => {
    const traduites = erreursDuBackend([{ champ: "nomDeNaissance", code: "CHOIX_INATTENDU" }]);

    expect(traduites).toEqual({ nomDeNaissance: "CHOIX_INATTENDU" });
    expect(messageDeDecision("nomDeNaissance", "CHOIX_INATTENDU")).toBe(
      "« Nom de naissance » est conforme à la carte : retenez la saisie de l'usager",
    );
  });

  it.each([
    ["un champ inconnu", [{ champ: "nomDUsage", code: "OBLIGATOIRE" }]],
    ["un code inconnu", [{ champ: "prenoms", code: "AUTRE" }]],
    ["un code inattendu sur la case", [{ champ: "controleManuelAtteste", code: "OBLIGATOIRE" }]],
  ])("refuse %s : l'agent ne saurait pas quoi corriger", (_cas, erreurs) => {
    expect(erreursDuBackend(erreurs)).toBeUndefined();
  });
});
