import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { createBrowserRouter, RouterProvider } from "react-router";
import { createRoutes } from "./routes";
import { startDsfr } from "./shared/dsfr/startDsfr";

startDsfr();

const router = createBrowserRouter(createRoutes());

const root = document.getElementById("root");
if (!root) {
  throw new Error("Élément #root introuvable dans index.html");
}

createRoot(root).render(
  <StrictMode>
    <RouterProvider router={router} />
  </StrictMode>,
);
