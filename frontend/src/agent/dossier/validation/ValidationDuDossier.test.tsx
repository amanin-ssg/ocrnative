import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { ConsultationDossierEnMemoire } from "../../../shared/adapters/memoire/ConsultationDossierEnMemoire";
import { ValidationDossierEnMemoire } from "../../../shared/adapters/memoire/ValidationDossierEnMemoire";
import type { DetailDossier } from "../../../shared/dossiers/ConsultationDossier";
import type {
  ResultatValidation,
  ValidationDossier,
} from "../../../shared/dossiers/ValidationDossier";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ECHEC,
  DETAIL_VALIDE,
  DETAIL_VALIDE_APRES_ECHEC,
} from "../../../test/contrats/consultationDossierContract";
import {
  DEMANDE_ECARTS,
  DETAIL_ECARTS_VALIDE,
} from "../../../test/contrats/validationDossierContract";
import { renderRoute } from "../../../test/renderRoute";

function ouvrir(
  dossier: DetailDossier = DETAIL_AVEC_ECARTS,
  { validation }: { validation?: ValidationDossier } = {},
) {
  const detail = new ConsultationDossierEnMemoire([dossier]);
  const faux = new ValidationDossierEnMemoire(detail);
  const vue = renderRoute(`/agent/dossiers/${dossier.numero}`, {
    detail,
    validation: validation ?? faux,
  });
  return { ...vue, user: userEvent.setup(), detail, validation: faux };
}

const boutonValider = () => screen.getByRole("button", { name: "Valider le dossier…" });
const fenetre = () => screen.getByRole("dialog", { name: /^Valider le dossier OCR-/ });

/** Décision complète du scénario de démo : prénoms saisis, lieu corrigé, numéro lu. */
async function trancherLesEcarts(user: ReturnType<typeof userEvent.setup>) {
  await screen.findByRole("region", { name: /^Décision de l'agent/ });
  await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise" }));
  const lieu = screen.getByRole("group", { name: "Lieu de naissance : valeur à retenir" });
  await user.click(within(lieu).getByRole("radio", { name: "Autre valeur (correction)" }));
  await user.type(within(lieu).getByRole("textbox", { name: /^Valeur corrigée/ }), "Lyon 3e (69)");
  await user.click(screen.getByRole("radio", { name: "Lecture de la carte : AB12CD845" }));
}

async function confirmer(user: ReturnType<typeof userEvent.setup>) {
  await trancherLesEcarts(user);
  await user.click(boutonValider());
  await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));
}

describe("Confirmation de la validation (US-12.5)", () => {
  it("liste chaque valeur retenue et son origine, titre focalisé", async () => {
    const { user } = ouvrir();
    await trancherLesEcarts(user);

    await user.click(boutonValider());

    const dialogue = fenetre();
    expect(dialogue).toHaveAccessibleName("Valider le dossier OCR-2026-000003 ?");
    await waitFor(() => {
      expect(within(dialogue).getByRole("heading", { level: 1 })).toHaveFocus();
    });
    expect(
      within(dialogue)
        .getAllByRole("listitem")
        .map((item) => item.textContent),
    ).toEqual([
      "Nom de naissanceDupont · Saisie (conforme)",
      "PrénomsMarie, Louise · Saisie de l'usager",
      "Date de naissance14/07/1990 · Saisie (conforme)",
      "Lieu de naissanceLyon 3e (69) · Correction de l'agent",
      "Numéro du documentAB12CD845 · Lecture de la carte",
      "Date d'expiration03/05/2033 · Saisie (conforme)",
    ]);
    expect(dialogue).toHaveTextContent("Un dossier validé n'est plus modifiable.");
  });

  it.each([
    ["« Revenir à la décision »", "clic"],
    ["Échap", "Escape"],
  ])(
    "referme la fenêtre avec %s : choix intacts, focus sur « Valider le dossier… »",
    async (_cas, geste) => {
      const { user, validation } = ouvrir();
      await trancherLesEcarts(user);
      await user.click(boutonValider());

      if (geste === "clic")
        await user.click(screen.getByRole("button", { name: "Revenir à la décision" }));
      else await user.keyboard("{Escape}");

      expect(screen.queryByRole("dialog")).toBeNull();
      await waitFor(() => {
        expect(boutonValider()).toHaveFocus();
      });
      expect(screen.getByRole("textbox", { name: /^Valeur corrigée/ })).toHaveValue("Lyon 3e (69)");
      expect(screen.getByRole("radio", { name: "Lecture de la carte : AB12CD845" })).toBeChecked();
      expect(validation.demandes).toEqual([]);
    },
  );

  it("ne présente aucune violation d'accessibilité", async () => {
    const { user, container } = ouvrir();
    await trancherLesEcarts(user);
    await user.click(boutonValider());

    expect(await axe(container)).toHaveNoViolations();
  });
});

