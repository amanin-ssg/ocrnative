import { render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { createRoutes, type RoutesOptions } from "../routes";

/** Rend l'application complète à l'adresse donnée, sans navigateur réel. */
export function renderRoute(path: string, options?: RoutesOptions) {
  const router = createMemoryRouter(createRoutes(options), { initialEntries: [path] });
  const view = render(<RouterProvider router={router} />);
  return { ...view, router };
}
