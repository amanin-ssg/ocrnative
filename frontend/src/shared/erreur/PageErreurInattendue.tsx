import { PageErreur } from "./PageErreur";

/**
 * Affichée quand une route échoue (module introuvable après un déploiement,
 * réseau coupé, erreur de rendu). React Router journalise déjà l'erreur.
 */
export function PageErreurInattendue() {
  return (
    <PageErreur
      titre="Erreur inattendue"
      message="Désolé, le service rencontre un problème. Nous travaillons pour le résoudre le plus rapidement possible."
      conseil="Essayez de rafraîchir la page ou réessayez un peu plus tard."
    />
  );
}
