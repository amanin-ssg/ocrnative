import { use } from "react";
import { ParcoursUsagerContext, type ParcoursUsager } from "./parcoursUsagerContext";

export function useParcoursUsager(): ParcoursUsager {
  const parcours = use(ParcoursUsagerContext);
  if (parcours === null) {
    throw new Error("useParcoursUsager doit être utilisé sous un ParcoursUsagerProvider");
  }
  return parcours;
}
