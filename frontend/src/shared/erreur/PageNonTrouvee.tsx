import { PageErreur } from "./PageErreur";

export function PageNonTrouvee() {
  return (
    <PageErreur
      titre="Page non trouvée"
      code="Erreur 404"
      message="La page que vous cherchez est introuvable. Excusez-nous pour la gêne occasionnée."
      conseil="Si vous avez tapé l'adresse web dans le navigateur, vérifiez qu'elle est correcte. La page n'est peut-être plus disponible."
    />
  );
}
