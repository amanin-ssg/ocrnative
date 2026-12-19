import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { axe } from "vitest-axe";
import { BackendGatewayEnMemoire } from "../../shared/adapters/memoire/BackendGatewayEnMemoire";
import { DepotDossierEnMemoire } from "../../shared/adapters/memoire/DepotDossierEnMemoire";
import { arriverALEtape2 } from "../../test/parcoursUsager";

const MO = 1024 * 1024;
const LIBELLE = "Photo ou scan du recto de votre carte";
const ENVOYER = "Envoyer mon dossier";
// `accept` n'est qu'une aide au choix : la validation ne s'y fie pas, les tests non plus.
const SANS_ACCEPT = userEvent.setup({ applyAccept: false });

/** Fichier de la taille voulue, sans allouer son contenu. */
function fichierDe(nom: string, octets: number, type: string) {
  const fichier = new File([], nom, { type });
  Object.defineProperty(fichier, "size", { value: octets });
  return fichier;
}

function champFichier() {
  return screen.getByLabelText(new RegExp(`^${LIBELLE}`));
}

describe("Joindre le recto de ma carte (US-6.4)", () => {
  it("donne les consignes avant le choix : formats et taille maximale", async () => {
    await arriverALEtape2();

    expect(champFichier()).toHaveAttribute("type", "file");
    expect(champFichier()).toHaveAttribute("accept", ".jpg,.jpeg,.png,.pdf");
    expect(
      screen.getByText(
        "Formats acceptés : JPG, PNG ou PDF d'une seule page. Taille maximale : 10 Mo.",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByText(/arrive dans une prochaine version/)).toBeNull();
  });

  it("donne les conseils de prise de vue en liste", async () => {
    await arriverALEtape2();

    const conseils = screen.getByRole("list", { name: /Conseils/ });
    expect(conseils.querySelectorAll("li")).toHaveLength(5);
  });

  it("affiche le nom et la taille du fichier choisi, sans requête ni aperçu", async () => {
    const gateway = new BackendGatewayEnMemoire();
    const espion = vi.spyOn(gateway, "etatDuService");
    const { utilisateur } = await arriverALEtape2(gateway);
    const appelsAvant = espion.mock.calls.length;

    await utilisateur.upload(
      champFichier(),
      fichierDe("carte-recto.jpg", Math.round(2.4 * MO), "image/jpeg"),
    );

    expect(screen.getByText("carte-recto.jpg – 2,4 Mo")).toBeInTheDocument();
    expect(screen.queryByRole("img", { name: /carte-recto/ })).toBeNull();
    expect(espion).toHaveBeenCalledTimes(appelsAvant);
  });

  it.each([
    ["(aucun)", undefined, "Ajoutez la photo ou le scan du recto de votre carte"],
    [
      "carte.heic",
      fichierDe("carte.heic", 2 * MO, "image/heic"),
      "Le fichier doit être au format JPG, PNG ou PDF",
    ],
    [
      "carte.jpg de 12 Mo",
      fichierDe("carte.jpg", 12 * MO, "image/jpeg"),
      "Le fichier dépasse 10 Mo : choisissez un fichier plus léger",
    ],
    [
      "carte.png de 0 octet",
      fichierDe("carte.png", 0, "image/png"),
      "Le fichier est vide ou illisible : choisissez un autre fichier",
    ],
  ])(
    "refuse localement %s, à l'envoi, avec le message sous le champ",
    async (_cas, choisi, message) => {
      const { utilisateur } = await arriverALEtape2();
      if (choisi) await SANS_ACCEPT.upload(champFichier(), choisi);

      await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

      expect(champFichier()).toHaveAttribute("aria-invalid", "true");
      expect(champFichier()).toHaveAccessibleDescription(new RegExp(message));
      expect(screen.getByRole("alert", { name: "Le formulaire contient 1 erreur" })).toHaveFocus();
      expect(screen.getByRole("link", { name: `${LIBELLE} : ${message}` })).toBeInTheDocument();
    },
  );

  it("préfixe le titre de l'onglet par « Erreur : » tant que le récapitulatif est affiché (#66)", async () => {
    // Envoi retenu : le titre est observé sur l'étape 2, avant la confirmation (US-6.5).
    const depot = new DepotDossierEnMemoire();
    const liberer = depot.retenir();
    const { utilisateur } = await arriverALEtape2(new BackendGatewayEnMemoire(), depot);
    expect(document.title).toMatch(/^Votre carte d'identité – Espace usager/);

    await SANS_ACCEPT.upload(champFichier(), fichierDe("carte.heic", 2 * MO, "image/heic"));
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    expect(document.title).toMatch(/^Erreur : Votre carte d'identité – Espace usager/);

    await utilisateur.upload(champFichier(), fichierDe("carte.jpg", 2 * MO, "image/jpeg"));
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));
    await waitFor(() => {
      expect(document.title).toMatch(/^Votre carte d'identité – Espace usager/);
    });
    liberer();
    await screen.findByRole("heading", { level: 1, name: "Dossier envoyé" });
  });

  it("efface l'erreur dès qu'un fichier conforme remplace le fichier refusé", async () => {
    const { utilisateur } = await arriverALEtape2();
    await SANS_ACCEPT.upload(champFichier(), fichierDe("carte.heic", 2 * MO, "image/heic"));
    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    await utilisateur.upload(champFichier(), fichierDe("carte.jpg", 2 * MO, "image/jpeg"));

    await waitFor(() => {
      expect(champFichier()).not.toHaveAttribute("aria-invalid");
    });
    expect(screen.queryByText("Le fichier doit être au format JPG, PNG ou PDF")).toBeNull();
    expect(screen.getByText("carte.jpg – 2 Mo")).toBeInTheDocument();
  });

  it("garde le récapitulatif « Vos informations » et le lien pour les modifier", async () => {
    await arriverALEtape2();

    expect(screen.getByRole("region", { name: "Vos informations" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Modifier mes informations" })).toBeInTheDocument();
  });

  it("n'a aucune violation axe, page vide puis en erreur", async () => {
    const { utilisateur } = await arriverALEtape2();
    expect(await axe(document.body)).toHaveNoViolations();

    await utilisateur.click(screen.getByRole("button", { name: ENVOYER }));

    expect(await axe(document.body)).toHaveNoViolations();
  });
});
