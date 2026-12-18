import { screen, waitFor, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { renderRoute } from "../../test/renderRoute";

async function ouvrirFormulaire() {
  const vue = renderRoute("/usager");
  await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
  return vue;
}

const CHAMPS_TEXTE = [
  "Nom de naissance",
  "Nom d'usage (facultatif)",
  "Prénoms",
  "Lieu de naissance",
  "Numéro du document",
];

describe("Formulaire guidé de saisie d'identité (US-5.1)", () => {
  describe("l'usager découvre le formulaire", () => {
    it("ouvre la page sur le titre de niveau 1, avant le titre de l'indicateur d'étapes", async () => {
      await ouvrirFormulaire();

      const titres = within(screen.getByRole("main")).getAllByRole("heading");
      expect(titres[0]).toHaveAccessibleName("Vos informations d'identité");
      expect(titres[0]?.tagName).toBe("H1");
      expect(titres[1]?.tagName).toBe("H2");
    });

    it("annonce l'étape 1 sur 2 « Vos informations » et l'étape suivante", async () => {
      await ouvrirFormulaire();

      const etape = screen.getByRole("heading", { level: 2, name: /Vos informations/ });
      expect(etape).toHaveTextContent("Étape 1 sur 2");
      expect(screen.getByText(/Votre carte d'identité/)).toBeInTheDocument();
    });

    it("indique que tous les champs sont obligatoires sauf mention contraire", async () => {
      await ouvrirFormulaire();

      expect(
        screen.getByText("Tous les champs sont obligatoires sauf mention contraire."),
      ).toBeInTheDocument();
    });

    it("nomme l'onglet « Vos informations d'identité – Espace usager »", async () => {
      await ouvrirFormulaire();

      await waitFor(() =>
        expect(document.title).toMatch(/^Vos informations d'identité – Espace usager/),
      );
    });

    it("propose le bouton « Continuer vers le dépôt de la carte »", async () => {
      await ouvrirFormulaire();

      expect(
        screen.getByRole("button", { name: "Continuer vers le dépôt de la carte" }),
      ).toBeInTheDocument();
    });
  });

  describe("chaque champ a un libellé visible et une aide de format", () => {
    it.each(CHAMPS_TEXTE)("trouve « %s » par son libellé, vide au chargement", async (libelle) => {
      await ouvrirFormulaire();

      const champ = screen.getByLabelText(new RegExp(`^${libelle.replace(/[()]/g, "\\$&")}`));
      expect(champ).toHaveValue("");
      expect(champ).not.toHaveAttribute("placeholder");
      expect(champ).toHaveAttribute("aria-describedby");
      expect(champ).toHaveAccessibleDescription();
    });

    it.each(["Date de naissance", "Date d'expiration"])(
      "groupe « %s » en trois champs Jour, Mois, Année",
      async (date) => {
        await ouvrirFormulaire();

        const groupe = screen.getByRole("group", { name: new RegExp(`^${date}`) });
        expect(groupe).toHaveAccessibleDescription(/Exemple/);
        for (const partie of ["Jour", "Mois", "Année"]) {
          const champ = within(groupe).getByLabelText(partie);
          expect(champ).toHaveValue("");
          expect(champ).not.toHaveAttribute("placeholder");
        }
      },
    );

    it("présente les champs dans l'ordre de la carte", async () => {
      await ouvrirFormulaire();

      const formulaire = screen.getByRole("form", { name: "Vos informations d'identité" });
      // Les id servent d'ancres aux liens du récapitulatif des erreurs (US-5.4).
      const ids = within(formulaire)
        .getAllByRole("textbox")
        .map((champ) => champ.id);
      expect(ids).toEqual([
        "nomDeNaissance",
        "nomDUsage",
        "prenoms",
        "dateDeNaissance-jour",
        "dateDeNaissance-mois",
        "dateDeNaissance-annee",
        "lieuDeNaissance",
        "numeroDocument",
        "dateExpiration-jour",
        "dateExpiration-mois",
        "dateExpiration-annee",
      ]);
    });
  });

  describe("les champs indiquent leur finalité", () => {
    it("aide le remplissage automatique du nom et des prénoms", async () => {
      await ouvrirFormulaire();

      expect(screen.getByLabelText(/^Nom de naissance/)).toHaveAttribute(
        "autocomplete",
        "family-name",
      );
      expect(screen.getByLabelText(/^Prénoms/)).toHaveAttribute("autocomplete", "given-name");
    });

    it("aide le remplissage de la date de naissance, au clavier numérique", async () => {
      await ouvrirFormulaire();

      const groupe = screen.getByRole("group", { name: /^Date de naissance/ });
      expect(within(groupe).getByLabelText("Jour")).toHaveAttribute("autocomplete", "bday-day");
      expect(within(groupe).getByLabelText("Mois")).toHaveAttribute("autocomplete", "bday-month");
      expect(within(groupe).getByLabelText("Année")).toHaveAttribute("autocomplete", "bday-year");
    });

    it.each(["Date de naissance", "Date d'expiration"])(
      "propose un clavier numérique pour « %s »",
      async (date) => {
        await ouvrirFormulaire();

        const groupe = screen.getByRole("group", { name: new RegExp(`^${date}`) });
        for (const champ of within(groupe).getAllByRole("textbox")) {
          expect(champ).toHaveAttribute("inputmode", "numeric");
        }
      },
    );

    it("ne corrige pas l'orthographe du numéro du document", async () => {
      await ouvrirFormulaire();

      expect(screen.getByLabelText(/^Numéro du document/)).toHaveAttribute("spellcheck", "false");
    });
  });

  describe("l'aide visuelle a une alternative textuelle", () => {
    it("masque le schéma aux technologies d'assistance et décrit les 6 informations", async () => {
      const { container } = await ouvrirFormulaire();

      const aide = screen.getByRole("complementary", { name: "Où trouver ces informations ?" });
      expect(container.querySelector("svg[data-schema-carte]")).toHaveAttribute(
        "aria-hidden",
        "true",
      );
      expect(within(aide).getAllByRole("listitem")).toHaveLength(6);
      expect(aide).not.toHaveTextContent(/spécimen/);
    });
  });

  describe("petit écran", () => {
    afterEach(() => {
      vi.unstubAllGlobals();
    });

    it("replie l'aide avant le formulaire, dans un bloc que l'on peut déplier", async () => {
      vi.stubGlobal("matchMedia", (requete: string) => ({
        matches: requete.includes("max-width"),
        media: requete,
        addEventListener: () => undefined,
        removeEventListener: () => undefined,
      }));
      const utilisateur = userEvent.setup();
      await ouvrirFormulaire();

      const bouton = screen.getByRole("button", { name: "Où trouver ces informations ?" });
      expect(bouton).toHaveAttribute("aria-expanded", "false");
      expect(screen.queryByRole("complementary")).not.toBeInTheDocument();
      const formulaire = screen.getByRole("form", { name: "Vos informations d'identité" });
      expect(bouton.compareDocumentPosition(formulaire)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);

      await utilisateur.click(bouton);

      expect(bouton).toHaveAttribute("aria-expanded", "true");
      const contenu = document.getElementById(bouton.getAttribute("aria-controls") ?? "");
      if (contenu === null) throw new Error("contenu de l'accordéon introuvable");
      expect(within(contenu).getAllByRole("listitem")).toHaveLength(6);
    });
  });

  it("ne présente aucune violation d'accessibilité, formulaire vide", async () => {
    const { container } = await ouvrirFormulaire();

    expect(await axe(container)).toHaveNoViolations();
  });
});
