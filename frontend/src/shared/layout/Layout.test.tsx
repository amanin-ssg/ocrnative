import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { renderRoute } from "../../test/renderRoute";

describe("Mise en page commune", () => {
  it("propose des liens d'évitement vers le contenu et le pied de page (RGAA 12.7)", async () => {
    renderRoute("/usager");

    const evitement = await screen.findByRole("navigation", { name: "Accès rapide" });
    expect(within(evitement).getByRole("link", { name: "Contenu" })).toHaveAttribute(
      "href",
      "#contenu",
    );
    expect(within(evitement).getByRole("link", { name: "Pied de page" })).toHaveAttribute(
      "href",
      "#pied-de-page",
    );
    expect(screen.getByRole("main")).toHaveAttribute("id", "contenu");
    expect(screen.getByRole("contentinfo")).toHaveAttribute("id", "pied-de-page");
  });
});
