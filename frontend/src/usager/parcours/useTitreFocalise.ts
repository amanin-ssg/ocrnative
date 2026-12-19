import { useEffect, useRef } from "react";
import { useLocation } from "react-router";

/** État de navigation posé par le parcours quand il change d'étape. */
export const CHANGEMENT_D_ETAPE = { focaliserTitre: true } as const;

/**
 * Focalise le titre de la page quand on y arrive par un changement d'étape du parcours, pour
 * l'annoncer au lecteur d'écran et repartir du titre au clavier (RGAA 12.7). Une arrivée
 * directe garde le focus en haut de page, devant les liens d'évitement.
 */
export function useTitreFocalise<T extends HTMLElement>() {
  const titre = useRef<T>(null);
  const { state } = useLocation() as { state: unknown };
  const demande = typeof state === "object" && state !== null && "focaliserTitre" in state;
  useEffect(() => {
    if (demande) titre.current?.focus();
  }, [demande]);
  return titre;
}
