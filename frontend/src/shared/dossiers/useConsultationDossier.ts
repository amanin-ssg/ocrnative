import { use } from "react";
import type { ConsultationDossier } from "./ConsultationDossier";
import { ConsultationDossierContext } from "./consultationDossierContext";

export function useConsultationDossier(): ConsultationDossier {
  const consultation = use(ConsultationDossierContext);
  if (consultation === null) {
    throw new Error("useConsultationDossier doit être utilisé sous un ConsultationDossierProvider");
  }
  return consultation;
}
