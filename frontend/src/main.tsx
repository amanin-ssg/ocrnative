import { QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { createBrowserRouter, RouterProvider } from "react-router";
import { createRoutes } from "./routes";
import { HttpBackendGateway } from "./shared/adapters/http/HttpBackendGateway";
import { HorlogeSysteme } from "./shared/adapters/horloge/HorlogeSysteme";
import { BackendGatewayProvider } from "./shared/backend/BackendGatewayProvider";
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
          <RouterProvider router={router} />
        </HorlogeProvider>
      </BackendGatewayProvider>
    </QueryClientProvider>
  </StrictMode>,
);
