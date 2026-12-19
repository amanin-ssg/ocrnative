import type { DateCalendaire, Horloge } from "../../horloge/Horloge";

const DATE_A_PARIS = new Intl.DateTimeFormat("fr-FR", {
  timeZone: "Europe/Paris",
  year: "numeric",
  month: "numeric",
  day: "numeric",
});

/**
 * Date du jour à Paris, comme le domaine backend, quel que soit le fuseau du navigateur : un
 * usager d'outre-mer, le soir, verrait sinon une carte acceptée ici puis refusée par le backend.
 */
export class HorlogeSysteme implements Horloge {
  aujourdhui(): DateCalendaire {
    const parties = DATE_A_PARIS.formatToParts(new Date());
    const valeur = (type: Intl.DateTimeFormatPartTypes) =>
      Number(parties.find((partie) => partie.type === type)?.value);
    return { annee: valeur("year"), mois: valeur("month"), jour: valeur("day") };
  }
}
