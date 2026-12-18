import { screen, waitFor } from "@testing-library/react";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { renderRoute } from "../test/renderRoute";

describe("Espace usager (US-3.1)", () => {
  it("redirige la racine vers /usager", async () => {
    const { router } = renderRoute("/");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Déposer ma pièce d'identité" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/usager");
  });

  it("affiche l'en-tête et le pied de page DSFR", async () => {
    renderRoute("/usager");

    expect(await screen.findByRole("banner")).toBeInTheDocument();
    expect(screen.getByRole("contentinfo")).toBeInTheDocument();
    expect(screen.getByRole("main")).toBeInTheDocument();
  });

  it("indique « Espace usager » dans le titre de l'onglet", async () => {
    renderRoute("/usager");

    await waitFor(() => expect(document.title).toMatch(/^Espace usager/));
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = renderRoute("/usager");
    await screen.findByRole("heading", { level: 1 });

    expect(await axe(container)).toHaveNoViolations();
  });
});
