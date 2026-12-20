import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { ConsultationDossiersEnMemoire } from "../../shared/adapters/memoire/ConsultationDossiersEnMemoire";
import type { ResumeDossier } from "../../shared/dossiers/ConsultationDossiers";
import { DOSSIERS_DU_CONTRAT } from "../../test/contrats/consultationDossiersContract";
import { renderRoute } from "../../test/renderRoute";

const avec = (dossiers: readonly ResumeDossier[]) =>
  new ConsultationDossiersEnMemoire({ issue: "liste", dossiers });

const resume = (surcharge: Partial<ResumeDossier>): ResumeDossier => ({
  numero: "OCR-2026-000010",
  deposeLe: "2026-12-20",
  statut: "SOUMIS",
  champsEnErreur: null,
  causeEchec: null,
  ...surcharge,
});

async function tableauAffiche() {
  return screen.findByRole("table", {
    name: "Dossiers déposés, du plus récent au plus ancien",
  });
}

/** Lignes du corps du tableau (sans la ligne d'en-têtes). */
function lignes(tableau: HTMLElement) {
  return within(tableau).getAllByRole("row").slice(1);
}

function ligneDu(tableau: HTMLElement, numero: string) {
  const ligne = lignes(tableau).find((l) => within(l).queryByRole("rowheader", { name: numero }));
  if (ligne === undefined) throw new Error(`Ligne ${numero} absente`);
  return ligne;
}

