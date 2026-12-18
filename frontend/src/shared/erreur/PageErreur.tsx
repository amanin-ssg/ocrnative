import { Button } from "@codegouvfr/react-dsfr/Button";
import { PageTitle } from "../page/PageTitle";

type PageErreurProps = {
  titre: string;
  /** Mention discrète au-dessus du message, ex. « Erreur 404 ». */
  code?: string;
  message: string;
  conseil: string;
};

/** Gabarit DSFR des pages d'erreur, affiché dans la mise en page commune. */
export function PageErreur({ titre, code, message, conseil }: PageErreurProps) {
  return (
    <>
      <PageTitle>{titre}</PageTitle>
      <h1>{titre}</h1>
      {code && <p className="fr-text--sm fr-mb-3w">{code}</p>}
      <p className="fr-text--lead fr-mb-3w">{message}</p>
      <p className="fr-text--sm fr-mb-5w">{conseil}</p>
      <Button linkProps={{ to: "/usager" }}>Retour à l'accueil</Button>
    </>
  );
}
