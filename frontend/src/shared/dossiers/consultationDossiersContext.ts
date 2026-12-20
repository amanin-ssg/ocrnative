import { createContext } from "react";
import type { ConsultationDossiers } from "./ConsultationDossiers";

export const ConsultationDossiersContext = createContext<ConsultationDossiers | null>(null);
