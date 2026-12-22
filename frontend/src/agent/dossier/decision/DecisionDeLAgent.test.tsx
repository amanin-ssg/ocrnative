import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it, vi } from "vitest";
import { ConsultationDossierEnMemoire } from "../../../shared/adapters/memoire/ConsultationDossierEnMemoire";
import type { DetailDossier } from "../../../shared/dossiers/ConsultationDossier";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_SANS_ECART,
  DETAIL_VALIDE,
} from "../../../test/contrats/consultationDossierContract";
import { renderRoute } from "../../../test/renderRoute";
import { DecisionDeLAgent } from "./DecisionDeLAgent";

const ouvrir = (dossier: DetailDossier) => {
  const vue = renderRoute(`/agent/dossiers/${dossier.numero}`, {
    detail: new ConsultationDossierEnMemoire([dossier]),
  });
  return { ...vue, user: userEvent.setup() };
};

const sectionDecision = () => screen.findByRole("region", { name: /^Décision de l'agent/ });
const groupe = (champ: string) =>
  screen.getByRole("group", { name: `${champ} : valeur à retenir` });
const valider = () => screen.getByRole("button", { name: "Valider le dossier…" });

describe("Décision de l'agent sur les écarts (US-12.4)", () => {
  it("propose un groupe par écart : Prénoms, Lieu de naissance, Numéro du document", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    const section = await sectionDecision();

    expect(
      within(section)
        .getAllByRole("group")
        .map((g) => g.querySelector("legend")?.textContent),
    ).toEqual([
      "Prénoms : valeur à retenir",
      "Lieu de naissance : valeur à retenir",
      "Numéro du document : valeur à retenir",
    ]);
    expect(
      within(groupe("Prénoms"))
        .getAllByRole("radio")
        .map((r) => r.closest(".fr-radio-group")?.textContent),
    ).toEqual([
      "Saisie de l'usager : Marie, Louise",
      "Lecture de la carte : MARIE",
      "Autre valeur (correction)",
    ]);
    expect(
      within(section).getByText("Une confirmation vous sera demandée.", { exact: false }),
    ).toHaveTextContent(
      "Une confirmation vous sera demandée. Un dossier validé n'est plus modifiable.",
    );
  });

  it("ne propose pas la lecture du lieu, non lu, et le dit", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();

    const lieu = groupe("Lieu de naissance");

    expect(within(lieu).getAllByRole("radio")).toHaveLength(2);
    expect(within(lieu).getByText("Lecture de la carte : non lu (illisible)")).toBeInTheDocument();
  });

  it("ne choisit rien par défaut", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);
    const section = await sectionDecision();

    for (const radio of within(section).getAllByRole("radio")) expect(radio).not.toBeChecked();
  });

  it("place la décision après la comparaison et le document dans l'ordre du DOM (#128)", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);
    const section = await sectionDecision();

    const tableau = screen.getByRole("table", { name: /^Comparaison des informations/ });
    const document = screen.getByRole("region", { name: "Document déposé" });

    expect(tableau.compareDocumentPosition(document)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    expect(document.compareDocumentPosition(section)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    expect(section.closest("table")).toBeNull();
  });

  it("récapitule un écart non tranché, focalise le récapitulatif et mène au premier bouton radio", async () => {
    const { user } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();
    await user.click(screen.getByRole("radio", { name: "Lecture de la carte : AB12CD845" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" }));

    await user.click(valider());

    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 1 erreur",
    });
    await waitFor(() => {
      expect(recapitulatif).toHaveFocus();
    });
    const lien = within(recapitulatif).getByRole("link", {
      name: "Prénoms : Choisissez la valeur à retenir pour « Prénoms »",
    });
    await user.click(lien);
    expect(screen.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise" })).toHaveFocus();
  });

  it("lie le message au groupe et préfixe le titre de l'onglet par « Erreur : »", async () => {
    const { user } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();

    await user.click(valider());

    expect(groupe("Prénoms")).toHaveAccessibleDescription(
      "Choisissez la valeur à retenir pour « Prénoms »",
    );
    await waitFor(() => {
      expect(document.title).toBe(
        "Erreur : Dossier OCR-2026-000003 – Espace agent - OcérisationNative",
      );
    });
  });

  it("retire l'erreur d'un groupe dès qu'il est tranché", async () => {
    const { user } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();
    await user.click(valider());

    await user.click(screen.getByRole("radio", { name: "Lecture de la carte : MARIE" }));

    expect(groupe("Prénoms")).not.toHaveAccessibleDescription(/Choisissez/);
  });

  it("ouvre la correction et la contrôle comme la saisie de l'usager", async () => {
    const { user } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();

    await user.click(
      within(groupe("Lieu de naissance")).getByRole("radio", { name: "Autre valeur (correction)" }),
    );
    const correction = within(groupe("Lieu de naissance")).getByRole("textbox", {
      name: /^Valeur corrigée/,
    });
    expect(correction).toHaveAccessibleDescription(
      "Comme sur la carte. Mêmes règles que la saisie de l'usager.",
    );
    await user.type(correction, "Lyon@");
    await user.click(valider());

    const message =
      "Le lieu ne peut contenir que des lettres de l'alphabet latin, chiffres, espaces, traits d'union, apostrophes et parenthèses";
    expect(correction).toHaveAttribute("aria-invalid", "true");
    expect(correction.getAttribute("aria-describedby")).toMatch(/ /);
    expect(correction).toHaveAccessibleDescription(
      `Comme sur la carte. Mêmes règles que la saisie de l'usager. ${message}`,
    );
    const lien = within(await screen.findByRole("alert")).getByRole("link", {
      name: `Lieu de naissance : ${message}`,
    });
    await user.click(lien);
    expect(correction).toHaveFocus();
  });

  it("garde le focus sur le bouton radio quand la correction se referme", async () => {
    const { user } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();
    const lieu = groupe("Lieu de naissance");
    await user.click(within(lieu).getByRole("radio", { name: "Autre valeur (correction)" }));

    const saisie = within(lieu).getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" });
    await user.click(saisie);

    expect(within(lieu).queryByRole("textbox")).toBeNull();
    expect(saisie).toHaveFocus();
  });

  it("signale sous son groupe une lecture retenue qui enfreint les règles de la saisie", async () => {
    const dossier: DetailDossier = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "prenoms" ? { ...l, valeurLue: "MARIE@" } : l,
      ),
    };
    const { user } = ouvrir(dossier);
    await sectionDecision();
    await user.click(screen.getByRole("radio", { name: "Lecture de la carte : MARIE@" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : AB12CD345" }));
    await user.click(valider());

    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 1 erreur",
    });
    expect(groupe("Prénoms")).toHaveAccessibleDescription(
      "Les prénoms ne peuvent contenir que des lettres de l'alphabet latin, espaces, virgules, traits d'union et apostrophes",
    );
    expect(recapitulatif).toBeInTheDocument();
  });

  it("ajoute un groupe pour une erreur sur un champ sans écart (E2)", async () => {
    const dossier: DetailDossier = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "dateDeNaissance" ? { ...l, valeurSaisie: "01/01/2035" } : l,
      ),
    };
    const { user } = ouvrir(dossier);
    await sectionDecision();
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : AB12CD345" }));

    await user.click(valider());

    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 2 erreurs",
    });
    const expiration = groupe("Date d'expiration");
    expect(
      within(expiration).getByRole("radio", { name: "Saisie de l'usager : 03/05/2033" }),
    ).toBeChecked();
    expect(expiration).toHaveAccessibleDescription(
      "La date d'expiration doit être après la date de naissance",
    );
    await user.click(
      within(recapitulatif).getByRole("link", {
        name: "Date d'expiration : La date d'expiration doit être après la date de naissance",
      }),
    );
    expect(within(expiration).getByRole("radio", { name: /^Saisie de l'usager/ })).toHaveFocus();
  });

  it("n'offre pas « Lecture de la carte » sur un champ conforme ouvert pour une erreur (#144)", async () => {
    const dossier: DetailDossier = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "dateDeNaissance" ? { ...l, valeurSaisie: "01/01/2035" } : l,
      ),
    };
    const { user } = ouvrir(dossier);
    await sectionDecision();

    await user.click(valider());

    await screen.findByRole("alert");
    expect(
      within(groupe("Date d'expiration"))
        .getAllByRole("radio")
        .map((r) => r.closest(".fr-radio-group")?.textContent),
    ).toEqual(["Saisie de l'usager : 03/05/2033", "Autre valeur (correction)"]);
  });

  it("carte expirée au dépôt, expiration conforme : erreur sans correction proposée (#144)", async () => {
    const dossier: DetailDossier = {
      ...DETAIL_AVEC_ECARTS,
      champs: DETAIL_AVEC_ECARTS.champs.map((l) =>
        l.champ === "dateExpiration"
          ? { ...l, valeurSaisie: "01/01/2026", valeurLue: "01 01 2026" }
          : l,
      ),
    };
    const { user } = ouvrir(dossier);
    const section = await sectionDecision();
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Lyon (69)" }));
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : AB12CD345" }));

    await user.click(valider());

    const message =
      "La carte était expirée au dépôt : la date d'expiration doit être celle du dépôt ou plus tard";
    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 1 erreur",
    });
    expect(
      within(section).queryByRole("group", { name: "Date d'expiration : valeur à retenir" }),
    ).toBeNull();
    const erreur = within(section).getByText(/^Date d'expiration : la carte et la saisie/);
    expect(erreur).toHaveTextContent(
      `Date d'expiration : la carte et la saisie concordent sur le 01/01/2026. ${message}. Ce dossier ne peut pas être validé.`,
    );
    await user.click(
      within(recapitulatif).getByRole("link", { name: `Date d'expiration : ${message}` }),
    );
    expect(erreur).toHaveFocus();
    expect(await axe(section)).toHaveNoViolations();
  });

  it("met à jour l'erreur croisée de l'expiration dès que la naissance est corrigée (E2)", async () => {
    const { user } = ouvrir(DETAIL_EN_ECHEC);
    await sectionDecision();
    await user.click(screen.getByRole("checkbox", { name: /^J'ai contrôlé/ }));
    const naissance = groupe("Date de naissance");
    await user.click(within(naissance).getByRole("radio", { name: "Autre valeur (correction)" }));
    await user.type(within(naissance).getByRole("textbox", { name: "Jour" }), "1");
    await user.type(within(naissance).getByRole("textbox", { name: "Mois" }), "1");
    await user.type(within(naissance).getByRole("textbox", { name: "Année" }), "2034");
    await user.click(valider());
    expect(groupe("Date d'expiration")).toHaveAccessibleDescription(
      "La date d'expiration doit être après la date de naissance",
    );

    await user.clear(within(naissance).getByRole("textbox", { name: "Année" }));
    await user.type(within(naissance).getByRole("textbox", { name: "Année" }), "1990");

    expect(groupe("Date d'expiration")).not.toHaveAccessibleDescription(/après la date/);
  });

  it("ne présente aucune violation d'accessibilité, avec ou sans erreurs", async () => {
    const { user, container } = ouvrir(DETAIL_AVEC_ECARTS);
    await sectionDecision();
    expect(await axe(container)).toHaveNoViolations();

    await user.click(
      within(groupe("Lieu de naissance")).getByRole("radio", { name: "Autre valeur (correction)" }),
    );
    await user.click(valider());
    await screen.findByRole("alert");

    expect(await axe(container)).toHaveNoViolations();
  });
});

describe("Décision de l'agent : contrôle manuel après un échec (US-12.4)", () => {
  it("propose les 6 champs préchoisis sur la saisie, avec une correction possible", async () => {
    ouvrir(DETAIL_EN_ECHEC);

    const section = await sectionDecision();

    expect(within(section).getByRole("heading", { level: 2 })).toHaveTextContent(
      "Décision de l'agent : contrôle manuel",
    );
    expect(within(section).getAllByRole("group", { name: /: valeur à retenir$/ })).toHaveLength(6);
    expect(screen.getByRole("radio", { name: "Saisie de l'usager : Dupont" })).toBeChecked();
    expect(within(groupe("Nom de naissance")).getAllByRole("radio")).toHaveLength(2);
    expect(
      screen.getByRole("checkbox", { name: /^J'ai contrôlé ces informations/ }),
    ).not.toBeChecked();
  });

  it("lie une erreur à la case quand elle n'est pas cochée", async () => {
    const { user } = ouvrir(DETAIL_EN_ECHEC);
    await sectionDecision();

    await user.click(valider());

    const message =
      "Cochez la case pour confirmer que vous avez contrôlé ces informations sur le document déposé";
    const recapitulatif = await screen.findByRole("alert");
    const caseACocher = screen.getByRole("checkbox", { name: /^J'ai contrôlé ces informations/ });
    expect(caseACocher).toHaveAccessibleDescription(message);
    await user.click(
      within(recapitulatif).getByRole("link", { name: `Contrôle manuel : ${message}` }),
    );
    expect(caseACocher).toHaveFocus();
  });

  it("corrige une date en trois champs Jour, Mois, Année", async () => {
    const { user } = ouvrir(DETAIL_EN_ECHEC);
    await sectionDecision();
    const expiration = groupe("Date d'expiration");

    await user.click(within(expiration).getByRole("radio", { name: "Autre valeur (correction)" }));

    const date = within(expiration).getByRole("group", { name: /^Valeur corrigée/ });
    expect(
      within(date)
        .getAllByRole("textbox")
        .map((c) => c.getAttribute("id")),
    ).toEqual(["dateExpiration-jour", "dateExpiration-mois", "dateExpiration-annee"]);
  });
});

describe("Décision de l'agent : cas sans décision ni écart (US-12.4)", () => {
  it.each([
    ["en attente de lecture", DETAIL_EN_ATTENTE],
    ["déjà validé", DETAIL_VALIDE],
  ])("n'en propose aucune pour un dossier %s", async (_cas, dossier) => {
    ouvrir(dossier);

    await screen.findByRole("heading", { level: 1, name: `Dossier ${dossier.numero}` });
    await screen.findByRole("region", { name: "Document déposé" });

    expect(screen.queryByRole("region", { name: /^Décision de l'agent/ })).toBeNull();
    expect(screen.queryByRole("button", { name: "Valider le dossier…" })).toBeNull();
  });

  it("permet de valider directement un dossier sans écart", async () => {
    ouvrir(DETAIL_SANS_ECART);

    const section = await sectionDecision();

    expect(within(section).queryAllByRole("group")).toEqual([]);
    expect(
      within(section).getByRole("button", { name: "Valider le dossier…" }),
    ).toBeInTheDocument();
  });
});

describe("Décision de l'agent : composant (US-12.4)", () => {
  it("transmet la décision sans erreur, pour la confirmation (US-12.5)", async () => {
    const user = userEvent.setup();
    const demanderConfirmation = vi.fn();
    render(
      <DecisionDeLAgent
        dossier={DETAIL_AVEC_ECARTS}
        demanderConfirmation={demanderConfirmation}
        signalerErreurs={() => undefined}
      />,
    );
    await user.click(screen.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise" }));
    await user.click(
      within(groupe("Lieu de naissance")).getByRole("radio", { name: "Autre valeur (correction)" }),
    );
    await user.type(screen.getByRole("textbox", { name: /^Valeur corrigée/ }), "Lyon 3e (69)");
    await user.click(screen.getByRole("radio", { name: "Lecture de la carte : AB12CD845" }));

    await user.click(valider());

    expect(screen.queryByRole("alert")).toBeNull();
    expect(demanderConfirmation).toHaveBeenCalledWith({
      choix: { prenoms: "SAISIE", lieuDeNaissance: "CORRECTION", numeroDocument: "LECTURE" },
      corrections: { lieuDeNaissance: "Lyon 3e (69)" },
      controleAtteste: false,
    });
  });

  it("affiche les erreurs 400 du backend comme les erreurs locales, focus compris", async () => {
    const signalerErreurs = vi.fn();
    render(
      <DecisionDeLAgent
        dossier={DETAIL_AVEC_ECARTS}
        demanderConfirmation={() => undefined}
        signalerErreurs={signalerErreurs}
        erreursDuServeur={{
          soumission: 1,
          erreurs: { lieuDeNaissance: "LECTURE_INDISPONIBLE", dateExpiration: "DOCUMENT_EXPIRE" },
        }}
      />,
    );

    const recapitulatif = await screen.findByRole("alert", {
      name: "La décision contient 2 erreurs",
    });

    await waitFor(() => {
      expect(recapitulatif).toHaveFocus();
    });
    // Erreur du serveur sur un champ sans écart : son groupe s'ouvre, saisie préchoisie.
    expect(groupe("Date d'expiration")).toHaveAccessibleDescription(
      "La carte était expirée au dépôt : la date d'expiration doit être celle du dépôt ou plus tard",
    );
    expect(groupe("Lieu de naissance")).toHaveAccessibleDescription(
      "Rien n'a été lu sur la carte pour « Lieu de naissance » : choisissez une autre valeur",
    );
    expect(signalerErreurs).toHaveBeenLastCalledWith(true);
  });
});
