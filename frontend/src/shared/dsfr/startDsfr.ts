import { startReactDsfr } from "@codegouvfr/react-dsfr/spa";
import { Link } from "react-router";

declare module "@codegouvfr/react-dsfr/spa" {
  interface RegisterLink {
    Link: typeof Link;
  }
}

/** Branche le DSFR sur les liens de React Router (application et tests). */
export function startDsfr() {
  startReactDsfr({ defaultColorScheme: "system", Link });
}
