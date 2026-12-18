import { createContext } from "react";
import type { Horloge } from "./Horloge";

export const HorlogeContext = createContext<Horloge | null>(null);
