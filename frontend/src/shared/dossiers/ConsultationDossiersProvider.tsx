import type { ReactNode } from "react";
import type { ConsultationDossiers } from "./ConsultationDossiers";
import { ConsultationDossiersContext } from "./consultationDossiersContext";

/** Injecte le port de consultation : adaptateur HTTP dans l'application, faux en mémoire en test. */
export function ConsultationDossiersProvider({
  consultation,
  children,
}: {
  consultation: ConsultationDossiers;
  children: ReactNode;
}) {
  return (
    <ConsultationDossiersContext value={consultation}>{children}</ConsultationDossiersContext>
  );
}
