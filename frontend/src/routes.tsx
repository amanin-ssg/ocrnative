import type { ComponentType } from "react";
import { Navigate, type RouteObject } from "react-router";
import { Layout } from "./shared/layout/Layout";
import { UsagerPage } from "./usager/UsagerPage";

export type RoutesOptions = {
  /** Chargement à la demande de l'espace agent (remplaçable dans les tests). */
  chargerEspaceAgent?: () => Promise<ComponentType>;
};

const chargerAgentPage = async () => (await import("./agent/AgentPage")).AgentPage;

export function createRoutes({ chargerEspaceAgent = chargerAgentPage }: RoutesOptions = {}) {
  const routes: RouteObject[] = [
    {
      element: <Layout />,
      // Au premier affichage de /agent, rien à montrer le temps de charger le module.
      HydrateFallback: () => null,
      children: [
        { index: true, element: <Navigate to="/usager" replace /> },
        // Page d'arrivée de presque toutes les visites : chargée d'emblée.
        { path: "usager", element: <UsagerPage /> },
        // Espace agent : chargé à la demande, l'usager ne télécharge pas son code.
        { path: "agent", lazy: async () => ({ Component: await chargerEspaceAgent() }) },
      ],
    },
  ];
  return routes;
}
