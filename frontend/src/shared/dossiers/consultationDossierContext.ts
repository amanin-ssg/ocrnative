import { createContext } from "react";
import type { ConsultationDossier } from "./ConsultationDossier";

export const ConsultationDossierContext = createContext<ConsultationDossier | null>(null);
