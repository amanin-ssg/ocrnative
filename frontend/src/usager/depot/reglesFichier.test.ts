import { describe, expect, it } from "vitest";
import {
  formaterTaille,
  formaterTailleFichier,
  messageFichier,
  validerFichier,
} from "./reglesFichier";

const MO = 1024 * 1024;
const DIX_MO = 10 * MO;

const fichier = (name: string, size: number, type: string) => ({ name, size, type });

describe("Taille lisible (US-6.4)", () => {
  it.each([
    [10 * MO, "10 Mo"],
    [2 * MO, "2 Mo"],
    [2.4 * MO, "2,4 Mo"],
    [2.46 * MO, "2,5 Mo"],
    [12 * MO, "12 Mo"],
    [512 * 1024, "512 Ko"],
    [1536, "1,5 Ko"],
    [800, "800 octets"],
    [0, "0 octet"],
  ])("%d octets → « %s »", (octets, attendu) => {
    expect(formaterTaille(octets)).toBe(attendu);
  });
});

describe("Taille d'un fichier choisi, arrondie au dixième supérieur (US-6.4)", () => {
  it.each([
    [10 * MO + 1, "10,1 Mo"],
    [10 * MO, "10 Mo"],
    [Math.round(2.4 * MO), "2,4 Mo"],
    [Math.round(2.46 * MO), "2,5 Mo"],
    [2 * MO, "2 Mo"],
    [1025, "1,1 Ko"],
    [800, "800 octets"],
  ])("%d octets → « %s »", (octets, attendu) => {
    expect(formaterTailleFichier(octets)).toBe(attendu);
  });
});

describe("Règles locales du fichier (US-6.4), taille maximale 10 Mo", () => {
  it.each([
    ["aucun fichier", undefined, "FICHIER_OBLIGATOIRE"],
    ["carte.jpg", fichier("carte.jpg", 2 * MO, "image/jpeg"), undefined],
    ["carte.JPEG", fichier("carte.JPEG", 2 * MO, "image/jpeg"), undefined],
    ["carte.png", fichier("carte.png", 2 * MO, "image/png"), undefined],
    ["carte.pdf", fichier("carte.pdf", 2 * MO, "application/pdf"), undefined],
    ["type non déclaré", fichier("carte.jpg", 2 * MO, ""), undefined],
    ["alias image/pjpeg", fichier("carte.jpg", 2 * MO, "image/pjpeg"), undefined],
    ["alias image/jpg", fichier("carte.jpeg", 2 * MO, "image/jpg"), undefined],
    ["alias image/x-png", fichier("carte.png", 2 * MO, "image/x-png"), undefined],
    ["alias application/x-pdf", fichier("carte.pdf", 2 * MO, "application/x-pdf"), undefined],
    ["PDF déclaré image", fichier("carte.pdf", 2 * MO, "image/jpeg"), "FORMAT_NON_ACCEPTE"],
    ["carte.heic", fichier("carte.heic", 2 * MO, "image/heic"), "FORMAT_NON_ACCEPTE"],
    ["carte.gif", fichier("carte.gif", 2 * MO, "image/gif"), "FORMAT_NON_ACCEPTE"],
    ["sans extension", fichier("carte", 2 * MO, "image/jpeg"), "FORMAT_NON_ACCEPTE"],
    [
      "extension et type discordants",
      fichier("carte.jpg", 2 * MO, "application/x-msdownload"),
      "FORMAT_NON_ACCEPTE",
    ],
    ["0 octet", fichier("carte.png", 0, "image/png"), "FICHIER_ILLISIBLE"],
    ["10 Mo pile", fichier("carte.jpg", DIX_MO, "image/jpeg"), undefined],
    ["10 Mo + 1 octet", fichier("carte.jpg", DIX_MO + 1, "image/jpeg"), "FICHIER_TROP_LOURD"],
    ["12 Mo", fichier("carte.jpg", 12 * MO, "image/jpeg"), "FICHIER_TROP_LOURD"],
  ])("%s → %s", (_cas, choisi, code) => {
    expect(validerFichier(choisi, DIX_MO)).toBe(code);
  });

  it("applique la taille maximale reçue en paramètre", () => {
    expect(validerFichier(fichier("carte.jpg", 3 * MO, "image/jpeg"), 2 * MO)).toBe(
      "FICHIER_TROP_LOURD",
    );
  });
});

describe("Messages du fichier, identiques à ceux d'US-6.1", () => {
  it.each([
    ["FICHIER_OBLIGATOIRE", DIX_MO, "Ajoutez la photo ou le scan du recto de votre carte"],
    ["FORMAT_NON_ACCEPTE", DIX_MO, "Le fichier doit être au format JPG, PNG ou PDF"],
    ["FICHIER_TROP_LOURD", DIX_MO, "Le fichier dépasse 10 Mo : choisissez un fichier plus léger"],
    ["FICHIER_TROP_LOURD", 2 * MO, "Le fichier dépasse 2 Mo : choisissez un fichier plus léger"],
    [
      "PDF_PLUSIEURS_PAGES",
      DIX_MO,
      "Le PDF doit contenir une seule page : le recto de votre carte",
    ],
    ["FICHIER_ILLISIBLE", DIX_MO, "Le fichier est vide ou illisible : choisissez un autre fichier"],
  ] as const)("%s (max %d) : « %s »", (code, tailleMax, message) => {
    expect(messageFichier(code, tailleMax)).toBe(message);
  });
});
