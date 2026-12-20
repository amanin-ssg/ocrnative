import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { renderRoute } from "../test/renderRoute";

describe("Espace agent (US-3.2)", () => {
  it("affiche le titre « Dossiers à vérifier » sur /agent", async () => {
    renderRoute("/agent");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" }),
    ).toBeInTheDocument();
  });

  it("indique « Dossiers à vérifier – Espace agent » dans le titre de l'onglet", async () => {
    renderRoute("/agent");

    await waitFor(() =>
      expect(document.title).toBe("Dossiers à vérifier – Espace agent - OcérisationNative"),
    );
  });

  it("mène de /usager à /agent par le lien « Espace agent » de l'en-tête", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/usager");
    await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });

    const navigation = within(screen.getByRole("banner")).getByRole("navigation", {
      name: "Menu principal",
    });
    await user.click(within(navigation).getByRole("link", { name: "Espace agent" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/agent");
  });

  it("signale l'espace courant dans la navigation de l'en-tête", async () => {
    renderRoute("/agent");
    await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" });

    const navigation = within(screen.getByRole("banner")).getByRole("navigation", {
      name: "Menu principal",
    });
    expect(within(navigation).getByRole("link", { name: "Espace agent" })).toHaveAttribute(
      "aria-current",
      "page",
    );
    expect(within(navigation).getByRole("link", { name: "Espace usager" })).not.toHaveAttribute(
      "aria-current",
    );
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = renderRoute("/agent");
    await screen.findByRole("heading", { level: 1, name: "Dossiers à vérifier" });

    expect(await axe(container)).toHaveNoViolations();
  });
});
