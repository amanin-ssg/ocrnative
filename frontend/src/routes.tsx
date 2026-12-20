import type { ComponentType } from "react";
import { Navigate, Outlet, type RouteObject } from "react-router";
import { PageErreurInattendue } from "./shared/erreur/PageErreurInattendue";
import { PageNonTrouvee } from "./shared/erreur/PageNonTrouvee";
import { Layout } from "./shared/layout/Layout";
import { CartePage } from "./usager/carte/CartePage";
import { ConfirmationPage } from "./usager/confirmation/ConfirmationPage";
import { ParcoursUsagerProvider } from "./usager/parcours/ParcoursUsagerProvider";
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
      // Filet de sécurité si la mise en page elle-même échoue (sans en-tête ni pied de page).
      errorElement: <PageErreurInattendue />,
      // Au premier affichage de /agent, rien à montrer le temps de charger le module.
      HydrateFallback: () => null,
      children: [
        {
          // Route sans chemin : une erreur dans une page s'affiche à la place de la page,
          // en gardant l'en-tête et le pied de page.
          errorElement: <PageErreurInattendue />,
          children: [
            { index: true, element: <Navigate to="/usager" replace /> },
            // Page d'arrivée de presque toutes les visites : chargée d'emblée.
            {
              path: "usager",
              // La saisie survit au passage d'une étape à l'autre, en mémoire seulement.
              element: (
                <ParcoursUsagerProvider>
                  <Outlet />
                </ParcoursUsagerProvider>
              ),
              children: [
                { index: true, element: <UsagerPage /> },
                { path: "carte", element: <CartePage /> },
                { path: "confirmation", element: <ConfirmationPage /> },
              ],
            },
            // Espace agent : chargé à la demande, l'usager ne télécharge pas son code.
            { path: "agent/*", lazy: async () => ({ Component: await chargerEspaceAgent() }) },
            { path: "*", element: <PageNonTrouvee /> },
          ],
        },
      ],
    },
  ];
  return routes;
}
