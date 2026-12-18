import { createContext, type ReactNode } from "react";
import type { BackendGateway } from "./BackendGateway";

const BackendGatewayContext = createContext<BackendGateway | null>(null);

export function BackendGatewayProvider({
  gateway,
  children,
}: {
  gateway: BackendGateway;
  children: ReactNode;
}) {
  return <BackendGatewayContext value={gateway}>{children}</BackendGatewayContext>;
}

export function useBackendGateway(): BackendGateway {
  throw new Error("À implémenter (US-3.4)");
}
