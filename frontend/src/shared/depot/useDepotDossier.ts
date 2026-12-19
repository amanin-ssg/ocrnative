import { use } from "react";
import type { DepotDossier } from "./DepotDossier";
import { DepotDossierContext } from "./depotDossierContext";

export function useDepotDossier(): DepotDossier {
  const depot = use(DepotDossierContext);
  if (depot === null) {
    throw new Error("useDepotDossier doit être utilisé sous un DepotDossierProvider");
  }
  return depot;
}
