import { use } from "react";
import type { ConsultationDossiers } from "./ConsultationDossiers";
import { ConsultationDossiersContext } from "./consultationDossiersContext";

export function useConsultationDossiers(): ConsultationDossiers {
  const consultation = use(ConsultationDossiersContext);
  if (consultation === null) {
    throw new Error(
      "useConsultationDossiers doit être utilisé sous un ConsultationDossiersProvider",
    );
  }
  return consultation;
}
