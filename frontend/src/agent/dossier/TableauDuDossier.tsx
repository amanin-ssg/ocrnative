import type { DetailDossier, LigneDuDossier } from "../../shared/dossiers/ConsultationDossier";
import { LIBELLES_CHAMP, LIBELLES_MOTIF, libelleDOrigine } from "./libellesDuDetail";

/** Liseré rouge à gauche de la ligne en écart, en plus de l'icône, du mot et du gras. */
const LISERE_ECART = { boxShadow: "inset 4px 0 0 0 var(--border-plain-error)" } as const;

/**
 * Tableau DSFR qui défile seul dans son cadre en 320 px (cf. TableauDossiers). Sans lien dans
 * les lignes, le cadre doit être atteignable au clavier pour défiler, et nommé (#125, RGAA 7.3).
 */
function CadreDeTableau({ nom, children }: { nom: string; children: React.ReactNode }) {
  return (
    <div className="fr-table fr-mb-2w">
      <div className="fr-table__wrapper">
        <div
          className="fr-table__container"
          style={{ position: "relative" }}
          tabIndex={0}
          role="region"
          aria-label={nom}
        >
          <div className="fr-table__content">
            <table>{children}</table>
          </div>
        </div>
      </div>
    </div>
  );
}

/** Comparaison figée (#9) : saisie de l'usager, texte brut lu, résultat. */
export function TableauDeComparaison({ champs }: { champs: DetailDossier["champs"] }) {
  return (
    <CadreDeTableau nom="Comparaison des informations">
      <caption>
        Comparaison des informations
        <span className="fr-text--sm fr-text--regular" style={{ display: "block" }}>
          Saisie de l'usager et lecture automatique de la carte, figées à la fin de la lecture
        </span>
      </caption>
      <thead>
        <tr>
          <th scope="col">Champ</th>
          <th scope="col">Saisie de l'usager</th>
          <th scope="col">Lu sur la carte</th>
          <th scope="col">Résultat</th>
        </tr>
      </thead>
      <tbody>
        {champs.map((ligne) => (
          <LigneDeComparaison key={ligne.champ} ligne={ligne} />
        ))}
      </tbody>
    </CadreDeTableau>
  );
}

function LigneDeComparaison({ ligne }: { ligne: LigneDuDossier }) {
  const ecart = ligne.verdict === "EN_ERREUR";
  return (
    <tr>
      <th
        scope="row"
        className={ecart ? "fr-text--bold" : undefined}
        style={ecart ? LISERE_ECART : undefined}
      >
        {LIBELLES_CHAMP[ligne.champ]}
      </th>
      <td>{ligne.valeurSaisie}</td>
      <td>{ligne.valeurLue ?? <em className="fr-text-mention--grey">Non lu</em>}</td>
      <td>
        <Resultat ligne={ligne} />
      </td>
    </tr>
  );
}

function Resultat({ ligne: { verdict, motif } }: { ligne: LigneDuDossier }) {
  if (verdict === "CONFORME") {
    return (
      <span style={{ color: "var(--text-default-success)", whiteSpace: "nowrap" }}>
        <span className="fr-icon-checkbox-circle-fill fr-icon--sm fr-mr-1v" aria-hidden="true" />
        Conforme
      </span>
    );
  }
  return (
    <span className="fr-text--bold" style={{ color: "var(--text-default-error)" }}>
      <span className="fr-icon-error-fill fr-icon--sm fr-mr-1v" aria-hidden="true" />
      Écart
      {motif !== null && (
        <span
          className="fr-text--xs fr-text--regular"
          style={{ display: "block", color: "var(--text-mention-grey)" }}
        >
          {LIBELLES_MOTIF[motif]}
        </span>
      )}
    </span>
  );
}

/** Sans comparaison : les seules saisies de l'usager. */
export function TableauDesSaisies({ champs }: { champs: DetailDossier["champs"] }) {
  return (
    <CadreDeTableau nom="Informations saisies par l'usager">
      <caption>Informations saisies par l'usager</caption>
      <thead>
        <tr>
          <th scope="col">Champ</th>
          <th scope="col">Saisie de l'usager</th>
        </tr>
      </thead>
      <tbody>
        {champs.map((ligne) => (
          <tr key={ligne.champ}>
            <th scope="row">{LIBELLES_CHAMP[ligne.champ]}</th>
            <td>{ligne.valeurSaisie}</td>
          </tr>
        ))}
      </tbody>
    </CadreDeTableau>
  );
}

/**
 * Dossier validé, en lecture seule (US-12.5) : saisie, lecture et comparaison sont conservées,
 * avec la valeur retenue et son origine. Sans comparaison, ni lecture ni résultat.
 */
export function TableauDesValeursRetenues({ dossier }: { dossier: DetailDossier }) {
  const { comparee } = dossier;
  return (
    <CadreDeTableau nom="Valeurs retenues">
      <caption>
        Valeurs retenues
        <span className="fr-text--sm fr-text--regular" style={{ display: "block" }}>
          Saisie, lecture et correction sont conservées
        </span>
      </caption>
      <thead>
        <tr>
          <th scope="col">Champ</th>
          <th scope="col">Saisie de l'usager</th>
          {comparee && <th scope="col">Lu sur la carte</th>}
          {comparee && <th scope="col">Comparaison</th>}
          <th scope="col">Valeur retenue</th>
        </tr>
      </thead>
      <tbody>
        {dossier.champs.map((ligne) => (
          <tr key={ligne.champ}>
            <th scope="row">{LIBELLES_CHAMP[ligne.champ]}</th>
            <td>{ligne.valeurSaisie}</td>
            {comparee && (
              <td>{ligne.valeurLue ?? <em className="fr-text-mention--grey">Non lu</em>}</td>
            )}
            {comparee && (
              <td>
                <Resultat ligne={ligne} />
              </td>
            )}
            <td>
              <strong>{ligne.valeurRetenue}</strong>
              {ligne.origine !== null && (
                <span
                  className="fr-text--xs"
                  style={{ display: "block", color: "var(--text-mention-grey)", margin: 0 }}
                >
                  {libelleDOrigine(ligne, ligne.origine)}
                </span>
              )}
            </td>
          </tr>
        ))}
      </tbody>
    </CadreDeTableau>
  );
}
