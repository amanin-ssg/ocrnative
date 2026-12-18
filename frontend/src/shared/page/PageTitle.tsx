const APPLICATION_NAME = "OcérisationNative";

/** Titre de l'onglet, sous la forme « <espace> - OcérisationNative » (RGAA 8.6). */
export function PageTitle({ children }: { children: string }) {
  return <title>{`${children} - ${APPLICATION_NAME}`}</title>;
}
