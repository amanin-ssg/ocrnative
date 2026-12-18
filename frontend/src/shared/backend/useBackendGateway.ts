import { use } from "react";
import type { BackendGateway } from "./BackendGateway";
import { BackendGatewayContext } from "./backendGatewayContext";

export function useBackendGateway(): BackendGateway {
  const gateway = use(BackendGatewayContext);
  if (gateway === null) {
    throw new Error("useBackendGateway doit être utilisé sous un BackendGatewayProvider");
  }
  return gateway;
}
