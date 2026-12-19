import type { ReactNode } from "react";
import type { DepotDossier } from "./DepotDossier";
import { DepotDossierContext } from "./depotDossierContext";

/** Injecte le port de dépôt : adaptateur HTTP dans l'application, faux en mémoire en test. */
export function DepotDossierProvider({
  depot,
  children,
}: {
  depot: DepotDossier;
  children: ReactNode;
}) {
  return <DepotDossierContext value={depot}>{children}</DepotDossierContext>;
}
