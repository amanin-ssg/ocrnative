import { use } from "react";
import type { Horloge } from "./Horloge";
import { HorlogeContext } from "./horlogeContext";

export function useHorloge(): Horloge {
  const horloge = use(HorlogeContext);
  if (horloge === null) {
    throw new Error("useHorloge doit être utilisé sous un HorlogeProvider");
  }
  return horloge;
}
