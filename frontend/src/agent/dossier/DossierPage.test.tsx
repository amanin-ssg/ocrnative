import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { ConsultationDossiersEnMemoire } from "../../shared/adapters/memoire/ConsultationDossiersEnMemoire";
import {
  DOSSIERS_DU_CONTRAT,
  COMPTE_DU_CONTRAT,
} from "../../test/contrats/consultationDossiersContract";
import { renderRoute } from "../../test/renderRoute";

const consultationDuContrat = () =>
  new ConsultationDossiersEnMemoire({ issue: "liste", dossiers: DOSSIERS_DU_CONTRAT });

const titreDuDossier = (numero: string) =>
  screen.findByRole("heading", { level: 1, name: `Dossier ${numero}` });

describe("Navigation de la liste vers un dossier (US-10.5)", () => {
  it("ouvre le dossier depuis la liste filtrée, titre focalisé, puis revient à la liste filtrée", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent?statut=OCR_ECHEC", {
      consultation: consultationDuContrat(),
    });
    await screen.findByText("1 dossier « Lecture en échec »");

    await user.click(screen.getByRole("link", { name: "OCR-2026-000001" }));

    const titre = await titreDuDossier("OCR-2026-000001");
    expect(router.state.location.pathname).toBe("/agent/dossiers/OCR-2026-000001");
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });

    await user.click(screen.getByRole("link", { name: "Retour à la liste des dossiers" }));

    expect(await screen.findByText("1 dossier « Lecture en échec »")).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/agent");
    expect(router.state.location.search).toBe("?statut=OCR_ECHEC");
    expect(screen.getByRole("combobox", { name: "Statut" })).toHaveDisplayValue("Lecture en échec");
  });

  it("annonce le retour à la liste : le titre « Dossiers à vérifier » prend le focus (#113)", async () => {
    const user = userEvent.setup();
    renderRoute("/agent?statut=OCR_ECHEC", { consultation: consultationDuContrat() });
    await screen.findByText("1 dossier « Lecture en échec »");
    await user.click(screen.getByRole("link", { name: "OCR-2026-000001" }));
    await titreDuDossier("OCR-2026-000001");

    await user.click(screen.getByRole("link", { name: "Retour à la liste des dossiers" }));

    const titre = await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" });
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
    expect(titre).toHaveAttribute("tabindex", "-1");
    expect(screen.getByRole("combobox", { name: "Statut" })).toHaveDisplayValue("Lecture en échec");
  });

  it("annonce aussi le retour arrière du navigateur (#113)", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent", { consultation: consultationDuContrat() });
    await screen.findByText(COMPTE_DU_CONTRAT);
    await user.click(screen.getByRole("link", { name: "OCR-2026-000003" }));
    await titreDuDossier("OCR-2026-000003");

    await router.navigate(-1);

    const titre = await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" });
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
  });

  it("laisse le focus sur « Filtrer » quand le filtre change, sans quitter la liste", async () => {
    const user = userEvent.setup();
    renderRoute("/agent", { consultation: consultationDuContrat() });
    await screen.findByText(COMPTE_DU_CONTRAT);

    await user.selectOptions(screen.getByRole("combobox", { name: "Statut" }), "Lecture en échec");
    await user.click(screen.getByRole("button", { name: "Filtrer" }));

    await screen.findByText("1 dossier « Lecture en échec »");
    expect(screen.getByRole("button", { name: "Filtrer" })).toHaveFocus();
  });

  it("recharge la liste au retour du dossier, pour montrer les statuts à jour", async () => {
    const user = userEvent.setup();
    const consultation = consultationDuContrat();
    renderRoute("/agent", { consultation });
    await screen.findByText(COMPTE_DU_CONTRAT);
    await user.click(screen.getByRole("link", { name: "OCR-2026-000004" }));
    await titreDuDossier("OCR-2026-000004");

    await user.click(screen.getByRole("link", { name: "Retour à la liste des dossiers" }));

    await screen.findByText(COMPTE_DU_CONTRAT);
    await waitFor(() => expect(consultation.consultations).toBe(2));
  });

  it("revient à toute la liste depuis un lien direct vers le dossier", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/agent/dossiers/OCR-2026-000003", {
      consultation: consultationDuContrat(),
    });
    await titreDuDossier("OCR-2026-000003");

    await user.click(screen.getByRole("link", { name: "Retour à la liste des dossiers" }));

    expect(await screen.findByText(COMPTE_DU_CONTRAT)).toBeInTheDocument();
    expect(router.state.location.search).toBe("");
  });

  it("nomme l'onglet d'après le dossier et réserve la place du détail (#11)", async () => {
    const consultation = consultationDuContrat();
    renderRoute("/agent/dossiers/OCR-2026-000003", { consultation });
    await titreDuDossier("OCR-2026-000003");

    await waitFor(() =>
      expect(document.title).toBe("Dossier OCR-2026-000003 – Espace agent - OcérisationNative"),
    );
    expect(consultation.consultations).toBe(0);
  });

  it("garde l'espace agent courant dans la navigation de l'en-tête", async () => {
    renderRoute("/agent/dossiers/OCR-2026-000003");
    await titreDuDossier("OCR-2026-000003");

    const navigation = within(screen.getByRole("banner")).getByRole("navigation", {
      name: "Menu principal",
    });
    expect(within(navigation).getByRole("link", { name: "Espace agent" })).toHaveAttribute(
      "aria-current",
      "page",
    );
  });

  it.each(["OCR-2026-1", "ocr-2026-000001", "OCR-2026-000001x", "inconnu"])(
    "affiche « Page non trouvée » pour un numéro mal formé (%s)",
    async (numero) => {
      renderRoute(`/agent/dossiers/${numero}`);

      expect(
        await screen.findByRole("heading", { level: 1, name: "Page non trouvée" }),
      ).toBeInTheDocument();
    },
  );

  it("affiche « Page non trouvée » pour une autre adresse de l'espace agent", async () => {
    renderRoute("/agent/inconnue");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Page non trouvée" }),
    ).toBeInTheDocument();
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = renderRoute("/agent/dossiers/OCR-2026-000003");
    await titreDuDossier("OCR-2026-000003");

    expect(await axe(container)).toHaveNoViolations();
  });
});
