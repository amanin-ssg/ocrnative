import { Footer } from "@codegouvfr/react-dsfr/Footer";
import { Header } from "@codegouvfr/react-dsfr/Header";
import { SkipLinks } from "@codegouvfr/react-dsfr/SkipLinks";
import { Outlet, useMatch } from "react-router";
import { IndicateurService } from "../sante/IndicateurService";

const brandTop = (
  <>
    République
    <br />
    Française
  </>
);

const CONTENU = "contenu";
const PIED_DE_PAGE = "pied-de-page";

const homeLinkProps = { to: "/", title: "Accueil - OcérisationNative" };

/** Mise en page commune : en-tête, contenu principal et pied de page DSFR. */
export function Layout() {
  const usagerActif = useMatch("/usager/*") !== null;
  const agentActif = useMatch("/agent/*") !== null;

  return (
    <>
      <SkipLinks
        links={[
          { label: "Contenu", anchor: `#${CONTENU}` },
          { label: "Pied de page", anchor: `#${PIED_DE_PAGE}` },
        ]}
      />
      <Header
        brandTop={brandTop}
        serviceTitle="OcérisationNative"
        serviceTagline="Vérification de pièces d'identité"
        homeLinkProps={homeLinkProps}
        navigation={[
          { text: "Espace usager", linkProps: { to: "/usager" }, isActive: usagerActif },
          { text: "Espace agent", linkProps: { to: "/agent" }, isActive: agentActif },
        ]}
      />
      {/* Sous l'en-tête plutôt que dans ses accès rapides, que le DSFR rend deux fois
          (bureau et menu mobile) : une seule zone annoncée aux lecteurs d'écran. */}
      <div className="fr-container fr-pt-2w">
        <IndicateurService />
      </div>
      <main id={CONTENU} className="fr-container fr-py-6w" tabIndex={-1}>
        <Outlet />
      </main>
      <Footer
        id={PIED_DE_PAGE}
        brandTop={brandTop}
        homeLinkProps={homeLinkProps}
        accessibility="non compliant"
        contentDescription="Démonstrateur de vérification de pièces d'identité par océrisation."
      />
    </>
  );
}
