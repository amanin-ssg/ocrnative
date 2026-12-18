import type { ReactNode } from "react";
import type { BackendGateway } from "./BackendGateway";
import { BackendGatewayContext } from "./backendGatewayContext";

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
