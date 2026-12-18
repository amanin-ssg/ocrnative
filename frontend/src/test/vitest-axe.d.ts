import "vitest";
import type { AxeMatchers } from "vitest-axe/matchers";

// vitest-axe ne déclare ses matchers que pour l'ancien espace de noms `Vi`.
declare module "vitest" {
  // T doit garder le nom et la valeur par défaut de vitest pour la fusion des déclarations.
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type, @typescript-eslint/no-explicit-any, @typescript-eslint/no-unused-vars
  interface Assertion<T = any> extends AxeMatchers {}
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type
  interface AsymmetricMatchersContaining extends AxeMatchers {}
}
