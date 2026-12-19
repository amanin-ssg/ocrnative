import type { ReactNode } from "react";
import type { Horloge } from "./Horloge";
import { HorlogeContext } from "./horlogeContext";

/** Injecte l'horloge : horloge système dans l'application, horloge figée en test. */
export function HorlogeProvider({ horloge, children }: { horloge: Horloge; children: ReactNode }) {
  return <HorlogeContext value={horloge}>{children}</HorlogeContext>;
}
