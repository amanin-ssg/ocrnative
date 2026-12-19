/**
 * Contrôle du budget de poids de la page usager, après `npm run build` (US-5.6) :
 * `node scripts/budget/verifier-budget.ts`. Échoue (code 1) au-delà du seuil, fixé au poids du
 * premier build mesuré + 10 % (arbitrage du business owner), dans budget-poids.json.
 */
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { comparerAuBudget, poidsTransfere, ressourcesDeLaPageUsager } from "./poids.ts";

const racine = join(import.meta.dirname, "..", "..");
const dist = join(racine, "dist");
const budget = JSON.parse(readFileSync(join(import.meta.dirname, "budget-poids.json"), "utf8")) as {
  premierBuild: number;
  seuil: number;
};

const ressources = ressourcesDeLaPageUsager(
  readFileSync(join(dist, "index.html"), "utf8"),
  readdirSync(join(dist, "assets")),
);
let total = 0;
for (const ressource of ressources) {
  const poids = poidsTransfere(readFileSync(join(dist, ressource)));
  total += poids;
  console.log(`${String(poids).padStart(9)} o  ${ressource}`);
}

const ko = (octets: number) => `${(octets / 1024).toFixed(1)} Ko`;
const { respecte, ecart } = comparerAuBudget(total, budget.seuil);
console.log(
  `Page usager : ${ko(total)} transférés, seuil ${ko(budget.seuil)} ` +
    `(premier build ${ko(budget.premierBuild)} + 10 %).`,
);
if (!respecte) {
  console.error(`Budget de poids dépassé de ${ko(ecart)}.`);
  process.exit(1);
}
