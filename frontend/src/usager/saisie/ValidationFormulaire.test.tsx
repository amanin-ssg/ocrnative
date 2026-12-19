import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { axe } from "vitest-axe";
import { renderRoute } from "../../test/renderRoute";

const CONTINUER = "Continuer vers le dépôt de la carte";

async function ouvrirFormulaire() {
  const utilisateur = userEvent.setup();
  const vue = renderRoute("/usager");
  await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
  return { utilisateur, ...vue };
}

function champ(libelle: string) {
  return screen.getByLabelText(new RegExp(`^${libelle.replace(/[()]/g, "\\$&")}`));
}

describe("Avertir d'un champ vide ou mal rempli (US-5.2)", () => {
  it("n'affiche aucune erreur avant la soumission", async () => {
    await ouvrirFormulaire();

    expect(champ("Nom de naissance")).not.toHaveAttribute("aria-invalid");
    expect(screen.queryByText("Saisissez votre nom de naissance")).not.toBeInTheDocument();
  });

  it("marque un champ obligatoire vide et explique comment le corriger", async () => {
    const { utilisateur } = await ouvrirFormulaire();

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    const nom = champ("Nom de naissance");
    expect(nom).toHaveAttribute("aria-invalid", "true");
    expect(nom).toHaveAccessibleDescription(/Saisissez votre nom de naissance/);
    expect(screen.getByText("Saisissez votre nom de naissance")).toBeVisible();
  });

  it("garde le nom d'usage facultatif", async () => {
    const { utilisateur } = await ouvrirFormulaire();

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(champ("Nom d'usage (facultatif)")).not.toHaveAttribute("aria-invalid");
  });

  it.each([
    ["Nom de naissance", "Dupont-Moreau", true],
    ["Nom de naissance", "D'Artagnan", true],
    ["Nom de naissance", "Le Gall", true],
    ["Nom de naissance", "Héloïse", true],
    ["Nom de naissance", "Dupont2", false],
    ["Nom de naissance", "Dupont@", false],
    ["Prénoms", "Marie, Louise", true],
    ["Lieu de naissance", "Lyon (69)", true],
    ["Lieu de naissance", "Paris 15e (75)", true],
    ["Lieu de naissance", "Madrid (Espagne)", true],
    ["Lieu de naissance", "Lyon@69", false],
    ["Numéro du document", "AB12CD345", true],
    ["Numéro du document", "ab12 cd345", true],
    ["Numéro du document", "AB12CD34", false],
    ["Numéro du document", "AB12CD3456", false],
    ["Numéro du document", "AB12-CD345", false],
  ])("« %s » valant « %s » est valide : %s", async (libelle, valeur, valide) => {
    const { utilisateur } = await ouvrirFormulaire();

    await utilisateur.type(champ(libelle), valeur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    if (valide) {
      expect(champ(libelle)).not.toHaveAttribute("aria-invalid");
    } else {
      expect(champ(libelle)).toHaveAttribute("aria-invalid", "true");
    }
  });

  it("explique le caractère refusé dans les prénoms", async () => {
    const { utilisateur } = await ouvrirFormulaire();

    await utilisateur.type(champ("Prénoms"), "Marie; Louise");
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(champ("Prénoms")).toHaveAccessibleDescription(
      /Les prénoms ne peuvent contenir que des lettres de l'alphabet latin, espaces, virgules, traits d'union et apostrophes/,
    );
  });

  it("efface l'erreur dès que le champ est corrigé", async () => {
    const { utilisateur } = await ouvrirFormulaire();
    await utilisateur.type(champ("Numéro du document"), "AB12");
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));
    const message = "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345";
    expect(screen.getByText(message)).toBeInTheDocument();

    await utilisateur.type(champ("Numéro du document"), "CD345");

    expect(screen.queryByText(message)).not.toBeInTheDocument();
    expect(champ("Numéro du document")).not.toHaveAttribute("aria-invalid");
  });

  it("garde l'erreur tant que le champ reste faux", async () => {
    const { utilisateur } = await ouvrirFormulaire();
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await utilisateur.type(champ("Nom de naissance"), "Dupont2");

    expect(champ("Nom de naissance")).toHaveAccessibleDescription(
      /Le nom ne peut contenir que des lettres de l'alphabet latin, espaces, traits d'union et apostrophes/,
    );
  });

  it("ne présente aucune violation d'accessibilité, formulaire en erreur", async () => {
    const { utilisateur, container } = await ouvrirFormulaire();

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(await axe(container)).toHaveNoViolations();
  });
});
