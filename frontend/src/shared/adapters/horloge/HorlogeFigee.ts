import type { DateCalendaire, Horloge } from "../../horloge/Horloge";

/** Horloge arrêtée sur une date : tests et table commune des règles (18/12/2026). */
export class HorlogeFigee implements Horloge {
  private readonly date: DateCalendaire;

  constructor(date: DateCalendaire) {
    this.date = date;
  }

  aujourdhui(): DateCalendaire {
    return this.date;
  }
}
