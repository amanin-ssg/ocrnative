-- Comparaison de la saisie et de la lecture (#9, US-9.3) : 6 lignes par dossier OCR_TERMINE, écrites dans la même
-- requête que la lecture. Un dossier OCR_ECHEC n'en a pas. Le nombre de champs en erreur se déduit de cette table.
-- Les dossiers lus avant cette version sont comparés par rattrapage, au cycle de traitement suivant.
CREATE TABLE comparaison_champ (
    dossier_id    UUID        NOT NULL REFERENCES dossier (id),
    champ         VARCHAR(20) NOT NULL CHECK (champ IN ('nomDeNaissance', 'prenoms', 'dateDeNaissance',
                                                         'lieuDeNaissance', 'numeroDocument', 'dateExpiration')),
    -- ordre du formulaire, de 1 à 6
    ordre         SMALLINT    NOT NULL CHECK (ordre BETWEEN 1 AND 6),
    -- valeur normalisée à la saisie (#40), telle qu'affichée à l'usager ; dates au format jj/mm/aaaa
    valeur_saisie TEXT        NOT NULL,
    -- texte brut lu ; NULL si le champ est absent ou illisible
    valeur_lue    TEXT,
    verdict       VARCHAR(9)  NOT NULL CHECK (verdict IN ('CONFORME', 'EN_ERREUR')),
    motif         VARCHAR(22) CHECK (motif IN ('VALEURS_DIFFERENTES', 'NON_LU_ABSENT', 'NON_LU_ILLISIBLE',
                                               'DATE_NON_INTERPRETABLE')),
    PRIMARY KEY (dossier_id, champ),
    CONSTRAINT comparaison_champ_ordre_unique UNIQUE (dossier_id, ordre),
    CONSTRAINT comparaison_champ_motif_si_erreur CHECK ((verdict = 'EN_ERREUR') = (motif IS NOT NULL)),
    CONSTRAINT comparaison_champ_lue_sauf_non_lu CHECK (
        (valeur_lue IS NULL) = (motif IS NOT NULL AND motif IN ('NON_LU_ABSENT', 'NON_LU_ILLISIBLE')))
);
