import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { describe, expect, it } from "vitest";
import { ConsultationDossierEnMemoire } from "../../shared/adapters/memoire/ConsultationDossierEnMemoire";
import type { DetailDossier } from "../../shared/dossiers/ConsultationDossier";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_SANS_ECART,
  DETAIL_VALIDE,
  DETAIL_VALIDE_APRES_ECHEC,
} from "../../test/contrats/consultationDossierContract";
import { renderRoute } from "../../test/renderRoute";

const titreDuDossier = (numero: string) =>
  screen.findByRole("heading", { level: 1, name: `Dossier ${numero}` });

const ouvrir = (dossier: DetailDossier, detail = new ConsultationDossierEnMemoire([dossier])) => {
  renderRoute(`/agent/dossiers/${dossier.numero}`, { detail });
  return detail;
};

async function tableauDeComparaison() {
  return screen.findByRole("table", { name: /^Comparaison des informations/ });
}

function ligne(tableau: HTMLElement, libelle: string) {
  const entete = within(tableau).getByRole("rowheader", { name: libelle });
  const ligneTrouvee = entete.closest("tr");
  if (ligneTrouvee === null) throw new Error(`Ligne ${libelle} absente`);
  return ligneTrouvee;
}

const cellules = (l: HTMLElement) =>
  within(l)
    .getAllByRole("cell")
    .map((c) => c.textContent);

