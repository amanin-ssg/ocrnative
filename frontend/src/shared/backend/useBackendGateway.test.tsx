import { renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { describe, expect, it, vi } from "vitest";
import { BackendGatewayEnMemoire } from "../adapters/memoire/BackendGatewayEnMemoire";
import { BackendGatewayProvider } from "./BackendGatewayProvider";
import { useBackendGateway } from "./useBackendGateway";

describe("Injection du port par contexte React", () => {
  it("fournit la passerelle donnée au Provider", () => {
    const gateway = new BackendGatewayEnMemoire();
    const wrapper = ({ children }: { children: ReactNode }) => (
      <BackendGatewayProvider gateway={gateway}>{children}</BackendGatewayProvider>
    );

    const { result } = renderHook(() => useBackendGateway(), { wrapper });

    expect(result.current).toBe(gateway);
  });

  it("échoue clairement si aucun Provider n'est posé", () => {
    vi.spyOn(console, "error").mockImplementation(() => undefined);

    expect(() => renderHook(() => useBackendGateway())).toThrow(
      "useBackendGateway doit être utilisé sous un BackendGatewayProvider",
    );

    vi.restoreAllMocks();
  });
});
