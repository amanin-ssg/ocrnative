import { useSyncExternalStore } from "react";

/** Point de rupture « md » du DSFR : en dessous, l'aide se replie dans un accordéon. */
const PETIT_ECRAN = "(max-width: 47.99em)";

let cache: { source: unknown; liste: MediaQueryList } | undefined;

/**
 * Une seule MediaQueryList, partagée par l'abonnement et la lecture, créée au premier usage.
 * Elle est recréée si `window.matchMedia` est remplacé (tests qui simulent un petit écran).
 * Sans matchMedia, on considère un grand écran.
 */
function requete(): MediaQueryList | undefined {
  if (typeof window.matchMedia !== "function") return undefined;
  // Seule l'identité de la fonction est comparée : elle n'est jamais appelée détachée.
  // eslint-disable-next-line @typescript-eslint/unbound-method
  const source: unknown = window.matchMedia;
  if (cache?.source !== source) {
    cache = { source, liste: window.matchMedia(PETIT_ECRAN) };
  }
  return cache?.liste;
}

function sAbonner(notifier: () => void) {
  const media = requete();
  media?.addEventListener("change", notifier);
  return () => media?.removeEventListener("change", notifier);
}

/** Vrai sous 768 px de large, mis à jour quand la fenêtre change de taille. */
export function useEstPetitEcran() {
  return useSyncExternalStore(sAbonner, () => requete()?.matches ?? false);
}