describe("Détail d'un dossier : comparaison champ par champ (US-11.4)", () => {
  it("annonce « 3 champs en erreur sur 6 » et détaille chaque écart", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    const tableau = await tableauDeComparaison();

    expect(screen.getByText("3 champs en erreur sur 6")).toBeInTheDocument();
    expect(
      within(tableau)
        .getAllByRole("columnheader")
        .map((c) => c.textContent),
    ).toEqual(["Champ", "Saisie de l'usager", "Lu sur la carte", "Résultat"]);
    expect(cellules(ligne(tableau, "Prénoms"))).toEqual([
      "Marie, Louise",
      "MARIE",
      "Écartvaleurs différentes",
    ]);
    expect(cellules(ligne(tableau, "Lieu de naissance"))).toEqual([
      "Lyon (69)",
      "Non lu",
      "Écartillisible sur la carte",
    ]);
    expect(cellules(ligne(tableau, "Nom de naissance"))).toEqual(["Dupont", "DUPONT", "Conforme"]);
  });

  it("présente les 6 champs dans l'ordre du formulaire", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    const tableau = await tableauDeComparaison();

    expect(
      within(tableau)
        .getAllByRole("rowheader")
        .map((c) => c.textContent),
    ).toEqual([
      "Nom de naissance",
      "Prénoms",
      "Date de naissance",
      "Lieu de naissance",
      "Numéro du document",
      "Date d'expiration",
    ]);
  });

  it("signale un écart autrement que par la couleur : icône, mot, motif, champ en gras", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    const tableau = await tableauDeComparaison();
    const ecart = ligne(tableau, "Numéro du document");
    const conforme = ligne(tableau, "Date d'expiration");

    expect(within(ecart).getByRole("rowheader")).toHaveClass("fr-text--bold");
    expect(within(conforme).getByRole("rowheader")).not.toHaveClass("fr-text--bold");
    expect(ecart.querySelector(".fr-icon-error-fill")).toHaveAttribute("aria-hidden", "true");
    expect(conforme.querySelector(".fr-icon-checkbox-circle-fill")).toHaveAttribute(
      "aria-hidden",
      "true",
    );
  });

  it.each<[DetailDossier["champs"][number]["motif"], string]>([
    ["VALEURS_DIFFERENTES", "valeurs différentes"],
    ["NON_LU_ABSENT", "absent de la carte"],
    ["NON_LU_ILLISIBLE", "illisible sur la carte"],
    ["DATE_NON_INTERPRETABLE", "date lue non interprétable"],
  ])("explique le motif %s par « %s »", async (motif, texte) => {
    const nonLu = motif === "NON_LU_ABSENT" || motif === "NON_LU_ILLISIBLE";
    ouvrir({
      ...DETAIL_SANS_ECART,
      champsEnErreur: 1,
      champs: DETAIL_SANS_ECART.champs.map((c) =>
        c.champ === "dateExpiration"
          ? { ...c, verdict: "EN_ERREUR", motif, valeurLue: nonLu ? null : "31 02 2033" }
          : c,
      ),
    });

    const tableau = await tableauDeComparaison();

    expect(within(ligne(tableau, "Date d'expiration")).getByText(texte)).toBeInTheDocument();
    expect(screen.getByText("1 champ en erreur sur 6")).toBeInTheDocument();
  });

  it("annonce « 0 champ en erreur sur 6 » quand tout concorde", async () => {
    ouvrir(DETAIL_SANS_ECART);

    const tableau = await tableauDeComparaison();

    expect(screen.getByText("0 champ en erreur sur 6")).toBeInTheDocument();
    expect(within(tableau).getAllByText("Conforme")).toHaveLength(6);
    expect(within(tableau).queryByText("Écart")).toBeNull();
  });

  it("présente le statut, la date de dépôt et le nom d'usage déclaré, non comparé", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    await tableauDeComparaison();

    expect(screen.getByText("Lecture terminée")).toBeInTheDocument();
    expect(screen.getByText("Déposé le 19/12/2026")).toBeInTheDocument();
    expect(screen.getByText(/Nom d'usage déclaré :/)).toHaveTextContent(
      "Nom d'usage déclaré : Martin (non comparé : il ne figure pas toujours sur la carte).",
    );
  });

  it("n'affiche pas de nom d'usage quand l'usager n'en a pas saisi", async () => {
    ouvrir(DETAIL_SANS_ECART);

    await tableauDeComparaison();

    expect(screen.queryByText(/Nom d'usage déclaré/)).toBeNull();
  });

  it("focalise le titre du dossier et nomme l'onglet d'après lui", async () => {
    ouvrir(DETAIL_AVEC_ECARTS);

    const titre = await titreDuDossier("OCR-2026-000003");
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
    await tableauDeComparaison();
    expect(screen.getByRole("heading", { level: 1 })).toHaveFocus();
    await waitFor(() =>
      expect(document.title).toBe("Dossier OCR-2026-000003 – Espace agent - OcérisationNative"),
    );
  });

  describe("sans comparaison", () => {
    it("annonce une lecture en attente, propose « Actualiser » et montre les seules saisies", async () => {
      ouvrir(DETAIL_EN_ATTENTE);

      const information = await screen.findByText("Lecture en attente");

      expect(information.closest("[role=status]")).toHaveTextContent(
        "La comparaison s'affichera à la fin de la lecture automatique.",
      );
      const saisies = screen.getByRole("table", { name: "Informations saisies par l'usager" });
      expect(
        within(saisies)
          .getAllByRole("columnheader")
          .map((c) => c.textContent),
      ).toEqual(["Champ", "Saisie de l'usager"]);
      expect(cellules(ligne(saisies, "Prénoms"))).toEqual(["Hélène, Louise"]);
      expect(screen.queryByText(/champs? en erreur sur 6/)).toBeNull();
      expect(screen.getByRole("button", { name: "Actualiser" })).toBeInTheDocument();
    });

    it.each<[DetailDossier["statut"], string]>([
      ["OCR_EN_COURS", "Lecture en cours"],
      ["OCR_TERMINE", "Comparaison en préparation"],
    ])("adapte l'information au statut %s : « %s »", async (statut, titre) => {
      ouvrir({ ...DETAIL_EN_ATTENTE, statut });

      expect(await screen.findByText(titre, { selector: ".fr-alert__title" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Actualiser" })).toBeInTheDocument();
    });

    it("montre la comparaison après « Actualiser » une fois la lecture finie", async () => {
      const user = userEvent.setup();
      const detail = ouvrir(DETAIL_EN_ATTENTE);
      await screen.findByText("Lecture en attente");

      detail.ajouter({ ...DETAIL_SANS_ECART, numero: DETAIL_EN_ATTENTE.numero });
      await user.click(screen.getByRole("button", { name: "Actualiser" }));

      expect(await tableauDeComparaison()).toBeInTheDocument();
      expect(screen.getByText("0 champ en erreur sur 6")).toBeInTheDocument();
    });

    it("replace le focus sur le titre quand « Actualiser » disparaît (#126)", async () => {
      const user = userEvent.setup();
      const detail = ouvrir(DETAIL_EN_ATTENTE);
      await screen.findByText("Lecture en attente");

      detail.ajouter({ ...DETAIL_SANS_ECART, numero: DETAIL_EN_ATTENTE.numero });
      await user.click(screen.getByRole("button", { name: "Actualiser" }));
      await tableauDeComparaison();

      await waitFor(() => {
        expect(screen.getByRole("heading", { level: 1 })).toHaveFocus();
      });
    });

    it("laisse le focus sur « Actualiser » tant que la lecture n'est pas finie", async () => {
      const user = userEvent.setup();
      const detail = ouvrir(DETAIL_EN_ATTENTE);
      await screen.findByText("Lecture en attente");

      await user.click(screen.getByRole("button", { name: "Actualiser" }));

      await waitFor(() => {
        expect(detail.consultations).toHaveLength(2);
      });
      expect(screen.getByRole("button", { name: "Actualiser" })).toHaveFocus();
    });

    it("explique l'échec de lecture, invite au contrôle à la main, sans colonne de lecture", async () => {
      ouvrir(DETAIL_EN_ECHEC);

      const alerte = await screen.findByText(
        "Lecture automatique impossible : document non reconnu",
      );

      expect(alerte.closest(".fr-alert")).toHaveTextContent(
        "Aucune comparaison n'a été faite. Comparez vous-même le document aux informations saisies.",
      );
      expect(screen.getByText("Cause : document non reconnu")).toBeInTheDocument();
      const saisies = screen.getByRole("table", { name: "Informations saisies par l'usager" });
      expect(within(saisies).queryByRole("columnheader", { name: "Lu sur la carte" })).toBeNull();
      expect(screen.queryByRole("button", { name: "Actualiser" })).toBeNull();
    });
  });

  describe("dossier validé (#137, avant la lecture seule)", () => {
    it("affiche le badge « Validé » et garde la comparaison et ses écarts", async () => {
      ouvrir(DETAIL_VALIDE);

      await tableauDeComparaison();

      expect(screen.getByText("Validé")).toHaveClass("fr-badge");
      expect(screen.getByText("3 champs en erreur sur 6")).toBeInTheDocument();
    });

    it("après un échec : garde la cause, sans alerte de lecture ni « Actualiser »", async () => {
      ouvrir(DETAIL_VALIDE_APRES_ECHEC);

      await screen.findByRole("table", { name: "Informations saisies par l'usager" });

      expect(screen.getByText("Validé")).toHaveClass("fr-badge");
      expect(screen.getByText("Cause : document non reconnu")).toBeInTheDocument();
      expect(screen.queryByText(/Lecture automatique impossible|Lecture en attente/)).toBeNull();
      expect(screen.queryByRole("button", { name: "Actualiser" })).toBeNull();
      expect(
        await screen.findByRole("img", {
          name: `Document déposé pour le dossier ${DETAIL_VALIDE_APRES_ECHEC.numero}`,
        }),
      ).toBeInTheDocument();
    });
  });

  it("annonce un dossier introuvable, titre focalisé, avec un lien de retour", async () => {
    renderRoute("/agent/dossiers/OCR-2026-000999");

    const titre = await screen.findByRole("heading", { level: 1, name: "Dossier introuvable" });

    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
    expect(
      screen.getByText("Aucun dossier ne porte le numéro OCR-2026-000999."),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Retour à la liste des dossiers" })).toHaveAttribute(
      "href",
      "/agent",
    );
    await waitFor(() =>
      expect(document.title).toBe("Dossier introuvable – Espace agent - OcérisationNative"),
    );
  });

  it("annonce une panne avec « Réessayer », puis affiche le dossier", async () => {
    const user = userEvent.setup();
    const detail = new ConsultationDossierEnMemoire([DETAIL_AVEC_ECARTS]);
    detail.tomberEnPanne();
    ouvrir(DETAIL_AVEC_ECARTS, detail);

    const alerte = await screen.findByRole("alert");

    expect(
      within(alerte).getByRole("heading", { name: "Le dossier n'a pas pu être chargé" }),
    ).toBeInTheDocument();
    expect(await titreDuDossier("OCR-2026-000003")).toBeInTheDocument();
    await waitFor(() =>
      expect(document.title).toBe(
        "Erreur : Dossier OCR-2026-000003 – Espace agent - OcérisationNative",
      ),
    );

    detail.retablir();
    await user.click(within(alerte).getByRole("button", { name: "Réessayer" }));

    expect(await tableauDeComparaison()).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
    // « Réessayer » a disparu : le focus revient au titre, pas sur la page (#126).
    await waitFor(() => {
      expect(screen.getByRole("heading", { level: 1 })).toHaveFocus();
    });
  });

  it.each([
    ["du tableau de comparaison", DETAIL_AVEC_ECARTS, "Comparaison des informations"],
    ["du tableau des saisies", DETAIL_EN_ATTENTE, "Informations saisies par l'usager"],
  ])(
    "rend le cadre défilant %s atteignable au clavier, avec un nom (#125)",
    async (_cas, dossier, nom) => {
      ouvrir(dossier);

      const cadre = await screen.findByRole("region", { name: nom });

      expect(cadre).toHaveAttribute("tabindex", "0");
      expect(cadre).toContainElement(screen.getByRole("table", { name: new RegExp(`^${nom}`) }));
    },
  );

  it.each<[string, DetailDossier | null]>([
    ["les écarts", DETAIL_AVEC_ECARTS],
    ["l'attente", DETAIL_EN_ATTENTE],
    ["l'échec", DETAIL_EN_ECHEC],
    ["un dossier introuvable", null],
  ])("ne présente aucune violation d'accessibilité avec %s", async (_cas, dossier) => {
    const { container } = renderRoute(`/agent/dossiers/${dossier?.numero ?? "OCR-2026-000999"}`, {
      detail: new ConsultationDossierEnMemoire(dossier === null ? [] : [dossier]),
    });
    await screen.findByRole("heading", { level: 1 });
    await waitFor(() => expect(screen.queryByText(/Chargement/)).toBeNull());

    expect(await axe(container)).toHaveNoViolations();
  });
});
