import { afterEach, describe, expect, it, vi } from "vitest";
import { HorlogeSysteme } from "./HorlogeSysteme";

describe("HorlogeSysteme : date du jour à Paris, comme le domaine", () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it.each([
    ["2026-12-18T12:00:00Z", { annee: 2026, mois: 12, jour: 18 }],
    // Minuit à Paris (UTC+1 en hiver) : déjà le 19, quel que soit le fuseau du navigateur.
    ["2026-12-18T22:59:59Z", { annee: 2026, mois: 12, jour: 18 }],
    ["2026-12-18T23:00:00Z", { annee: 2026, mois: 12, jour: 19 }],
    // Heure d'été (UTC+2).
    ["2026-07-13T22:00:00Z", { annee: 2026, mois: 7, jour: 14 }],
  ])("à %s, donne %o", (instant, attendu) => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(instant));

    expect(new HorlogeSysteme().aujourdhui()).toEqual(attendu);
  });
});
