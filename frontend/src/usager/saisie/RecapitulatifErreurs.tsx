import { useEffect, useId, useRef, type MouseEvent } from "react";
import { LIBELLES, type SaisieIdentite } from "./saisieIdentite";
import type { CodeErreur } from "./validation/codes";
import { messageErreur } from "./validation/messages";
import { partiesEnErreur } from "./validation/validationDate";
import { CHAMPS_DANS_L_ORDRE, type Champ, type ErreursSaisie } from "./validation/validerSaisie";

/** Champ à atteindre depuis le lien : le champ texte, ou la première partie fautive d'une date. */
function cible(champ: Champ, code: CodeErreur, saisie: SaisieIdentite): string {
  if (champ === "dateDeNaissance" || champ === "dateExpiration") {
    const [premiere = "jour"] = partiesEnErreur(saisie[champ], code);
    return `${champ}-${premiere}`;
  }
  return champ;
}

type RecapitulatifErreursProps = {
  /** Erreurs et saisie de la dernière soumission : le récapitulatif ne change qu'à la suivante. */
  erreurs: ErreursSaisie;
  saisie: SaisieIdentite;
  /** Numéro de la soumission : le focus revient sur l'alerte à chacune. */
  soumission: number;
};

/**
 * Alerte DSFR en tête du formulaire, qui reçoit le focus (RGAA 7.5, 12.7) : un lien par erreur,
 * dans l'ordre du formulaire, au texte « <libellé> : <message affiché sous le champ> ». Rôle
 * « alert » nommé par son titre (#55), pour être annoncé comme une alerte.
 */
export function RecapitulatifErreurs({ erreurs, saisie, soumission }: RecapitulatifErreursProps) {
  const alerte = useRef<HTMLDivElement>(null);
  const titreId = useId();
  useEffect(() => {
    alerte.current?.focus();
  }, [soumission]);

  const liste = CHAMPS_DANS_L_ORDRE.flatMap((champ) => {
    const code = erreurs[champ];
    return code === undefined ? [] : [{ champ, code, id: cible(champ, code, saisie) }];
  });
  const total = liste.length;

  const allerAuChamp = (id: string) => (event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault();
    const champ = document.getElementById(id);
    // Centré, pour que l'en-tête ne le masque pas et que son libellé reste visible.
    champ?.scrollIntoView({ block: "center" });
    champ?.focus({ preventScroll: true });
  };

  return (
    <div
      ref={alerte}
      tabIndex={-1}
      role="alert"
      aria-labelledby={titreId}
      className="fr-alert fr-alert--error fr-mb-4w"
    >
      <h2 id={titreId} className="fr-alert__title">
        Le formulaire contient {total} {total > 1 ? "erreurs" : "erreur"}
      </h2>
      <ul>
        {liste.map(({ champ, code, id }) => (
          <li key={champ}>
            <a href={`#${id}`} onClick={allerAuChamp(id)}>
              {`${LIBELLES[champ]} : ${messageErreur(champ, code)}`}
            </a>
          </li>
        ))}
      </ul>
    </div>
  );
}
