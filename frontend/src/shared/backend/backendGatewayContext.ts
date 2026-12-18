import { createContext } from "react";
import type { BackendGateway } from "./BackendGateway";

export const BackendGatewayContext = createContext<BackendGateway | null>(null);