describe("Liste des dossiers de l'agent (US-10.3)", () => {
  it("affiche les 4 dossiers du plus récent au plus ancien, avec leur compte", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const tableau = await tableauAffiche();

    expect(screen.getByText("4 dossiers")).toHaveAttribute("role", "status");
    expect(lignes(tableau).map((l) => within(l).getByRole("rowheader").textContent)).toEqual([
      "OCR-2026-000004",
      "OCR-2026-000003",
      "OCR-2026-000002",
      "OCR-2026-000001",
    ]);
  });

  it("présente les colonnes Numéro, Déposé le, Statut et Champs en erreur", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const tableau = await tableauAffiche();

    expect(
      within(tableau)
        .getAllByRole("columnheader")
        .map((entete) => entete.textContent),
    ).toEqual(["Numéro", "Déposé le", "Statut", "Champs en erreur"]);
    for (const entete of within(tableau).getAllByRole("columnheader")) {
      expect(entete).toHaveAttribute("scope", "col");
    }
    expect(within(tableau).getAllByRole("rowheader")[0]).toHaveAttribute("scope", "row");
  });

  it("affiche « Lecture terminée » et « 3 sur 6 » pour le dossier 000003", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000003");

    const cellules = within(ligne).getAllByRole("cell");
    expect(cellules.map((c) => c.textContent)).toEqual([
      "19/12/2026",
      "Lecture terminée",
      "3 sur 6",
    ]);
  });

  it("affiche « Lecture en échec » et sa cause pour le dossier 000001, non comparé", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000001");

    const [depot, statut, champs] = within(ligne).getAllByRole("cell");
    expect(depot).toHaveTextContent("18/12/2026");
    expect(within(statut ?? ligne).getByText("Lecture en échec")).toBeInTheDocument();
    expect(within(statut ?? ligne).getByText("Cause : document non reconnu")).toBeInTheDocument();
    expect(champs).toHaveTextContent("non comparé");
  });

  it("restitue « – » par « pas encore comparé » pour un dossier en attente", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000004");

    const [, statut, champs] = within(ligne).getAllByRole("cell");
    expect(statut).toHaveTextContent("En attente de lecture");
    expect(within(champs ?? ligne).getByText("–")).toHaveAttribute("aria-hidden", "true");
    expect(champs).toHaveTextContent("pas encore comparé");
  });

  it("affiche « 0 sur 6 » sans marque d'erreur quand tous les champs concordent", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000002");

    const champs = within(ligne).getAllByRole("cell")[2];
    expect(champs).toHaveTextContent(/^0 sur 6$/);
    expect(champs?.querySelector("[class*='fr-icon-']")).toBeNull();
  });

  it("marque les champs en erreur d'une icône en plus de la couleur", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000003");

    const icone = within(ligne).getAllByRole("cell")[2]?.querySelector("[class*='fr-icon-']");
    expect(icone).toHaveAttribute("aria-hidden", "true");
  });

  it.each<[ResumeDossier["statut"], string]>([
    ["SOUMIS", "En attente de lecture"],
    ["OCR_EN_COURS", "Lecture en cours"],
    ["OCR_TERMINE", "Lecture terminée"],
    ["OCR_ECHEC", "Lecture en échec"],
  ])("libelle le statut %s « %s »", async (statut, libelle) => {
    renderRoute("/agent", { consultation: avec([resume({ statut })]) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000010");

    expect(within(ligne).getAllByRole("cell")[1]).toHaveTextContent(libelle);
  });

  it.each<[NonNullable<ResumeDossier["causeEchec"]>, string]>([
    ["DOCUMENT_NON_RECONNU", "Cause : document non reconnu"],
    ["FOURNISSEUR_INDISPONIBLE", "Cause : service de lecture indisponible"],
    ["DELAI_DEPASSE", "Cause : délai de lecture dépassé"],
    ["PIECE_INTROUVABLE", "Cause : pièce introuvable"],
  ])("explique la cause d'échec %s par « %s »", async (causeEchec, texte) => {
    renderRoute("/agent", {
      consultation: avec([resume({ statut: "OCR_ECHEC", causeEchec })]),
    });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000010");

    expect(within(ligne).getByText(texte)).toBeInTheDocument();
  });

  it("dit « pas encore comparé » pour une lecture terminée sans comparaison", async () => {
    renderRoute("/agent", { consultation: avec([resume({ statut: "OCR_TERMINE" })]) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000010");

    expect(within(ligne).getAllByRole("cell")[2]).toHaveTextContent("pas encore comparé");
  });

  it("accorde le compte au singulier : « 1 dossier »", async () => {
    renderRoute("/agent", { consultation: avec([resume({})]) });

    await tableauAffiche();

    expect(screen.getByText("1 dossier")).toHaveAttribute("role", "status");
  });

  it("annonce « Aucun dossier pour le moment », sans tableau, quand la liste est vide", async () => {
    renderRoute("/agent", { consultation: avec([]) });

    expect(await screen.findByText("Aucun dossier pour le moment")).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
  });

  it("annonce une panne par une alerte et un titre d'onglet « Erreur : »", async () => {
    renderRoute("/agent", { consultation: new ConsultationDossiersEnMemoire({ issue: "panne" }) });

    const alerte = await screen.findByRole("alert");

    expect(
      within(alerte).getByRole("heading", {
        name: "La liste des dossiers n'a pas pu être chargée",
      }),
    ).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    await waitFor(() =>
      expect(document.title).toBe(
        "Erreur : Dossiers à vérifier – Espace agent - OcérisationNative",
      ),
    );
  });

  it("recharge la liste avec « Réessayer » après une panne", async () => {
    const user = userEvent.setup();
    const consultation = new ConsultationDossiersEnMemoire({ issue: "panne" });
    renderRoute("/agent", { consultation });
    const alerte = await screen.findByRole("alert");

    consultation.repondre({ issue: "liste", dossiers: DOSSIERS_DU_CONTRAT });
    await user.click(within(alerte).getByRole("button", { name: "Réessayer" }));

    expect(await tableauAffiche()).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    await waitFor(() =>
      expect(document.title).toBe("Dossiers à vérifier – Espace agent - OcérisationNative"),
    );
  });

  it("montre le nouveau statut d'un dossier après « Actualiser la liste »", async () => {
    const user = userEvent.setup();
    const consultation = avec([resume({ statut: "OCR_EN_COURS" })]);
    renderRoute("/agent", { consultation });
    await tableauAffiche();

    consultation.repondre({
      issue: "liste",
      dossiers: [resume({ statut: "OCR_TERMINE", champsEnErreur: 1 })],
    });
    await user.click(screen.getByRole("button", { name: "Actualiser la liste" }));

    await waitFor(() =>
      expect(
        within(ligneDu(screen.getByRole("table"), "OCR-2026-000010")).getAllByRole("cell")[1],
      ).toHaveTextContent("Lecture terminée"),
    );
    expect(consultation.consultations).toBe(2);
  });

  it("propose « Actualiser la liste » aussi quand la liste est vide", async () => {
    renderRoute("/agent", { consultation: avec([]) });

    await screen.findByText("Aucun dossier pour le moment");

    expect(screen.getByRole("button", { name: "Actualiser la liste" })).toBeInTheDocument();
  });

  it("ne consulte la liste qu'une fois, sans rafraîchissement automatique", async () => {
    const consultation = avec(DOSSIERS_DU_CONTRAT);
    renderRoute("/agent", { consultation });

    await tableauAffiche();

    expect(consultation.consultations).toBe(1);
  });

  it("lie chaque numéro à la page du dossier", async () => {
    renderRoute("/agent", { consultation: avec(DOSSIERS_DU_CONTRAT) });

    const ligne = ligneDu(await tableauAffiche(), "OCR-2026-000003");

    expect(within(ligne).getByRole("link", { name: "OCR-2026-000003" })).toHaveAttribute(
      "href",
      "/agent/dossiers/OCR-2026-000003",
    );
  });

  it.each<[string, () => ConsultationDossiersEnMemoire]>([
    ["le tableau", () => avec(DOSSIERS_DU_CONTRAT)],
    ["la liste vide", () => avec([])],
    ["la panne", () => new ConsultationDossiersEnMemoire({ issue: "panne" })],
  ])("ne présente aucune violation d'accessibilité avec %s", async (_cas, consultation) => {
    const { container } = renderRoute("/agent", { consultation: consultation() });
    await screen.findByRole("button", { name: /Actualiser la liste|Réessayer/ });

    expect(await axe(container)).toHaveNoViolations();
  });
});
