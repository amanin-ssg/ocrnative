import { createContext } from "react";
import type { ValidationDossier } from "./ValidationDossier";

export const ValidationDossierContext = createContext<ValidationDossier | null>(null);