describe("Envoi de la validation (US-12.5)", () => {
  it("valide : alerte focalisée, badge « Validé », lecture seule sans bouton radio", async () => {
    const { user, validation } = ouvrir();

    await confirmer(user);

    const alerte = await screen.findByText("Dossier validé le 22/12/2026");
    await waitFor(() => {
      expect(alerte.closest(".fr-alert")).toHaveFocus();
    });
    expect(alerte.closest(".fr-alert")).toHaveTextContent(
      "1 correction, 1 valeur lue retenue. Le dossier est désormais en lecture seule.",
    );
    expect(screen.getByText("Validé")).toHaveClass("fr-badge");
    expect(screen.queryAllByRole("radio")).toEqual([]);
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(screen.queryByRole("button", { name: "Valider le dossier…" })).toBeNull();
    expect(screen.getByRole("table", { name: /^Valeurs retenues/ })).toBeInTheDocument();
    expect(validation.demandes).toEqual([{ numero: "OCR-2026-000003", demande: DEMANDE_ECARTS }]);
  });

  it("envoie les 6 champs et la case après un contrôle manuel", async () => {
    const { user, validation } = ouvrir(DETAIL_EN_ECHEC);
    await screen.findByRole("region", { name: /^Décision de l'agent/ });
    await user.click(screen.getByRole("checkbox", { name: /^J'ai contrôlé/ }));

    await user.click(boutonValider());
    await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));

    await screen.findByText(/^Dossier validé le/);
    const envoi = validation.demandes[0]?.demande;
    expect(envoi?.controleManuelAtteste).toBe(true);
    expect(envoi?.champs.map((c) => `${c.champ}:${c.retenue}`)).toEqual([
      "nomDeNaissance:SAISIE",
      "prenoms:SAISIE",
      "dateDeNaissance:SAISIE",
      "lieuDeNaissance:SAISIE",
      "numeroDocument:SAISIE",
      "dateExpiration:SAISIE",
    ]);
  });

  it("annonce « Validation en cours… » et désactive la confirmation pendant l'envoi", async () => {
    let terminer: (resultat: ResultatValidation) => void = () => undefined;
    const lente: ValidationDossier = {
      valider: () =>
        new Promise((resoudre) => {
          terminer = resoudre;
        }),
    };
    const { user } = ouvrir(DETAIL_AVEC_ECARTS, { validation: lente });
    await trancherLesEcarts(user);
    await user.click(boutonValider());

    await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));

    expect(await within(fenetre()).findByText("Validation en cours…")).toHaveAttribute(
      "role",
      "status",
    );
    expect(
      within(fenetre()).getByRole("button", { name: "Confirmer la validation" }),
    ).toBeDisabled();
    terminer({ issue: "panne" });
    await screen.findByText(/n'a pas pu être enregistrée/);
  });

  it("garde la décision après une panne, focalise l'alerte et permet de réessayer", async () => {
    const { user, validation } = ouvrir();
    validation.repondre({ issue: "panne" });

    await confirmer(user);

    const titre = await screen.findByText("La validation n'a pas pu être enregistrée.");
    const alerte = titre.closest(".fr-alert");
    expect(alerte).toHaveTextContent("Votre décision est conservée : réessayez.");
    await waitFor(() => {
      expect(alerte).toHaveFocus();
    });
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(screen.getByRole("textbox", { name: /^Valeur corrigée/ })).toHaveValue("Lyon 3e (69)");

    validation.retablir();
    await user.click(boutonValider());
    await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));

    expect(await screen.findByText("Dossier validé le 22/12/2026")).toBeInTheDocument();
    expect(screen.queryByText("La validation n'a pas pu être enregistrée.")).toBeNull();
  });

  it("affiche les erreurs 400 comme celles de la décision", async () => {
    const { user, validation } = ouvrir();
    validation.repondre({
      issue: "refusee",
      erreurs: [{ champ: "lieuDeNaissance", code: "CARACTERES_INTERDITS" }],
    });

    await confirmer(user);

    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 1 erreur",
    });
    await waitFor(() => {
      expect(recapitulatif).toHaveFocus();
    });
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(screen.getByRole("textbox", { name: /^Valeur corrigée/ })).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  it("affiche CHOIX_INATTENDU (#144) sous le groupe, même pendant une correction", async () => {
    const { user, validation } = ouvrir();
    validation.repondre({
      issue: "refusee",
      erreurs: [{ champ: "lieuDeNaissance", code: "CHOIX_INATTENDU" }],
    });

    await confirmer(user);

    const message = "« Lieu de naissance » est conforme à la carte : retenez la saisie de l'usager";
    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 1 erreur",
    });
    const lieu = screen.getByRole("group", { name: "Lieu de naissance : valeur à retenir" });
    expect(lieu).toHaveAccessibleDescription(message);
    expect(within(lieu).getByRole("textbox", { name: /^Valeur corrigée/ })).not.toHaveAttribute(
      "aria-invalid",
    );
    await user.click(
      within(recapitulatif).getByRole("link", { name: `Lieu de naissance : ${message}` }),
    );
    expect(
      within(lieu).getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" }),
    ).toHaveFocus();
  });

  it("traite un 400 inconnu du front comme une panne", async () => {
    const { user, validation } = ouvrir();
    validation.repondre({ issue: "refusee", erreurs: [{ champ: "prenoms", code: "AUTRE" }] });

    await confirmer(user);

    expect(
      await screen.findByText("La validation n'a pas pu être enregistrée."),
    ).toBeInTheDocument();
  });

  it("dossier déjà validé dans un autre onglet : alerte et valeurs retenues rechargées", async () => {
    const { user, detail } = ouvrir();
    await trancherLesEcarts(user);
    detail.ajouter(DETAIL_ECARTS_VALIDE);
    await user.click(boutonValider());

    await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));

    const titre = await screen.findByText("Ce dossier a déjà été validé");
    await waitFor(() => {
      expect(titre.closest(".fr-alert")).toHaveFocus();
    });
    expect(await screen.findByRole("table", { name: /^Valeurs retenues/ })).toBeInTheDocument();
    expect(screen.queryAllByRole("radio")).toEqual([]);
  });

  it("dossier devenu non validable : alerte et détail rechargé", async () => {
    const { user, validation, detail } = ouvrir();
    validation.repondre({ issue: "nonValidable" });
    const consultations = detail.consultations.length;

    await confirmer(user);

    const titre = await screen.findByText("Ce dossier ne peut pas être validé");
    await waitFor(() => {
      expect(titre.closest(".fr-alert")).toHaveFocus();
    });
    await waitFor(() => {
      expect(detail.consultations.length).toBeGreaterThan(consultations);
    });
  });

  it("dossier inconnu : « Dossier introuvable »", async () => {
    const { user, validation, detail } = ouvrir();
    validation.repondre({ issue: "inconnu" });
    await trancherLesEcarts(user);
    detail.retirer(DETAIL_AVEC_ECARTS.numero);
    await user.click(boutonValider());

    await user.click(within(fenetre()).getByRole("button", { name: "Confirmer la validation" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Dossier introuvable" }),
    ).toBeInTheDocument();
  });
});

