import { screen, waitFor, within } from "@testing-library/react";
import userEvent, { type UserEvent } from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { axe } from "vitest-axe";
import { BackendGatewayEnMemoire } from "../../shared/adapters/memoire/BackendGatewayEnMemoire";
import { renderRoute } from "../../test/renderRoute";

const CONTINUER = "Continuer vers le dépôt de la carte";
const MESSAGE_NUMERO =
  "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345";
const MESSAGE_EXPIRE =
  "Votre carte est expirée : la date d'expiration doit être aujourd'hui ou plus tard";

async function ouvrirFormulaire(gateway = new BackendGatewayEnMemoire()) {
  const utilisateur = userEvent.setup();
  renderRoute("/usager", { gateway });
  await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
  return utilisateur;
}

function champ(libelle: string) {
  return screen.getByLabelText(new RegExp(`^${libelle.replace(/[()]/g, "\\$&")}`));
}

async function remplirDate(utilisateur: UserEvent, legende: string, jjmmaaaa: string) {
  const groupe = screen.getByRole("group", { name: new RegExp(`^${legende}`) });
  const parties = jjmmaaaa.split("/");
  for (const [index, libelle] of ["Jour", "Mois", "Année"].entries()) {
    const valeur = parties[index] ?? "";
    if (valeur !== "") await utilisateur.type(within(groupe).getByLabelText(libelle), valeur);
  }
}

/** Gherkin : « Prénoms » vide, numéro « AB12 », date d'expiration passée. */
async function remplirAvecTroisErreurs(utilisateur: UserEvent) {
  await utilisateur.type(champ("Nom de naissance"), "Dupont");
  await utilisateur.type(champ("Nom d'usage (facultatif)"), "Martin");
  await remplirDate(utilisateur, "Date de naissance", "14/07/1990");
  await utilisateur.type(champ("Lieu de naissance"), "Lyon (69)");
  await utilisateur.type(champ("Numéro du document"), "AB12");
  await remplirDate(utilisateur, "Date d'expiration", "17/12/2026");
}

function recapitulatif() {
  return screen.getByRole("heading", { name: /^Le formulaire contient/ }).closest("div");
}

describe("Récapitulatif des erreurs (US-5.4)", () => {
  it("n'affiche ni récapitulatif ni « Erreur : » avant la soumission", async () => {
    await ouvrirFormulaire();

    expect(screen.queryByRole("heading", { name: /^Le formulaire contient/ })).toBeNull();
    expect(document.title).not.toMatch(/^Erreur : /);
  });

  it("place le focus sur l'alerte, qui liste les erreurs dans l'ordre du formulaire", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    const alerte = recapitulatif();
    expect(alerte).not.toBeNull();
    await waitFor(() => {
      expect(alerte).toHaveFocus();
    });
    expect(
      within(alerte as HTMLElement).getByRole("heading", {
        name: "Le formulaire contient 3 erreurs",
      }),
    ).toBeInTheDocument();
    expect(
      within(alerte as HTMLElement)
        .getAllByRole("link")
        .map((lien) => lien.textContent),
    ).toEqual([
      "Prénoms : Saisissez vos prénoms",
      `Numéro du document : ${MESSAGE_NUMERO}`,
      `Date d'expiration : ${MESSAGE_EXPIRE}`,
    ]);
  });

  it("dit « 1 erreur » au singulier", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.type(champ("Prénoms"), "Marie");
    await utilisateur.type(champ("Numéro du document"), "CD345");

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(
      screen.getByRole("heading", { name: "Le formulaire contient 1 erreur" }),
    ).toBeInTheDocument();
  });

  it("préfixe le titre de l'onglet par « Erreur : » tant que des erreurs sont affichées", async () => {
    const utilisateur = await ouvrirFormulaire();

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await waitFor(() => {
      expect(document.title).toMatch(/^Erreur : Vos informations d'identité/);
    });
  });

  it("mène au champ texte en erreur quand on active son lien", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await utilisateur.click(
      screen.getByRole("link", { name: `Numéro du document : ${MESSAGE_NUMERO}` }),
    );

    expect(champ("Numéro du document")).toHaveFocus();
  });

  it("fait défiler le champ visé au milieu de l'écran avant de le focaliser", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));
    const defilement = vi.spyOn(champ("Numéro du document"), "scrollIntoView");

    await utilisateur.click(
      screen.getByRole("link", { name: `Numéro du document : ${MESSAGE_NUMERO}` }),
    );

    expect(defilement).toHaveBeenCalledWith({ block: "center" });
  });

  it("expose le récapitulatif focalisé comme une alerte nommée par son titre (#55)", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await waitFor(() => {
      expect(screen.getByRole("alert", { name: "Le formulaire contient 3 erreurs" })).toHaveFocus();
    });
  });

  it("mène au premier champ fautif d'une date", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirDate(utilisateur, "Date de naissance", "14/07/");
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await utilisateur.click(
      screen.getByRole("link", { name: "Date de naissance : Saisissez la date de naissance" }),
    );

    const groupe = screen.getByRole("group", { name: /^Date de naissance/ });
    expect(within(groupe).getByLabelText("Année")).toHaveFocus();
  });

  it("conserve toutes les valeurs saisies après une erreur", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(champ("Nom de naissance")).toHaveValue("Dupont");
    expect(champ("Nom d'usage (facultatif)")).toHaveValue("Martin");
    expect(champ("Lieu de naissance")).toHaveValue("Lyon (69)");
    expect(champ("Numéro du document")).toHaveValue("AB12");
    const naissance = screen.getByRole("group", { name: /^Date de naissance/ });
    expect(within(naissance).getByLabelText("Année")).toHaveValue("1990");
  });

  it("garde le récapitulatif jusqu'à la soumission suivante, puis le retire si tout est valide", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    await utilisateur.type(champ("Prénoms"), "Marie");
    await utilisateur.type(champ("Numéro du document"), "CD345");
    const expiration = screen.getByRole("group", { name: /^Date d'expiration/ });
    await utilisateur.clear(within(expiration).getByLabelText("Année"));
    await utilisateur.type(within(expiration).getByLabelText("Année"), "2033");
    expect(screen.getByRole("heading", { name: /^Le formulaire contient 3/ })).toBeInTheDocument();

    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(screen.queryByRole("heading", { name: /^Le formulaire contient/ })).toBeNull();
    await waitFor(() => {
      expect(document.title).not.toMatch(/^Erreur : /);
    });
  });

  it("n'envoie aucune requête au backend tant que le formulaire est invalide", async () => {
    const gateway = new BackendGatewayEnMemoire();
    const espion = vi.spyOn(gateway, "etatDuService");
    const utilisateur = await ouvrirFormulaire(gateway);
    await waitFor(() => {
      expect(espion).toHaveBeenCalled();
    });
    const appelsAvant = espion.mock.calls.length;

    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(espion).toHaveBeenCalledTimes(appelsAvant);
  });

  it("n'a aucune violation axe avec le récapitulatif affiché", async () => {
    const utilisateur = await ouvrirFormulaire();
    await remplirAvecTroisErreurs(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));

    expect(await axe(document.body)).toHaveNoViolations();
  });
});
