import { act, renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { describe, expect, it } from "vitest";
import { HorlogeFigee } from "../../shared/adapters/horloge/HorlogeFigee";
import { HorlogeProvider } from "../../shared/horloge/HorlogeProvider";
import { AUJOURDHUI_DES_TESTS } from "../../test/renderRoute";
import { ParcoursUsagerProvider } from "../parcours/ParcoursUsagerProvider";
import { SAISIE_VIDE, type SaisieIdentite } from "../../shared/identite/saisieIdentite";
import { useValidationSaisie } from "./useValidationSaisie";

const wrapper = ({ children }: { children: ReactNode }) => (
  <HorlogeProvider horloge={new HorlogeFigee(AUJOURDHUI_DES_TESTS)}>
    <ParcoursUsagerProvider>{children}</ParcoursUsagerProvider>
  </HorlogeProvider>
);

const SAISIE_VALIDE: SaisieIdentite = {
  nomDeNaissance: "Dupont",
  nomDUsage: "",
  prenoms: "Marie, Louise",
  dateDeNaissance: { jour: "14", mois: "07", annee: "1990" },
  lieuDeNaissance: "Lyon (69)",
  numeroDocument: "AB12CD345",
  dateExpiration: { jour: "03", mois: "05", annee: "2033" },
};

function rendre() {
  return renderHook(() => useValidationSaisie(), { wrapper });
}

describe("useValidationSaisie : état et revalidation de la saisie (US-5.2, US-5.3)", () => {
  it("démarre vierge, sans erreur affichée", () => {
    const { result } = rendre();

    expect(result.current.saisie).toEqual(SAISIE_VIDE);
    expect(result.current.erreurs).toEqual({});
  });

  it("ne valide pas à la frappe avant la première soumission", () => {
    const { result } = rendre();

    act(() => {
      result.current.modifier({ ...SAISIE_VIDE, nomDeNaissance: "Dupont2" });
    });

    expect(result.current.erreurs).toEqual({});
  });

  it("soumet : renvoie et affiche les erreurs de tous les champs, dates comprises", () => {
    const { result } = rendre();
    let trouvees = {};

    act(() => {
      trouvees = result.current.soumettre();
    });

    expect(trouvees).toEqual(result.current.erreurs);
    expect(result.current.erreurs).toMatchObject({
      nomDeNaissance: "OBLIGATOIRE",
      dateDeNaissance: "OBLIGATOIRE",
      dateExpiration: "OBLIGATOIRE",
    });
    expect(result.current.erreurs.nomDUsage).toBeUndefined();
  });

  it("après soumission, efface l'erreur d'un champ signalé dès qu'il est corrigé", () => {
    const { result } = rendre();
    act(() => {
      result.current.modifier({ ...SAISIE_VALIDE, nomDeNaissance: "" });
    });
    act(() => {
      result.current.soumettre();
    });

    act(() => {
      result.current.modifier(SAISIE_VALIDE);
    });

    expect(result.current.erreurs).toEqual({});
  });

  it("revalide un champ signalé pendant sa ressaisie, mais pas les champs non signalés", () => {
    const { result } = rendre();
    act(() => {
      result.current.modifier({ ...SAISIE_VALIDE, numeroDocument: "" });
    });
    act(() => {
      result.current.soumettre();
    });

    act(() => {
      result.current.modifier({ ...SAISIE_VALIDE, numeroDocument: "AB1", prenoms: "Marie2" });
    });

    expect(result.current.erreurs).toEqual({ numeroDocument: "FORMAT_NUMERO_DOCUMENT" });
  });
});
