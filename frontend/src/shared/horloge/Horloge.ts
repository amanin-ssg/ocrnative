/** Date du calendrier, sans heure ni fuseau : mois de 1 à 12. */
export type DateCalendaire = {
  annee: number;
  mois: number;
  jour: number;
};

/** Port : la date du jour, injectée pour des règles et des tests déterministes. */
export type Horloge = {
  aujourdhui(): DateCalendaire;
};
