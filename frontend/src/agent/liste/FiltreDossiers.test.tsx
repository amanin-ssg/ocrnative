import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { ConsultationDossiersEnMemoire } from "../../shared/adapters/memoire/ConsultationDossiersEnMemoire";
import type { ResumeDossier } from "../../shared/dossiers/ConsultationDossiers";
import {
  DOSSIERS_DU_CONTRAT,
  COMPTE_DU_CONTRAT,
} from "../../test/contrats/consultationDossiersContract";
import { renderRoute } from "../../test/renderRoute";

const consultationDuContrat = () =>
  new ConsultationDossiersEnMemoire({ issue: "liste", dossiers: DOSSIERS_DU_CONTRAT });

const listeStatut = () => screen.findByRole("combobox", { name: "Statut" });

function numerosAffiches() {
  return within(screen.getByRole("table"))
    .getAllByRole("rowheader")
    .map((entete) => entete.textContent);
}

describe("Filtre de la liste par statut (US-10.4)", () => {
  it("propose « Tous les statuts » puis les cinq statuts, sans filtre par défaut", async () => {
    renderRoute("/agent", { consultation: consultationDuContrat() });

    const liste = await listeStatut();

    expect(
      within(liste)
        .getAllByRole("option")
        .map((o) => o.textContent),
    ).toEqual([
      "Tous les statuts",
      "En attente de lecture",
      "Lecture en cours",
      "Lecture terminée",
      "Lecture en échec",
      "Validé",
    ]);
    expect(liste).toHaveDisplayValue("Tous les statuts");
    expect(screen.getByRole("search", { name: "Filtrer les dossiers" })).toBeInTheDocument();
  });

  it("filtre les échecs avec « Filtrer » : URL, appel filtré, compte et légende", async () => {
    const user = userEvent.setup();
    const consultation = consultationDuContrat();
    const { router } = renderRoute("/agent", { consultation });

    await user.selectOptions(await listeStatut(), "Lecture en échec");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));

    expect(await screen.findByText("1 dossier « Lecture en échec »")).toHaveAttribute(
      "role",
      "status",
    );
    expect(router.state.location.pathname).toBe("/agent");
    expect(router.state.location.search).toBe("?statut=OCR_ECHEC");
    expect(consultation.demandes.at(-1)).toBe("OCR_ECHEC");
    expect(
      screen.getByRole("table", {
        name: "Dossiers « Lecture en échec », du plus récent au plus ancien",
      }),
    ).toBeInTheDocument();
    expect(numerosAffiches()).toEqual(["OCR-2026-000001"]);
  });

  it("filtre les dossiers validés : badge « Validé », écarts d'origine conservés (#137)", async () => {
    const user = userEvent.setup();
    const valide: ResumeDossier = {
      numero: "OCR-2026-000005",
      deposeLe: "2026-12-19",
      statut: "VALIDE",
      champsEnErreur: 3,
      causeEchec: null,
    };
    const consultation = new ConsultationDossiersEnMemoire({
      issue: "liste",
      dossiers: [valide, ...DOSSIERS_DU_CONTRAT.filter((d) => d.statut !== "VALIDE")],
    });
    renderRoute("/agent", { consultation });

    await user.selectOptions(await listeStatut(), "Validé");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));

    expect(await screen.findByText("1 dossier « Validé »")).toBeInTheDocument();
    expect(numerosAffiches()).toEqual(["OCR-2026-000005"]);
    const ligne = screen.getByRole("rowheader", { name: "OCR-2026-000005" }).closest("tr");
    if (ligne === null) throw new Error("Ligne absente");
    expect(within(ligne).getByText("Validé")).toHaveClass("fr-badge");
    expect(ligne).toHaveTextContent("3 sur 6");
  });

  it("garde le focus sur « Filtrer » pendant et après le chargement de la liste filtrée", async () => {
    const user = userEvent.setup();
    renderRoute("/agent", { consultation: consultationDuContrat() });

    await user.selectOptions(await listeStatut(), "Lecture en échec");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));

    expect(screen.getByRole("button", { name: "Filtrer" })).toHaveFocus();
    await screen.findByText("1 dossier « Lecture en échec »");
    expect(screen.getByRole("button", { name: "Filtrer" })).toHaveFocus();
  });

  it("garde le filtre affiché quand la liste filtrée est en panne", async () => {
    renderRoute("/agent?statut=OCR_ECHEC", {
      consultation: new ConsultationDossiersEnMemoire({ issue: "panne" }),
    });

    await screen.findByRole("alert");

    expect(await listeStatut()).toHaveDisplayValue("Lecture en échec");
  });

  it("ne filtre pas au simple choix dans la liste (pas de changement de contexte)", async () => {
    const user = userEvent.setup();
    const consultation = consultationDuContrat();
    const { router } = renderRoute("/agent", { consultation });

    await user.selectOptions(await listeStatut(), "Lecture en échec");

    expect(router.state.location.search).toBe("");
    expect(consultation.demandes).toEqual([undefined]);
  });

  it("applique le filtre d'un lien direct et le reflète dans la liste déroulante", async () => {
    const consultation = consultationDuContrat();
    renderRoute("/agent?statut=OCR_TERMINE", { consultation });

    expect(await screen.findByText("2 dossiers « Lecture terminée »")).toBeInTheDocument();
    expect(await listeStatut()).toHaveDisplayValue("Lecture terminée");
    expect(numerosAffiches()).toEqual(["OCR-2026-000003", "OCR-2026-000002"]);
    expect(consultation.demandes).toEqual(["OCR_TERMINE"]);
  });

  it("annonce un filtre sans résultat et propose d'afficher tous les dossiers", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent?statut=OCR_EN_COURS", {
      consultation: consultationDuContrat(),
    });

    expect(await screen.findByText("Aucun dossier « Lecture en cours »")).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();

    await user.click(screen.getByRole("link", { name: "Afficher tous les dossiers" }));

    expect(await screen.findByText(COMPTE_DU_CONTRAT)).toBeInTheDocument();
    expect(router.state.location.search).toBe("");
    expect(await listeStatut()).toHaveDisplayValue("Tous les statuts");
  });

  it("propose aussi « Afficher tous les dossiers » sous une liste filtrée", async () => {
    renderRoute("/agent?statut=OCR_ECHEC", { consultation: consultationDuContrat() });

    await screen.findByText("1 dossier « Lecture en échec »");

    expect(screen.getByRole("link", { name: "Afficher tous les dossiers" })).toHaveAttribute(
      "href",
      "/agent",
    );
  });

  it("revient à tous les dossiers avec « Tous les statuts » puis « Filtrer »", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent?statut=OCR_ECHEC", {
      consultation: consultationDuContrat(),
    });
    await screen.findByText("1 dossier « Lecture en échec »");

    await user.selectOptions(await listeStatut(), "Tous les statuts");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));

    expect(await screen.findByText(COMPTE_DU_CONTRAT)).toBeInTheDocument();
    expect(router.state.location.search).toBe("");
    expect(screen.queryByRole("link", { name: "Afficher tous les dossiers" })).toBeNull();
  });

  it("suit le retour arrière du navigateur : liste et filtre de l'adresse précédente", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent", { consultation: consultationDuContrat() });
    await user.selectOptions(await listeStatut(), "Lecture en échec");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));
    await screen.findByText("1 dossier « Lecture en échec »");

    await router.navigate(-1);

    expect(await screen.findByText(COMPTE_DU_CONTRAT)).toBeInTheDocument();
    await waitFor(async () => {
      expect(await listeStatut()).toHaveDisplayValue("Tous les statuts");
    });
  });

  it("traite une valeur d'URL inconnue comme « Tous les statuts », sans appel filtré", async () => {
    const consultation = consultationDuContrat();
    renderRoute("/agent?statut=xyz", { consultation });

    expect(await screen.findByText(COMPTE_DU_CONTRAT)).toBeInTheDocument();
    expect(await listeStatut()).toHaveDisplayValue("Tous les statuts");
    expect(consultation.demandes).toEqual([undefined]);
  });

  it("actualise la liste en gardant le filtre", async () => {
    const user = userEvent.setup();
    const consultation = consultationDuContrat();
    renderRoute("/agent?statut=OCR_ECHEC", { consultation });
    await screen.findByText("1 dossier « Lecture en échec »");

    await user.click(screen.getByRole("button", { name: "Actualiser la liste" }));

    await waitFor(() => expect(consultation.demandes).toEqual(["OCR_ECHEC", "OCR_ECHEC"]));
  });

  it("ne présente aucune violation d'accessibilité, filtre actif ou sans résultat", async () => {
    const { container } = renderRoute("/agent?statut=OCR_EN_COURS", {
      consultation: consultationDuContrat(),
    });
    await screen.findByText("Aucun dossier « Lecture en cours »");

    expect(await axe(container)).toHaveNoViolations();
  });
});
