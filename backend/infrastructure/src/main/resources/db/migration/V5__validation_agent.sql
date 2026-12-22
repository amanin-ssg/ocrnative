-- Validation par l'agent (#12, US-12.2) : statut VALIDE, instant de validation et valeurs retenues.
-- La saisie (dossier), la lecture (lecture_ocr) et la comparaison (comparaison_champ) ne sont jamais réécrites :
-- un dossier validé garde ses colonnes de lecture, et sa cause d'échec s'il a été validé en contrôle manuel.

ALTER TABLE dossier DROP CONSTRAINT dossier_statut_check;
ALTER TABLE dossier ADD CONSTRAINT dossier_statut_check
    CHECK (statut IN ('SOUMIS', 'OCR_EN_COURS', 'OCR_TERMINE', 'OCR_ECHEC', 'VALIDE'));

ALTER TABLE dossier ADD COLUMN valide_le TIMESTAMPTZ;

ALTER TABLE dossier DROP CONSTRAINT dossier_suivi_ocr_coherent;
ALTER TABLE dossier ADD CONSTRAINT dossier_suivi_ocr_coherent CHECK (
    (statut = 'SOUMIS' AND prochaine_tentative_ocr IS NOT NULL
        AND debut_ocr IS NULL AND fin_ocr IS NULL AND cause_echec_ocr IS NULL AND valide_le IS NULL)
    OR (statut = 'OCR_EN_COURS' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NULL AND cause_echec_ocr IS NULL AND valide_le IS NULL)
    OR (statut = 'OCR_TERMINE' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NOT NULL AND cause_echec_ocr IS NULL AND valide_le IS NULL)
    OR (statut = 'OCR_ECHEC' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NOT NULL AND cause_echec_ocr IS NOT NULL AND valide_le IS NULL)
    -- validé après sa lecture (sans cause) ou après son échec (cause gardée)
    OR (statut = 'VALIDE' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NOT NULL AND valide_le IS NOT NULL));

-- Valeur retenue par l'agent pour chacun des 6 champs comparés d'un dossier VALIDE, écrite avec le statut.
CREATE TABLE valeur_retenue (
    dossier_id       UUID        NOT NULL REFERENCES dossier (id),
    champ            VARCHAR(20) NOT NULL CHECK (champ IN ('nomDeNaissance', 'prenoms', 'dateDeNaissance',
                                                            'lieuDeNaissance', 'numeroDocument', 'dateExpiration')),
    -- ordre du formulaire, de 1 à 6
    ordre            SMALLINT    NOT NULL CHECK (ordre BETWEEN 1 AND 6),
    origine          VARCHAR(10) NOT NULL CHECK (origine IN ('SAISIE', 'LECTURE', 'CORRECTION')),
    -- valeur normalisée comme une saisie ; dates au format jj/mm/aaaa
    valeur           TEXT        NOT NULL,
    -- ce que l'agent a tapé, pour une correction seulement (dates : jour/mois/année)
    correction_brute TEXT,
    PRIMARY KEY (dossier_id, champ),
    CONSTRAINT valeur_retenue_ordre_unique UNIQUE (dossier_id, ordre),
    CONSTRAINT valeur_retenue_brute_si_correction CHECK ((origine = 'CORRECTION') = (correction_brute IS NOT NULL))
);
