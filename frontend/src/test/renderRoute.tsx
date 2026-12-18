import { render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { createRoutes, type RoutesOptions } from "../routes";
import { BackendGatewayEnMemoire } from "../shared/adapters/memoire/BackendGatewayEnMemoire";
import type { BackendGateway } from "../shared/backend/BackendGateway";
import { BackendGatewayProvider } from "../shared/backend/BackendGatewayContext";

type RenderRouteOptions = RoutesOptions & {
  /** Passerelle vers le backend ; par défaut un faux en mémoire « disponible ». */
  gateway?: BackendGateway;
};

/** Rend l'application complète à l'adresse donnée, sans navigateur ni serveur réels. */
export function renderRoute(
  path: string,
  { gateway = new BackendGatewayEnMemoire(), ...options }: RenderRouteOptions = {},
) {
  const router = createMemoryRouter(createRoutes(options), { initialEntries: [path] });
  const view = render(
    <BackendGatewayProvider gateway={gateway}>
      <RouterProvider router={router} />
    </BackendGatewayProvider>,
  );
  return { ...view, router };
}
