import { HttpValidationDossier } from "./shared/adapters/http/HttpValidationDossier";
import { ValidationDossierProvider } from "./shared/dossiers/ValidationDossierProvider";
import { QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { createBrowserRouter, RouterProvider } from "react-router";
import { createRoutes } from "./routes";
import { HttpConsultationDossier } from "./shared/adapters/http/HttpConsultationDossier";
import { HttpConsultationDossiers } from "./shared/adapters/http/HttpConsultationDossiers";
import { HttpDepotDossier } from "./shared/adapters/http/HttpDepotDossier";
import { HttpBackendGateway } from "./shared/adapters/http/HttpBackendGateway";
import { HorlogeSysteme } from "./shared/adapters/horloge/HorlogeSysteme";
import { BackendGatewayProvider } from "./shared/backend/BackendGatewayProvider";
import { ConsultationDossierProvider } from "./shared/dossiers/ConsultationDossierProvider";
import { ConsultationDossiersProvider } from "./shared/dossiers/ConsultationDossiersProvider";
import { DepotDossierProvider } from "./shared/depot/DepotDossierProvider";
import { HorlogeProvider } from "./shared/horloge/HorlogeProvider";
import { creerQueryClient } from "./shared/donnees/creerQueryClient";
import { startDsfr } from "./shared/dsfr/startDsfr";

// Racine de composition : seul fichier de l'application qui choisit un adaptateur.
startDsfr();

const router = createBrowserRouter(createRoutes());

const root = document.getElementById("root");
if (!root) {
  throw new Error("Élément #root introuvable dans index.html");
}

createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={creerQueryClient()}>
      <BackendGatewayProvider gateway={new HttpBackendGateway()}>
        <HorlogeProvider horloge={new HorlogeSysteme()}>
          <DepotDossierProvider depot={new HttpDepotDossier()}>
            <ConsultationDossiersProvider consultation={new HttpConsultationDossiers()}>
              <ConsultationDossierProvider detail={new HttpConsultationDossier()}>
                <ValidationDossierProvider validation={new HttpValidationDossier()}>
                  <RouterProvider router={router} />
                </ValidationDossierProvider>
              </ConsultationDossierProvider>
            </ConsultationDossiersProvider>
          </DepotDossierProvider>
        </HorlogeProvider>
      </BackendGatewayProvider>
    </QueryClientProvider>
  </StrictMode>,
);
