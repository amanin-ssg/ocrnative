/** État de navigation posé par la liste : l'adresse de la liste, avec son filtre. */
export type RetourALaListe = { retour: string };

export function adresseDeRetour(state: unknown): string {
  if (typeof state === "object" && state !== null && "retour" in state) {
    const { retour } = state;
    if (typeof retour === "string" && /^\/agent(\?|$)/.test(retour)) return retour;
  }
  return "/agent";
}