describe("Dossier validé en lecture seule (US-12.5)", () => {
  it("ouvert directement : valeurs retenues et origine, sans alerte ni formulaire", async () => {
    ouvrir(DETAIL_VALIDE);

    const tableau = await screen.findByRole("table", { name: /^Valeurs retenues/ });

    expect(
      within(tableau)
        .getAllByRole("columnheader")
        .map((c) => c.textContent),
    ).toEqual(["Champ", "Saisie de l'usager", "Lu sur la carte", "Comparaison", "Valeur retenue"]);
    const lieu = within(tableau)
      .getByRole("rowheader", { name: "Lieu de naissance" })
      .closest("tr");
    expect(lieu).toHaveTextContent("Lyon 3e (69)Correction de l'agent");
    const numero = within(tableau)
      .getByRole("rowheader", { name: "Numéro du document" })
      .closest("tr");
    expect(numero).toHaveTextContent("AB12CD845Lecture de la carte");
    const nom = within(tableau).getByRole("rowheader", { name: "Nom de naissance" }).closest("tr");
    expect(nom).toHaveTextContent("DupontSaisie (conforme)");
    expect(screen.queryByText(/^Dossier validé le/)).toBeNull();
    expect(screen.queryByRole("button", { name: "Valider le dossier…" })).toBeNull();
    expect(screen.queryByRole("table", { name: /^Comparaison des informations/ })).toBeNull();
  });

  it("validé après un échec : saisie et valeur retenue, sans colonne de lecture", async () => {
    ouvrir(DETAIL_VALIDE_APRES_ECHEC);

    const tableau = await screen.findByRole("table", { name: /^Valeurs retenues/ });

    expect(
      within(tableau)
        .getAllByRole("columnheader")
        .map((c) => c.textContent),
    ).toEqual(["Champ", "Saisie de l'usager", "Valeur retenue"]);
    for (const ligne of within(tableau).getAllByRole("row").slice(1)) {
      expect(ligne).toHaveTextContent(/Saisie de l'usager$/);
    }
  });

  it("ne présente aucune violation d'accessibilité", async () => {
    const { container } = ouvrir(DETAIL_VALIDE);
    await screen.findByRole("table", { name: /^Valeurs retenues/ });

    expect(await axe(container)).toHaveNoViolations();
  });
});
