import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { renderRoute } from "../../test/renderRoute";

describe("Page non trouvée (US-3.3)", () => {
  it("affiche « Page non trouvée » dans la mise en page DSFR pour une adresse inconnue", async () => {
    renderRoute("/adresse-inexistante");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Page non trouvée" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("banner")).toBeInTheDocument();
    expect(screen.getByRole("contentinfo")).toBeInTheDocument();
    await waitFor(() => expect(document.title).toMatch(/^Page non trouvée/));
  });

  it("ramène à /usager par le lien « Retour à l'accueil »", async () => {
    const user = userEvent.setup();
    const { router } = renderRoute("/adresse-inexistante");

    await user.click(
      within(await screen.findByRole("main")).getByRole("link", { name: "Retour à l'accueil" }),
    );

    expect(
      await screen.findByRole("heading", { level: 1, name: "Déposer ma pièce d'identité" }),
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/usager");
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = renderRoute("/adresse-inexistante");
    await screen.findByRole("heading", { level: 1, name: "Page non trouvée" });

    expect(await axe(container)).toHaveNoViolations();
  });
});

describe("Erreur inattendue (relecture PR 22)", () => {
  const chargementEnEchec = () => Promise.reject(new Error("chunk introuvable"));

  beforeEach(() => {
    // React Router journalise l'erreur capturée : attendu ici, on n'encombre pas la sortie.
    vi.spyOn(console, "error").mockImplementation(() => undefined);
    vi.spyOn(console, "warn").mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("affiche une page d'erreur DSFR, avec en-tête et pied de page, si l'espace agent ne se charge pas", async () => {
    renderRoute("/agent", { chargerEspaceAgent: chargementEnEchec });

    expect(
      await screen.findByRole("heading", { level: 1, name: "Erreur inattendue" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("banner")).toBeInTheDocument();
    expect(screen.getByRole("contentinfo")).toBeInTheDocument();
    expect(
      within(screen.getByRole("main")).getByRole("link", { name: "Retour à l'accueil" }),
    ).toHaveAttribute("href", "/usager");
    await waitFor(() => expect(document.title).toMatch(/^Erreur inattendue/));
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = renderRoute("/agent", { chargerEspaceAgent: chargementEnEchec });
    await screen.findByRole("heading", { level: 1, name: "Erreur inattendue" });

    expect(await axe(container)).toHaveNoViolations();
  });
});
