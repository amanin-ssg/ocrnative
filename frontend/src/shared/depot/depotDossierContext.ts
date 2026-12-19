import { createContext } from "react";
import type { DepotDossier } from "./DepotDossier";

export const DepotDossierContext = createContext<DepotDossier | null>(null);
