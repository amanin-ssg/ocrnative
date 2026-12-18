import { act, screen } from "@testing-library/react";
import { axe } from "vitest-axe";
import { afterEach, describe, expect, it, vi } from "vitest";
import { BackendGatewayEnMemoire } from "../adapters/memoire/BackendGatewayEnMemoire";
import type { BackendGateway, EtatService } from "../backend/BackendGateway";
import { renderRoute } from "../../test/renderRoute";

const enAttente: BackendGateway = {
  etatDuService: () => new Promise<EtatService>(() => undefined),
};

describe("Indicateur de disponibilité du service (US-3.5)", () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it("affiche « Vérification du service… » tant que la réponse n'est pas arrivée", async () => {
    renderRoute("/usager", { gateway: enAttente });

    expect(await screen.findByRole("status")).toHaveTextContent("Vérification du service…");
  });

  it("affiche « Service disponible » quand le backend répond UP", async () => {
    renderRoute("/usager", { gateway: new BackendGatewayEnMemoire("disponible") });

    expect(await screen.findByText("Service disponible")).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Service disponible");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it.each<EtatService>(["indisponible", "injoignable"])(
    "affiche une alerte DSFR quand le service est %s",
    async (etat) => {
      renderRoute("/usager", { gateway: new BackendGatewayEnMemoire(etat) });

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Service momentanément indisponible",
      );
      expect(screen.queryByText("Service disponible")).not.toBeInTheDocument();
    },
  );

  it("s'affiche aussi dans l'espace agent", async () => {
    renderRoute("/agent", { gateway: new BackendGatewayEnMemoire("disponible") });

    expect(await screen.findByText("Service disponible")).toBeInTheDocument();
  });

  it("se rafraîchit toutes les 30 secondes", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    let etat: EtatService = "indisponible";
    const gateway: BackendGateway = { etatDuService: () => Promise.resolve(etat) };
    renderRoute("/usager", { gateway });
    expect(await screen.findByRole("alert")).toBeInTheDocument();
    // Zone annoncée persistante : NVDA et VoiceOver n'annoncent pas toujours
    // une région status insérée avec son contenu déjà présent.
    const zoneStatus = screen.getByRole("status");

    etat = "disponible";
    await act(() => vi.advanceTimersByTimeAsync(29_000));
    expect(screen.getByRole("alert")).toBeInTheDocument();

    await act(() => vi.advanceTimersByTimeAsync(1_000));
    expect(await screen.findByText("Service disponible")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(screen.getByRole("status")).toBe(zoneStatus);
    expect(zoneStatus).toHaveTextContent("Service disponible");
  });

  it.each<EtatService>(["disponible", "indisponible"])(
    "ne présente aucune violation d'accessibilité (%s)",
    async (etat) => {
      const { container } = renderRoute("/usager", { gateway: new BackendGatewayEnMemoire(etat) });
      await screen.findByText(etat === "disponible" ? "Service disponible" : /momentanément/);

      expect(await axe(container)).toHaveNoViolations();
    },
  );
});
