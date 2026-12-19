import { gzipSync } from "node:zlib";
import { describe, expect, it } from "vitest";
import { comparerAuBudget, poidsTransfere, ressourcesDeLaPageUsager } from "./poids";

const INDEX = `<!doctype html>
<html><head>
<link rel="icon" href="/dsfr/favicon/favicon.svg?v=1" type="image/svg+xml" />
<link rel="manifest" href="/dsfr/favicon/manifest.webmanifest?v=1" />
<link rel="stylesheet" href="/dsfr/utility/icons/icons.min.css?hash=1234" />
<link rel="stylesheet" href="/dsfr/dsfr.min.css?v=1.14.2" />
<script type="module" crossorigin src="/assets/index-abc.js"></script>
<link rel="stylesheet" crossorigin href="/assets/index-def.css">
</head><body></body></html>`;

describe("Budget de poids de la page usager (US-5.6)", () => {
  it("compte index.html, les feuilles de style et scripts qu'il charge, et les morceaux JS non réservés à l'agent", () => {
    expect(
      ressourcesDeLaPageUsager(INDEX, [
        "index-abc.js",
        "index-def.css",
        "dsfr.module-xyz.js",
        "AgentPage-123.js",
        "dark-1.svg",
      ]),
    ).toEqual([
      "index.html",
      "dsfr/utility/icons/icons.min.css",
      "dsfr/dsfr.min.css",
      "assets/index-abc.js",
      "assets/index-def.css",
      "assets/dsfr.module-xyz.js",
    ]);
  });

  it("mesure le poids transféré comme nginx : gzip niveau 1 à partir de 1024 octets", () => {
    const petit = Buffer.from("a".repeat(1023));
    const grand = Buffer.from("abcdefghij".repeat(500));

    expect(poidsTransfere(petit)).toBe(1023);
    expect(poidsTransfere(grand)).toBe(gzipSync(grand, { level: 1 }).length);
  });

  it("accepte jusqu'au seuil, refuse au-delà, en disant de combien", () => {
    expect(comparerAuBudget(1100, 1100)).toEqual({ respecte: true, ecart: 0 });
    expect(comparerAuBudget(1101, 1100)).toEqual({ respecte: false, ecart: 1 });
  });
});
