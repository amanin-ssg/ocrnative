import { Footer } from "@codegouvfr/react-dsfr/Footer";
import { Header } from "@codegouvfr/react-dsfr/Header";
import { Outlet } from "react-router";

const brandTop = (
  <>
    République
    <br />
    Française
  </>
);

const homeLinkProps = { to: "/", title: "Accueil - OcérisationNative" };

/** Mise en page commune : en-tête, contenu principal et pied de page DSFR. */
export function Layout() {
  return (
    <>
      <Header
        brandTop={brandTop}
        serviceTitle="OcérisationNative"
        serviceTagline="Vérification de pièces d'identité"
        homeLinkProps={homeLinkProps}
      />
      <main id="contenu" className="fr-container fr-py-6w" tabIndex={-1}>
        <Outlet />
      </main>
      <Footer
        brandTop={brandTop}
        homeLinkProps={homeLinkProps}
        accessibility="non compliant"
        contentDescription="Démonstrateur de vérification de pièces d'identité par océrisation."
      />
    </>
  );
}
