import { useState } from "react";
import { validerFichier, type CodeFichier } from "./reglesFichier";

/**
 * Fichier choisi et son erreur. Rien n'est vérifié avant la première tentative d'envoi ;
 * ensuite, chaque nouveau choix est revérifié, pour que l'erreur disparaisse dès qu'un fichier
 * conforme remplace le fichier refusé.
 */
export function useDepotFichier(tailleMax: number) {
  const [fichier, setFichier] = useState<File | undefined>(undefined);
  const [erreur, setErreur] = useState<CodeFichier | undefined>(undefined);
  const [tentatives, setTentatives] = useState(0);

  const choisir = (nouveau: File | undefined) => {
    setFichier(nouveau);
    if (tentatives > 0) setErreur(validerFichier(nouveau, tailleMax));
  };

  /** Contrôles locaux à la tentative d'envoi ; renvoie l'erreur, ou `undefined` si conforme. */
  const verifier = (): CodeFichier | undefined => {
    const trouvee = validerFichier(fichier, tailleMax);
    setErreur(trouvee);
    setTentatives((n) => n + 1);
    return trouvee;
  };

  /** Erreur renvoyée par le serveur pour le fichier envoyé (US-6.5). */
  const signaler = (code: CodeFichier) => {
    setErreur(code);
  };

  return { fichier, erreur, tentatives, choisir, verifier, signaler };
}
