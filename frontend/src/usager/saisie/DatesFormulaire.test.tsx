import { screen, within } from "@testing-library/react";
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

function groupe(nom: string) {
  return screen.getByRole("group", { name: new RegExp(`^${nom}`) });
}

async function saisirDate(
  utilisateur: ReturnType<typeof userEvent.setup>,
  nom: string,
  [jour, mois, annee]: [string, string, string],
) {
  const g = groupe(nom);
  if (jour) await utilisateur.type(within(g).getByLabelText("Jour"), jour);
  if (mois) await utilisateur.type(within(g).getByLabelText("Mois"), mois);
  if (annee) await utilisateur.type(within(g).getByLabelText("Année"), annee);
}

describe("Saisir des dates valides et cohérentes (US-5.3), le 18/12/2026", () => {
  it.each([
    [["14", "07", "1990"], undefined],
    [["31", "02", "1990"], "Cette date n'existe pas"],
    [["29", "02", "2024"], undefined],
    [["18", "12", "2026"], "La date de naissance doit être dans le passé"],
    [["01", "01", "1900"], "Vérifiez l'année de naissance"],
    [
      ["14", "07", "90"],
      "La date doit comporter un jour, un mois et une année en chiffres, par exemple 14 07 1990",
    ],
  ] as const)("date de naissance %j → %s", async (parties, message) => {
    const { utilisateur } = await ouvrirFormulaire();

    await saisirDate(utilisateur, "Date de naissance", [...parties]);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    const g = groupe("Date de naissance");
    if (message === undefined) {
      expect(within(g).queryByText(/./, { selector: ".fr-message--error" })).toBeNull();
      expect(within(g).getByLabelText("Jour")).not.toHaveAttribute("aria-invalid");
    } else {
      expect(within(g).getByText(message)).toBeInTheDocument();
      expect(g).toHaveAccessibleDescription(new RegExp(message));
    }
  });

  it.each([
    [["03", "05", "2033"], undefined],
    [["18", "12", "2026"], undefined],
    [
      ["17", "12", "2026"],
      "Votre carte est expirée : la date d'expiration doit être aujourd'hui ou plus tard",
    ],
  ] as const)("date d'expiration %j, née le 14/07/1990 → %s", async (parties, message) => {
    const { utilisateur } = await ouvrirFormulaire();

    await saisirDate(utilisateur, "Date de naissance", ["14", "07", "1990"]);
    await saisirDate(utilisateur, "Date d'expiration", [...parties]);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    const g = groupe("Date d'expiration");
    if (message === undefined) {
      expect(within(g).getByLabelText("Année")).not.toHaveAttribute("aria-invalid");
    } else {
      expect(within(g).getByText(message)).toBeInTheDocument();
    }
  });

  it("signale une date incomplète et marque le champ manquant", async () => {
    const { utilisateur } = await ouvrirFormulaire();

    await saisirDate(utilisateur, "Date d'expiration", ["18", "12", ""]);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    const g = groupe("Date d'expiration");
    expect(within(g).getByText("Saisissez la date d'expiration")).toBeInTheDocument();
    expect(within(g).getByLabelText("Année")).toHaveAttribute("aria-invalid", "true");
    expect(within(g).getByLabelText("Jour")).not.toHaveAttribute("aria-invalid");
    // Encadré rouge DSFR sur le seul champ fautif, pas seulement l'attribut.
    expect(within(g).getByLabelText("Année")).toHaveClass("fr-input--error");
    expect(within(g).getByLabelText("Jour")).not.toHaveClass("fr-input--error");
  });

  it("efface l'erreur du groupe dès que la date est corrigée", async () => {
    const { utilisateur } = await ouvrirFormulaire();
    await saisirDate(utilisateur, "Date d'expiration", ["18", "12", ""]);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await utilisateur.type(within(groupe("Date d'expiration")).getByLabelText("Année"), "2030");

    expect(screen.queryByText("Saisissez la date d'expiration")).not.toBeInTheDocument();
  });

  it("ne présente aucune violation d'accessibilité, dates en erreur", async () => {
    const { utilisateur, container } = await ouvrirFormulaire();

    await saisirDate(utilisateur, "Date de naissance", ["31", "02", "1990"]);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(await axe(container)).toHaveNoViolations();
  });
});
