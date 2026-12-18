import { useSyncExternalStore } from "react";

/** Point de rupture « md » du DSFR : en dessous, l'aide se replie dans un accordéon. */
const PETIT_ECRAN = "(max-width: 47.99em)";

function requete() {
  // jsdom n'implémente pas matchMedia : grand écran par défaut.
  return typeof window.matchMedia === "function" ? window.matchMedia(PETIT_ECRAN) : undefined;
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
