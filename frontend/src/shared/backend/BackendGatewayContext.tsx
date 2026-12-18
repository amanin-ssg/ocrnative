import { createContext, use, type ReactNode } from "react";
import type { BackendGateway } from "./BackendGateway";

const BackendGatewayContext = createContext<BackendGateway | null>(null);

/** Injecte l'implémentation du port : adaptateur HTTP dans l'application, faux en test. */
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
  const gateway = use(BackendGatewayContext);
  if (gateway === null) {
    throw new Error("useBackendGateway doit être utilisé sous un BackendGatewayProvider");
  }
  return gateway;
}
