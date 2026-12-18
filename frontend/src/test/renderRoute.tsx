import { QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { createRoutes, type RoutesOptions } from "../routes";
import { BackendGatewayEnMemoire } from "../shared/adapters/memoire/BackendGatewayEnMemoire";
import type { BackendGateway } from "../shared/backend/BackendGateway";
import { BackendGatewayProvider } from "../shared/backend/BackendGatewayProvider";
import { HorlogeFigee } from "../shared/adapters/horloge/HorlogeFigee";
import type { Horloge } from "../shared/horloge/Horloge";
import { HorlogeProvider } from "../shared/horloge/HorlogeProvider";
import { creerQueryClientDeTest } from "./creerQueryClientDeTest";

type RenderRouteOptions = RoutesOptions & {
  /** Passerelle vers le backend ; par défaut un faux en mémoire « disponible ». */
  gateway?: BackendGateway;
  /** Horloge ; par défaut figée au 18/12/2026, comme la table commune des règles. */
  horloge?: Horloge;
};

export const AUJOURDHUI_DES_TESTS = { annee: 2026, mois: 12, jour: 18 };

/** Rend l'application complète à l'adresse donnée, sans navigateur ni serveur réels. */
export function renderRoute(
  path: string,
  {
    gateway = new BackendGatewayEnMemoire(),
    horloge = new HorlogeFigee(AUJOURDHUI_DES_TESTS),
    ...options
  }: RenderRouteOptions = {},
) {
  const router = createMemoryRouter(createRoutes(options), { initialEntries: [path] });
  const view = render(
    <QueryClientProvider client={creerQueryClientDeTest()}>
      <BackendGatewayProvider gateway={gateway}>
        <HorlogeProvider horloge={horloge}>
          <RouterProvider router={router} />
        </HorlogeProvider>
      </BackendGatewayProvider>
    </QueryClientProvider>,
  );
  return { ...view, router };
}
