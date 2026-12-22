import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { axe } from "vitest-axe";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ConsultationDossierEnMemoire } from "../../shared/adapters/memoire/ConsultationDossierEnMemoire";
import type { DetailDossier } from "../../shared/dossiers/ConsultationDossier";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ECHEC,
  DETAIL_SANS_ECART,
} from "../../test/contrats/consultationDossierContract";
import { renderRoute } from "../../test/renderRoute";

const RECTO_000003 = "Recto de la carte d'identité déposée pour le dossier OCR-2026-000003";

const ouvrir = (
  dossier: DetailDossier = DETAIL_AVEC_ECARTS,
  detail = new ConsultationDossierEnMemoire(),
) => {
  const vue = renderRoute(`/agent/dossiers/${dossier.numero}`, { detail });
  return { ...vue, detail };
};

const zoneDocument = () => screen.findByRole("region", { name: "Document déposé" });

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Document déposé sur la page d'un dossier (US-11.5)", () => {
  it("affiche le recto, son alternative et son type, à côté de la comparaison", async () => {
    ouvrir();

    const recto = await screen.findByRole("img", { name: RECTO_000003 });

    expect(recto).toHaveAttribute("src", expect.stringMatching(/^blob:/));
    const zone = await zoneDocument();
    expect(zone).toContainElement(recto);
    expect(within(zone).getByText("Image PNG – recto")).toBeInTheDocument();
    expect(
      screen.getByRole("table", { name: /^Comparaison des informations/ }),
    ).toBeInTheDocument();
  });

  it.each([
    [DETAIL_SANS_ECART, "Image JPG – recto"],
    [{ ...DETAIL_EN_ECHEC, causeEchec: "DELAI_DEPASSE" as const }, "PDF rendu en image – recto"],
    // Document non reconnu : pas forcément un recto (remarque BO de #11, reprise en #136).
    [DETAIL_EN_ECHEC, "PDF rendu en image"],
    [{ ...DETAIL_EN_ECHEC, typePiece: "PNG" as const }, "Image PNG"],
  ])("annonce le type de la pièce de $numero ($causeEchec)", async (dossier, mention) => {
    ouvrir(dossier, new ConsultationDossierEnMemoire([dossier]));

    const zone = await zoneDocument();

    expect(await within(zone).findByText(mention, { exact: true })).toBeInTheDocument();
  });

  it("dit « Document déposé » d'un document non reconnu, sans prétendre à un recto (P1)", async () => {
    ouvrir(DETAIL_EN_ECHEC);

    expect(
      await screen.findByRole("img", {
        name: "Document déposé pour le dossier OCR-2026-000001",
      }),
    ).toBeInTheDocument();
  });

  it("garde « Recto de la carte » pour un échec d'une autre cause", async () => {
    const dossier = { ...DETAIL_EN_ECHEC, causeEchec: "DELAI_DEPASSE" as const };
    ouvrir(dossier, new ConsultationDossierEnMemoire([dossier]));

    expect(
      await screen.findByRole("img", {
        name: "Recto de la carte d'identité déposée pour le dossier OCR-2026-000001",
      }),
    ).toBeInTheDocument();
  });

  it("ne télécharge aucun document pour un dossier inconnu", async () => {
    const { detail } = ouvrir({ ...DETAIL_AVEC_ECARTS, numero: "OCR-2026-000999" });

    await screen.findByRole("heading", { level: 1, name: "Dossier introuvable" });

    expect(detail.documentsDemandes).toEqual([]);
  });

  it("libère l'URL d'objet de l'image en quittant la page", async () => {
    const liberer = vi.spyOn(URL, "revokeObjectURL");
    const { router } = ouvrir();
    const src = (await screen.findByRole("img", { name: RECTO_000003 })).getAttribute("src");

    await router.navigate("/agent");

    await waitFor(() => {
      expect(liberer).toHaveBeenCalledWith(src);
    });
  });
});

describe("Agrandir le document (US-11.5)", () => {
  async function agrandir() {
    const user = userEvent.setup();
    const vue = ouvrir();
    const recto = await screen.findByRole("img", { name: RECTO_000003 });
    const bouton = screen.getByRole("button", { name: "Agrandir le document" });
    await user.click(bouton);
    const fenetre = await screen.findByRole("dialog", {
      name: "Document déposé – dossier OCR-2026-000003",
    });
    return { ...vue, user, recto, bouton, fenetre };
  }

  it("ouvre une fenêtre qui montre la même image, sans second téléchargement", async () => {
    const { recto, fenetre, detail } = await agrandir();

    expect(within(fenetre).getByRole("img", { name: RECTO_000003 })).toHaveAttribute(
      "src",
      recto.getAttribute("src"),
    );
    expect(detail.documentsDemandes).toEqual(["OCR-2026-000003"]);
  });

  it("se ferme avec Échap et rend le focus au bouton « Agrandir le document »", async () => {
    const { user, bouton } = await agrandir();

    await user.keyboard("{Escape}");

    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(bouton).toHaveFocus();
  });

  it("se ferme avec « Fermer » et rend le focus au bouton", async () => {
    const { user, bouton, fenetre } = await agrandir();

    await user.click(within(fenetre).getByRole("button", { name: "Fermer" }));

    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(bouton).toHaveFocus();
  });

  it("place le focus dans la fenêtre à l'ouverture", async () => {
    const { fenetre } = await agrandir();

    expect(fenetre).toContainElement(document.activeElement as HTMLElement);
  });

  it("n'a pas de défaut d'accessibilité détectable, fenêtre ouverte", async () => {
    const { container } = await agrandir();

    expect(await axe(container)).toHaveNoViolations();
  });
});

