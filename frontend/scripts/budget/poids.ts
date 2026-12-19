import { gzipSync } from "node:zlib";

/** Seuil de compression et niveau de gzip de nginx (nginx/default.conf.template). */
const GZIP_TAILLE_MINIMALE = 1024;
const GZIP_NIVEAU = 1;

/**
 * Ressources chargées à l'ouverture de la page usager, chemins relatifs à `dist/` :
 * index.html, les feuilles de style et scripts qu'il référence (hors icônes et manifeste),
 * puis les autres morceaux JS et CSS du build, sauf ceux réservés à l'espace agent (chargé à
 * la demande, reconnu au préfixe « AgentPage- » de son morceau : si Vite le découpait un jour
 * en plusieurs morceaux, les autres seraient comptés ici, d'où un dépassement soudain). Les images et polices, chargées selon l'affichage, ne sont pas comptées.
 */
export function ressourcesDeLaPageUsager(indexHtml: string, assets: readonly string[]): string[] {
  const references = [
    ...indexHtml.matchAll(/<link[^>]*rel="stylesheet"[^>]*href="\/([^"?]+)/g),
    ...indexHtml.matchAll(/<script[^>]*src="\/([^"?]+)/g),
  ].map(([, chemin]) => chemin);
  const ordre = (chemin: string) => indexHtml.indexOf(`/${chemin}`);
  const deIndex = references.sort((a, b) => ordre(a) - ordre(b));
  const autres = assets
    .filter((fichier) => /\.(js|css)$/.test(fichier) && !fichier.startsWith("AgentPage-"))
    .map((fichier) => `assets/${fichier}`)
    .filter((chemin) => !deIndex.includes(chemin));
  return ["index.html", ...deIndex, ...autres];
}

/** Octets transférés par nginx : gzip niveau 1 à partir de 1024 octets, sinon tels quels. */
export function poidsTransfere(contenu: Buffer): number {
  if (contenu.length < GZIP_TAILLE_MINIMALE) return contenu.length;
  return gzipSync(contenu, { level: GZIP_NIVEAU }).length;
}

export function comparerAuBudget(
  poids: number,
  seuil: number,
): { respecte: boolean; ecart: number } {
  return { respecte: poids <= seuil, ecart: Math.max(0, poids - seuil) };
}
