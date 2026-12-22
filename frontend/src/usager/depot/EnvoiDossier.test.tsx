import { screen, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { axe } from "vitest-axe";
import { BackendGatewayEnMemoire } from "../../shared/adapters/memoire/BackendGatewayEnMemoire";
import { DepotDossierEnMemoire } from "../../shared/adapters/memoire/DepotDossierEnMemoire";
import { arriverALEtape2, champ } from "../../test/parcoursUsager";

const MO = 1024 * 1024;
const LIBELLE = "Photo ou scan du recto de votre carte";
const ENVOYER = "Envoyer mon dossier";
const PANNE =
  "Votre dossier n'a pas pu être envoyé. Vos informations et votre fichier sont conservés : réessayez dans quelques instants.";

function fichierDe(nom: string, octets: number, type: string) {
  const fichier = new File([], nom, { type });
  Object.defineProperty(fichier, "size", { value: octets });
  return fichier;
}

function champFichier() {
  return screen.getByLabelText(new RegExp(`^${LIBELLE}`));
}

/** Arrive à l'étape 2 avec un dépôt en mémoire et un JPEG conforme choisi. */
async function pretAEnvoyer(depot = new DepotDossierEnMemoire()) {
  const vue = await arriverALEtape2(new BackendGatewayEnMemoire(), depot);
  await vue.utilisateur.upload(
    champFichier(),
    fichierDe("carte-recto.jpg", Math.round(2.4 * MO), "image/jpeg"),
  );
  return { ...vue, depot };
}

describe("Envoyer mon dossier (US-6.5)", () => {
  it("envoie l'identité saisie et le fichier, puis confirme avec le numéro", async () => {
    const { utilisateur, depot } = await pretAEnvoyer();

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    const titre = await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
    // Le focus est posé par un effet, après l'affichage du titre : on l'attend.
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
    expect(screen.getByText("OCR-2026-000042")).toBeInTheDocument();
    expect(
      screen.getByText("Conservez ce numéro : il identifie votre dossier."),
    ).toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 2, name: "Et ensuite ?" })).toBeInTheDocument();
    expect(document.title).toMatch(/^Dossier envoyé – Espace usager/);
    expect(screen.queryByRole("link", { name: "Modifier mes informations" })).toBeNull();

    expect(depot.depots).toHaveLength(1);
    expect(depot.depots[0]?.fichier.name).toBe("carte-recto.jpg");
    expect(depot.depots[0]?.identite).toEqual({
      nomDeNaissance: "Dupont",
      nomDUsage: "",
      prenoms: "Marie, Louise",
      dateDeNaissance: { jour: "14", mois: "07", annee: "1990" },
      lieuDeNaissance: "Lyon (69)",
      numeroDocument: "ab12 cd345",
      dateExpiration: { jour: "03", mois: "05", annee: "2033" },
    });
  });

  it("n'envoie qu'une fois : bouton désactivé et « Envoi en cours… » pendant l'envoi", async () => {
    const depot = new DepotDossierEnMemoire();
    const liberer = depot.retenir();
    const { utilisateur } = await pretAEnvoyer(depot);
    const bouton = screen.getByRole("button", { name: ENVOYER });

    await utilisateur.click(bouton);
    await utilisateur.click(bouton);

    expect(bouton).toBeDisabled();
    expect(screen.getByText("Envoi en cours…")).toHaveAttribute("role", "status");
    expect(depot.depots).toHaveLength(1);

    liberer();
    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
    expect(depot.depots).toHaveLength(1);
  });

  it("termine le parcours : /usager/carte renvoie à un formulaire vide", async () => {
    const { utilisateur, router } = await pretAEnvoyer();
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });

    await router.navigate("/usager/carte");

    await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
    expect(router.state.location.pathname).toBe("/usager");
    expect(champ("Nom de naissance")).toHaveValue("");
  });

  it("sans dossier envoyé, /usager/confirmation renvoie à l'étape 1", async () => {
    const { router } = await arriverALEtape2();

    await router.navigate("/usager/confirmation");

    await screen.findByRole("heading", { level: 1, name: "Vos informations d'identité" });
    expect(router.state.location.pathname).toBe("/usager");
  });

  it.each([
    ["PDF_PLUSIEURS_PAGES", "Le PDF doit contenir une seule page : le recto de votre carte"],
    ["FICHIER_TROP_LOURD", "Le fichier dépasse 10 Mo : choisissez un fichier plus léger"],
    ["FICHIER_ILLISIBLE", "Le fichier est vide ou illisible : choisissez un autre fichier"],
  ])("affiche sous le champ le refus %s du serveur", async (code, message) => {
    const depot = new DepotDossierEnMemoire({
      issue: "refuse",
      erreurs: [{ champ: "fichier", code }],
    });
    const { utilisateur } = await pretAEnvoyer(depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    const recapitulatif = await screen.findByRole("alert", {
      name: "Le formulaire contient 1 erreur",
    });
    await waitFor(() => {
      expect(recapitulatif).toHaveFocus();
    });
    expect(champFichier()).toHaveAttribute("aria-invalid", "true");
    expect(champFichier()).toHaveAccessibleDescription(new RegExp(message));
    expect(screen.getByText("carte-recto.jpg – 2,4 Mo")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: ENVOYER })).toBeEnabled();
  });

  it("revient à l'étape 1 avec les erreurs d'identité refusées par le serveur", async () => {
    const depot = new DepotDossierEnMemoire({
      issue: "refuse",
      erreurs: [{ champ: "lieuDeNaissance", code: "CARACTERES_INTERDITS" }],
    });
    const { utilisateur, router } = await pretAEnvoyer(depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    const titre = await screen.findByRole("heading", {
      level: 1,
      name: "Vos informations d'identité",
    });
    expect(router.state.location.pathname).toBe("/usager");
    expect(screen.getByRole("alert", { name: "Le formulaire contient 1 erreur" })).toBeVisible();
    expect(titre).toBeInTheDocument();
    expect(champ("Lieu de naissance")).toHaveValue("Lyon (69)");
    expect(champ("Lieu de naissance")).toHaveAttribute("aria-invalid", "true");
    expect(champ("Lieu de naissance")).toHaveAccessibleDescription(/alphabet latin/);
  });

  it.each([
    ["une panne", { issue: "panne" as const }],
    [
      "un refus hors contrat",
      { issue: "refuse" as const, erreurs: [{ champ: "inconnu", code: "BIZARRE" }] },
    ],
  ])("signale %s et garde la saisie et le fichier", async (_cas, resultat) => {
    const depot = new DepotDossierEnMemoire(resultat);
    const { utilisateur } = await pretAEnvoyer(depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    const alerte = await screen.findByRole("alert", { name: "Envoi impossible" });
    expect(alerte).toHaveTextContent(PANNE);
    await waitFor(() => {
      expect(alerte).toHaveFocus();
    });
    expect(screen.getByText("carte-recto.jpg – 2,4 Mo")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: ENVOYER })).toBeEnabled();
    expect(screen.getByRole("region", { name: "Vos informations" })).toHaveTextContent("Dupont");
  });

  it("signale une panne si le port rejette malgré son contrat, et réactive le bouton", async () => {
    const depot = new DepotDossierEnMemoire();
    vi.spyOn(depot, "deposer").mockRejectedValue(new Error("bug d'adaptateur"));
    const { utilisateur } = await pretAEnvoyer(depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    expect(await screen.findByRole("alert", { name: "Envoi impossible" })).toHaveTextContent(PANNE);
    expect(screen.getByRole("button", { name: ENVOYER })).toBeEnabled();
    expect(screen.queryByText("Envoi en cours…")).toBeNull();
  });

  it("signale aux développeurs un refus hors contrat", async () => {
    const erreurConsole = vi.spyOn(console, "error").mockImplementation(() => undefined);
    const depot = new DepotDossierEnMemoire({
      issue: "refuse",
      erreurs: [{ champ: "inconnu", code: "BIZARRE" }],
    });
    const { utilisateur } = await pretAEnvoyer(depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    await screen.findByRole("alert", { name: "Envoi impossible" });
    expect(erreurConsole).toHaveBeenCalledWith(expect.stringContaining("inconnu / BIZARRE"));
    erreurConsole.mockRestore();
  });

  it("ne quitte pas l'étape 2 par « Modifier mes informations » pendant l'envoi", async () => {
    const depot = new DepotDossierEnMemoire();
    const liberer = depot.retenir();
    const { utilisateur, router } = await pretAEnvoyer(depot);
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    const lien = screen.getByRole("link", { name: "Modifier mes informations" });
    expect(lien).toHaveAttribute("aria-disabled", "true");
    await utilisateur.click(lien);

    expect(router.state.location.pathname).toBe("/usager/carte");
    liberer();
    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
  });

  it("réessaie après une panne et confirme", async () => {
    const depot = new DepotDossierEnMemoire({ issue: "panne" });
    const { utilisateur } = await pretAEnvoyer(depot);
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    await screen.findByRole("alert", { name: "Envoi impossible" });

    depot.repondre({ issue: "depose", numero: "OCR-2026-000043" });
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
    expect(screen.getByText("OCR-2026-000043")).toBeInTheDocument();
    expect(depot.depots).toHaveLength(2);
  });

  it("n'appelle pas le port quand le fichier est refusé localement", async () => {
    const depot = new DepotDossierEnMemoire();
    const { utilisateur } = await arriverALEtape2(new BackendGatewayEnMemoire(), depot);

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    await waitFor(() => {
      expect(champFichier()).toHaveAttribute("aria-invalid", "true");
    });
    expect(depot.depots).toHaveLength(0);
  });

  it("n'a aucune violation axe : page en panne et page de confirmation", async () => {
    const depot = new DepotDossierEnMemoire({ issue: "panne" });
    const { utilisateur } = await pretAEnvoyer(depot);
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    await screen.findByRole("alert", { name: "Envoi impossible" });
    expect(await axe(document.body)).toHaveNoViolations();

    depot.repondre({ issue: "depose", numero: "OCR-2026-000042" });
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
    expect(await axe(document.body)).toHaveNoViolations();
  });
});
