import { screen, within } from "@testing-library/react";
import userEvent, { type UserEvent } from "@testing-library/user-event";
import { BackendGatewayEnMemoire } from "../shared/adapters/memoire/BackendGatewayEnMemoire";
import { DepotDossierEnMemoire } from "../shared/adapters/memoire/DepotDossierEnMemoire";
import { renderRoute } from "./renderRoute";

/** Champ par le début de son libellé (les libellés peuvent porter une mention). */
export function champ(libelle: string) {
  return screen.getByLabelText(new RegExp(`^${libelle.replace(/[()]/g, "\\$&")}`));
}

export async function remplirDate(utilisateur: UserEvent, legende: string, jjmmaaaa: string) {
  const groupe = screen.getByRole("group", { name: new RegExp(`^${legende}`) });
  const [jour = "", mois = "", annee = ""] = jjmmaaaa.split("/");
  await utilisateur.type(within(groupe).getByLabelText("Jour"), jour);
  await utilisateur.type(within(groupe).getByLabelText("Mois"), mois);
  await utilisateur.type(within(groupe).getByLabelText("Année"), annee);
}

/** Saisie valide au 18/12/2026, l'horloge figée des tests. */
export async function remplirFormulaireValide(utilisateur: UserEvent) {
  await utilisateur.type(champ("Nom de naissance"), "Dupont");
  await utilisateur.type(champ("Prénoms"), "Marie, Louise");
  await remplirDate(utilisateur, "Date de naissance", "14/07/1990");
  await utilisateur.type(champ("Lieu de naissance"), "Lyon (69)");
  await utilisateur.type(champ("Numéro du document"), "ab12 cd345");
  await remplirDate(utilisateur, "Date d'expiration", "03/05/2033");
}

/** Remplit l'étape 1 et arrive à l'étape 2 (/usager/carte). */
export async function arriverALEtape2(
  gateway = new BackendGatewayEnMemoire(),
  depot = new DepotDossierEnMemoire(),
) {
  const utilisateur = userEvent.setup();
  const vue = renderRoute("/usager", { gateway, depot });
  await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
  await remplirFormulaireValide(utilisateur);
  await utilisateur.click(
    screen.getByRole("button", { name: "Continuer vers le dépôt de la carte" }),
  );
  await screen.findByRole("heading", { level: 1, name: "Votre carte d'identité" });
  return { utilisateur, ...vue };
}
