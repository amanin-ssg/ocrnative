import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { ChampFichier } from "./ChampFichier";

const MO = 1024 * 1024;

describe("ChampFichier : taille maximale en paramètre (US-6.4)", () => {
  it("annonce la limite reçue dans l'aide et le message, sans « 10 » écrit en dur", () => {
    render(
      <ChampFichier
        fichier={undefined}
        erreur="FICHIER_TROP_LOURD"
        tailleMax={2 * MO}
        onChange={() => undefined}
      />,
    );

    expect(
      screen.getByText(
        "Formats acceptés : JPG, PNG ou PDF d'une seule page. Taille maximale : 2 Mo.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Le fichier dépasse 2 Mo : choisissez un fichier plus léger"),
    ).toBeInTheDocument();
  });

  it("affiche la taille du fichier choisi arrondie au dixième supérieur", () => {
    const fichier = new File([], "carte.jpg", { type: "image/jpeg" });
    Object.defineProperty(fichier, "size", { value: 10 * MO + 1 });

    render(
      <ChampFichier
        fichier={fichier}
        erreur={undefined}
        tailleMax={10 * MO}
        onChange={() => undefined}
      />,
    );

    expect(screen.getByText("carte.jpg – 10,1 Mo")).toBeInTheDocument();
  });
});
