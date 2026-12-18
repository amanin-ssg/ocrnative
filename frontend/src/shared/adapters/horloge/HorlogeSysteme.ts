import type { DateCalendaire, Horloge } from "../../horloge/Horloge";

/** Date du jour du navigateur, dans le fuseau de l'usager. */
export class HorlogeSysteme implements Horloge {
  aujourdhui(): DateCalendaire {
    const maintenant = new Date();
    return {
      annee: maintenant.getFullYear(),
      mois: maintenant.getMonth() + 1,
      jour: maintenant.getDate(),
    };
  }
}
