import { useCallback, useState, useSyncExternalStore } from "react";

/** Point de rupture « md » du DSFR : en dessous, l'aide se replie dans un accordéon. */
const PETIT_ECRAN = "(max-width: 47.99em)";

/**
 * Vrai sous 768 px de large, mis à jour quand la fenêtre change de taille. Une MediaQueryList
 * par composant, partagée par l'abonnement et la lecture ; sans matchMedia, grand écran.
 */
export function useEstPetitEcran() {
  const [liste] = useState(() =>
    typeof window.matchMedia === "function" ? window.matchMedia(PETIT_ECRAN) : undefined,
  );
  const sAbonner = useCallback(
    (notifier: () => void) => {
      liste?.addEventListener("change", notifier);
      return () => liste?.removeEventListener("change", notifier);
    },
    [liste],
  );
  return useSyncExternalStore(sAbonner, () => liste?.matches ?? false);
}
