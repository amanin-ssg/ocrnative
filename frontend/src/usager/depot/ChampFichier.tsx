import { Upload } from "@codegouvfr/react-dsfr/Upload";
import { useId } from "react";
import {
  EXTENSIONS_ACCEPTEES,
  formaterTaille,
  formaterTailleFichier,
  messageFichier,
  type CodeFichier,
} from "./reglesFichier";

export const ID_CHAMP_FICHIER = "fichier";
export const LIBELLE_FICHIER = "Photo ou scan du recto de votre carte";

const CONSEILS = [
  "la carte entière, bords compris",
  "posée à plat",
  "nette et bien éclairée",
  "sans reflet ni doigt sur la carte",
  "le recto seulement",
];

type ChampFichierProps = {
  fichier: File | undefined;
  erreur: CodeFichier | undefined;
  tailleMax: number;
  onChange: (fichier: File | undefined) => void;
};

/**
 * Dépôt du recto (composant DSFR Upload) : consignes avant le choix, nom et taille du fichier
 * choisi, sans aperçu de l'image (RGESN). L'erreur est reliée au champ par react-dsfr.
 */
export function ChampFichier({ fichier, erreur, tailleMax, onChange }: ChampFichierProps) {
  const conseilsId = useId();
  return (
    <>
      <Upload
        label={LIBELLE_FICHIER}
        hint={`Formats acceptés : JPG, PNG ou PDF d'une seule page. Taille maximale : ${formaterTaille(tailleMax)}.`}
        state={erreur === undefined ? "default" : "error"}
        stateRelatedMessage={erreur === undefined ? undefined : messageFichier(erreur, tailleMax)}
        nativeInputProps={{
          id: ID_CHAMP_FICHIER,
          name: ID_CHAMP_FICHIER,
          accept: EXTENSIONS_ACCEPTEES,
          "aria-invalid": erreur === undefined ? undefined : true,
          onChange: (event) => {
            onChange(event.target.files?.[0]);
          },
        }}
      />
      {fichier !== undefined && (
        <p className="fr-mt-2w fr-text--sm" aria-live="polite">
          {`${fichier.name} – ${formaterTailleFichier(fichier.size)}`}
        </p>
      )}
      <p id={conseilsId} className="fr-mt-3w fr-mb-1w">
        Conseils pour la photo ou le scan :
      </p>
      <ul aria-labelledby={conseilsId}>
        {CONSEILS.map((conseil) => (
          <li key={conseil}>{conseil}</li>
        ))}
      </ul>
    </>
  );
}
