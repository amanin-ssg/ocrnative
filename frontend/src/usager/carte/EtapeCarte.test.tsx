import { screen, waitFor, within } from "@testing-library/react";
import userEvent, { type UserEvent } from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { axe } from "vitest-axe";
import { BackendGatewayEnMemoire } from "../../shared/adapters/memoire/BackendGatewayEnMemoire";
import { renderRoute } from "../../test/renderRoute";

const CONTINUER = "Continuer vers le dépôt de la carte";

function champ(libelle: string) {
  return screen.getByLabelText(new RegExp(`^${libelle.replace(/[()]/g, "\\$&")}`));
}

async function remplirDate(utilisateur: UserEvent, legende: string, jjmmaaaa: string) {
  const groupe = screen.getByRole("group", { name: new RegExp(`^${legende}`) });
  const [jour = "", mois = "", annee = ""] = jjmmaaaa.split("/");
  await utilisateur.type(within(groupe).getByLabelText("Jour"), jour);
  await utilisateur.type(within(groupe).getByLabelText("Mois"), mois);
  await utilisateur.type(within(groupe).getByLabelText("Année"), annee);
}

async function remplirFormulaireValide(utilisateur: UserEvent) {
  await utilisateur.type(champ("Nom de naissance"), "Dupont");
  await utilisateur.type(champ("Prénoms"), "Marie, Louise");
  await remplirDate(utilisateur, "Date de naissance", "14/07/1990");
  await utilisateur.type(champ("Lieu de naissance"), "Lyon (69)");
  await utilisateur.type(champ("Numéro du document"), "ab12 cd345");
  await remplirDate(utilisateur, "Date d'expiration", "03/05/2033");
}

async function arriverALEtape2(gateway = new BackendGatewayEnMemoire()) {
  const utilisateur = userEvent.setup();
  const vue = renderRoute("/usager", { gateway });
  await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
  await remplirFormulaireValide(utilisateur);
  await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));
  await screen.findByRole("heading", { level: 1, name: "Votre carte d'identité" });
  return { utilisateur, ...vue };
}

describe("Passage à l'étape 2 : dépôt de la carte (US-5.6)", () => {
  it("mène à /usager/carte après une soumission valide, à l'étape 2 sur 2", async () => {
    const { router } = await arriverALEtape2();

    expect(router.state.location.pathname).toBe("/usager/carte");
    expect(screen.getByText(/Étape 2 sur 2/)).toBeInTheDocument();
    // Le focus annonce l'arrivée à l'étape 2 au lecteur d'écran et repart du titre au clavier.
    await waitFor(() => {
      expect(
        screen.getByRole("heading", { level: 1, name: "Votre carte d'identité" }),
      ).toHaveFocus();
    });
    await waitFor(() => {
      expect(document.title).toMatch(/^Votre carte d'identité – Espace usager/);
    });
  });

  it("récapitule les informations saisies, nom d'usage omis s'il est vide", async () => {
    await arriverALEtape2();

    const recap = screen.getByRole("region", { name: "Vos informations" });
    const valeur = (libelle: string) =>
      within(recap).getByText(libelle).nextElementSibling?.textContent;
    expect(valeur("Nom de naissance")).toBe("Dupont");
    expect(valeur("Prénoms")).toBe("Marie, Louise");
    expect(valeur("Date de naissance")).toBe("14/07/1990");
    expect(valeur("Lieu de naissance")).toBe("Lyon (69)");
    expect(valeur("Numéro du document")).toBe("AB12CD345");
    expect(valeur("Date d'expiration")).toBe("03/05/2033");
    expect(within(recap).queryByText("Nom d'usage")).toBeNull();
  });

  it("n'envoie aucune requête au backend", async () => {
    const gateway = new BackendGatewayEnMemoire();
    const espion = vi.spyOn(gateway, "etatDuService");
    const utilisateur = userEvent.setup();
    renderRoute("/usager", { gateway });
    await waitFor(() => {
      expect(espion).toHaveBeenCalled();
    });
    const appelsAvant = espion.mock.calls.length;

    await remplirFormulaireValide(utilisateur);
    await utilisateur.click(screen.getByRole("button", { name: CONTINUER }));
    await screen.findByRole("heading", { level: 1, name: "Votre carte d'identité" });

    expect(espion).toHaveBeenCalledTimes(appelsAvant);
  });

  it("revient sur /usager avec tous les champs remplis par « Modifier mes informations »", async () => {
    const { utilisateur, router } = await arriverALEtape2();

    await utilisateur.click(screen.getByRole("link", { name: "Modifier mes informations" }));

    const titre = await screen.findByRole("heading", {
      level: 1,
      name: "Vos informations d'identité",
    });
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
    expect(router.state.location.pathname).toBe("/usager");
    expect(champ("Nom de naissance")).toHaveValue("Dupont");
    expect(champ("Prénoms")).toHaveValue("Marie, Louise");
    expect(champ("Numéro du document")).toHaveValue("ab12 cd345");
    const expiration = screen.getByRole("group", { name: /^Date d'expiration/ });
    expect(within(expiration).getByLabelText("Année")).toHaveValue("2033");
    expect(screen.queryByRole("heading", { name: /^Le formulaire contient/ })).toBeNull();
  });

  it("redirige vers /usager un accès direct à /usager/carte sans saisie", async () => {
    const { router } = renderRoute("/usager/carte");

    const titre = await screen.findByRole("heading", {
      level: 1,
      name: "Vos informations d'identité",
    });
    expect(router.state.location.pathname).toBe("/usager");
    // Arrivée directe : le focus reste en haut de page, pour les liens d'évitement.
    expect(titre).not.toHaveFocus();
  });

  it("ne garde aucune information saisie dans localStorage ni sessionStorage", async () => {
    await arriverALEtape2();

    // Le DSFR y garde seulement le thème d'affichage (scheme) : aucune donnée de la saisie.
    const contenu = [localStorage, sessionStorage].flatMap((stockage) =>
      Object.keys(stockage).map((cle) => `${cle}=${stockage.getItem(cle) ?? ""}`),
    );
    expect(contenu.join("\n")).not.toMatch(/Dupont|Marie|Lyon|AB12|1990|2033/i);
  });

  it("n'a aucune violation axe à l'étape 2", async () => {
    await arriverALEtape2();

    expect(await axe(document.body)).toHaveNoViolations();
  });
});
