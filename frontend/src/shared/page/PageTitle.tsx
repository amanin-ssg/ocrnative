const APPLICATION_NAME = "OcérisationNative";

/** Titre de l'onglet, sous la forme « <espace> - OcérisationNative » (RGAA 8.6). */
export function PageTitle({ children }: { children: string }) {
  return <title>{`${children} - ${APPLICATION_NAME}`}</title>;
}

// TEMPORAIRE (test négatif US-3.6) : erreur de type volontaire, retirée par le commit suivant.
export const erreurVolontaire: number = "pas un nombre";