describe("Document indisponible (US-11.5)", () => {
  it("annonce une pièce introuvable sans « Réessayer », et garde la comparaison (P2)", async () => {
    const detail = new ConsultationDossierEnMemoire();
    detail.perdreDocument(DETAIL_AVEC_ECARTS.numero);
    ouvrir(DETAIL_AVEC_ECARTS, detail);

    const zone = await zoneDocument();

    const message = await within(zone).findByText("Le document déposé est introuvable");
    expect(message.closest('[role="status"]')).not.toBeNull();
    expect(within(zone).queryByRole("button", { name: "Réessayer" })).not.toBeInTheDocument();
    expect(
      within(zone).queryByRole("button", { name: "Agrandir le document" }),
    ).not.toBeInTheDocument();
    expect(
      screen.getByRole("table", { name: /^Comparaison des informations/ }),
    ).toBeInTheDocument();
  });

  it("propose « Réessayer » dans la zone document après une panne, puis affiche le recto", async () => {
    const user = userEvent.setup();
    const detail = new ConsultationDossierEnMemoire();
    detail.documentEnPanne();
    ouvrir(DETAIL_AVEC_ECARTS, detail);

    const zone = await zoneDocument();
    const alerte = await within(zone).findByRole("alert");
    expect(alerte).toHaveTextContent("Le document n'a pas pu être affiché");
    expect(
      screen.getByRole("table", { name: /^Comparaison des informations/ }),
    ).toBeInTheDocument();

    detail.retablirDocument();
    await user.click(within(alerte).getByRole("button", { name: "Réessayer" }));

    expect(await within(zone).findByRole("img", { name: RECTO_000003 })).toBeInTheDocument();
    expect(detail.documentsDemandes).toEqual(["OCR-2026-000003", "OCR-2026-000003"]);
    expect(detail.consultations).toEqual(["OCR-2026-000003"]);
  });

  it("replace le focus sur « Document déposé » quand « Réessayer » disparaît (#129)", async () => {
    const user = userEvent.setup();
    const detail = new ConsultationDossierEnMemoire();
    detail.documentEnPanne();
    ouvrir(DETAIL_AVEC_ECARTS, detail);
    const zone = await zoneDocument();
    const alerte = await within(zone).findByRole("alert");

    detail.retablirDocument();
    await user.click(within(alerte).getByRole("button", { name: "Réessayer" }));
    await within(zone).findByRole("img", { name: RECTO_000003 });

    const titre = within(zone).getByRole("heading", { level: 2, name: "Document déposé" });
    await waitFor(() => {
      expect(titre).toHaveFocus();
    });
  });

  it("laisse le focus sur « Réessayer » si la panne persiste", async () => {
    const user = userEvent.setup();
    const detail = new ConsultationDossierEnMemoire();
    detail.documentEnPanne();
    ouvrir(DETAIL_AVEC_ECARTS, detail);
    const zone = await zoneDocument();
    const alerte = await within(zone).findByRole("alert");

    await user.click(within(alerte).getByRole("button", { name: "Réessayer" }));

    await waitFor(() => {
      expect(detail.documentsDemandes).toHaveLength(2);
    });
    expect(within(zone).getByRole("button", { name: "Réessayer" })).toHaveFocus();
  });

  it("place la comparaison avant le document dans l'ordre de lecture (#128)", async () => {
    ouvrir();
    const zone = await zoneDocument();
    const tableau = screen.getByRole("table", { name: /^Comparaison des informations/ });

    // Le document suit la comparaison dans le DOM : ordre de tabulation = ordre visuel en 320 px.
    expect(tableau.compareDocumentPosition(zone) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it("n'a pas de défaut d'accessibilité détectable avec une pièce introuvable", async () => {
    const detail = new ConsultationDossierEnMemoire();
    detail.perdreDocument(DETAIL_AVEC_ECARTS.numero);
    const { container } = ouvrir(DETAIL_AVEC_ECARTS, detail);

    await screen.findByText("Le document déposé est introuvable");

    expect(await axe(container)).toHaveNoViolations();
  });
});
