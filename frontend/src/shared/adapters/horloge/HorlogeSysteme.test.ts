import { afterEach, describe, expect, it, vi } from "vitest";
import { HorlogeSysteme } from "./HorlogeSysteme";

describe("HorlogeSysteme", () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it("donne la date du jour locale, mois compté de 1 à 12", () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 18, 23, 59));

    expect(new HorlogeSysteme().aujourdhui()).toEqual({ annee: 2026, mois: 12, jour: 18 });
  });
});
