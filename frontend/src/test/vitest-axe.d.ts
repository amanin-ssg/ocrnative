import "vitest";
import type { AxeMatchers } from "vitest-axe/matchers";

// vitest-axe ne déclare ses matchers que pour l'ancien espace de noms `Vi`.
declare module "vitest" {
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type, @typescript-eslint/no-explicit-any
  interface Assertion<T = any> extends AxeMatchers {}
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type
  interface AsymmetricMatchersContaining extends AxeMatchers {}
}
