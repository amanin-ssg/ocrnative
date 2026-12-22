import { QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router";
import { createRoutes, type RoutesOptions } from "../routes";
import { BackendGatewayEnMemoire } from "../shared/adapters/memoire/BackendGatewayEnMemoire";
import type { BackendGateway } from "../shared/backend/BackendGateway";
import { BackendGatewayProvider } from "../shared/backend/BackendGatewayProvider";
import { ConsultationDossierEnMemoire } from "../shared/adapters/memoire/ConsultationDossierEnMemoire";
import type { ConsultationDossier } from "../shared/dossiers/ConsultationDossier";
import { ConsultationDossierProvider } from "../shared/dossiers/ConsultationDossierProvider";
import { ConsultationDossiersEnMemoire } from "../shared/adapters/memoire/ConsultationDossiersEnMemoire";
import type { ConsultationDossiers } from "../shared/dossiers/ConsultationDossiers";
import { ConsultationDossiersProvider } from "../shared/dossiers/ConsultationDossiersProvider";
import { ValidationDossierEnMemoire } from "../shared/adapters/memoire/ValidationDossierEnMemoire";
import type { ValidationDossier } from "../shared/dossiers/ValidationDossier";
import { ValidationDossierProvider } from "../shared/dossiers/ValidationDossierProvider";
import { DepotDossierEnMemoire } from "../shared/adapters/memoire/DepotDossierEnMemoire";
import type { DepotDossier } from "../shared/depot/DepotDossier";
import { DepotDossierProvider } from "../shared/depot/DepotDossierProvider";
import { HorlogeFigee } from "../shared/adapters/horloge/HorlogeFigee";
import type { Horloge } from "../shared/horloge/Horloge";
import { HorlogeProvider } from "../shared/horloge/HorlogeProvider";
import { creerQueryClientDeTest } from "./creerQueryClientDeTest";

type RenderRouteOptions = RoutesOptions & {
  /** Passerelle vers le backend ; par défaut un faux en mémoire « disponible ». */
  gateway?: BackendGateway;
  /** Horloge ; par défaut figée au 18/12/2026, comme la table commune des règles. */
  horloge?: Horloge;
  /** Dépôt des dossiers ; par défaut un faux en mémoire qui accepte tout. */
  depot?: DepotDossier;
  /** Consultation des dossiers (espace agent) ; par défaut un faux en mémoire sans dossier. */
  consultation?: ConsultationDossiers;
  /** Détail d'un dossier ; par défaut un faux en mémoire qui connaît les dossiers du contrat. */
  detail?: ConsultationDossier;
  /**
   * Validation d'un dossier ; par défaut un faux en mémoire branché sur `detail` quand c'est
   * un faux en mémoire (un dossier validé se relit validé).
   */
  validation?: ValidationDossier;
};

export const AUJOURDHUI_DES_TESTS = { annee: 2026, mois: 12, jour: 18 };

/** Rend l'application complète à l'adresse donnée, sans navigateur ni serveur réels. */
export function renderRoute(
  path: string,
  {
    gateway = new BackendGatewayEnMemoire(),
    horloge = new HorlogeFigee(AUJOURDHUI_DES_TESTS),
    depot = new DepotDossierEnMemoire(),
    consultation = new ConsultationDossiersEnMemoire({ issue: "liste", dossiers: [] }),
    detail = new ConsultationDossierEnMemoire(),
    validation = new ValidationDossierEnMemoire(
      detail instanceof ConsultationDossierEnMemoire ? detail : new ConsultationDossierEnMemoire(),
    ),
    ...options
  }: RenderRouteOptions = {},
) {
  const router = createMemoryRouter(createRoutes(options), { initialEntries: [path] });
  const view = render(
    <QueryClientProvider client={creerQueryClientDeTest()}>
      <BackendGatewayProvider gateway={gateway}>
        <HorlogeProvider horloge={horloge}>
          <DepotDossierProvider depot={depot}>
            <ConsultationDossiersProvider consultation={consultation}>
              <ConsultationDossierProvider detail={detail}>
                <ValidationDossierProvider validation={validation}>
                  <RouterProvider router={router} />
                </ValidationDossierProvider>
              </ConsultationDossierProvider>
            </ConsultationDossiersProvider>
          </DepotDossierProvider>
        </HorlogeProvider>
      </BackendGatewayProvider>
    </QueryClientProvider>,
  );
  return { ...view, router };
}
