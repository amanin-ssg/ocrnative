-- Suivi de la lecture automatique (#8, US-8.3) : cycle SOUMIS → OCR_EN_COURS → OCR_TERMINE ou OCR_ECHEC,
-- avec relances bornées. Les dossiers déjà déposés ont 0 essai et sont prêts tout de suite.

ALTER TABLE dossier DROP CONSTRAINT dossier_statut_check;
ALTER TABLE dossier ADD CONSTRAINT dossier_statut_check
    CHECK (statut IN ('SOUMIS', 'OCR_EN_COURS', 'OCR_TERMINE', 'OCR_ECHEC'));

ALTER TABLE dossier
    ADD COLUMN essais_ocr              INTEGER     NOT NULL DEFAULT 0 CHECK (essais_ocr >= 0),
    -- instant à partir duquel un dossier SOUMIS peut être lu (celui du dépôt pour le premier essai)
    ADD COLUMN prochaine_tentative_ocr TIMESTAMPTZ,
    -- début et fin du dernier essai
    ADD COLUMN debut_ocr               TIMESTAMPTZ,
    ADD COLUMN fin_ocr                 TIMESTAMPTZ,
    ADD COLUMN cause_echec_ocr         VARCHAR(30)
        CHECK (cause_echec_ocr IN ('DOCUMENT_NON_RECONNU', 'FOURNISSEUR_INDISPONIBLE', 'DELAI_DEPASSE', 'PIECE_INTROUVABLE'));

-- l'instant du dépôt n'était pas gardé : début du jour de dépôt, à Paris
UPDATE dossier SET prochaine_tentative_ocr = soumis_le::timestamp AT TIME ZONE 'Europe/Paris';

-- chaque statut porte exactement les colonnes de son état (SuiviOcr)
ALTER TABLE dossier ADD CONSTRAINT dossier_suivi_ocr_coherent CHECK (
    (statut = 'SOUMIS' AND prochaine_tentative_ocr IS NOT NULL
        AND debut_ocr IS NULL AND fin_ocr IS NULL AND cause_echec_ocr IS NULL)
    OR (statut = 'OCR_EN_COURS' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NULL AND cause_echec_ocr IS NULL)
    OR (statut = 'OCR_TERMINE' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NOT NULL AND cause_echec_ocr IS NULL)
    OR (statut = 'OCR_ECHEC' AND essais_ocr >= 1 AND prochaine_tentative_ocr IS NULL
        AND debut_ocr IS NOT NULL AND fin_ocr IS NOT NULL AND cause_echec_ocr IS NOT NULL));

-- réservation des dossiers prêts, les plus anciens d'abord
CREATE INDEX dossier_pret_a_lire ON dossier (statut, prochaine_tentative_ocr);

-- Valeurs lues d'un dossier OCR_TERMINE : pour chaque champ, son état et le texte brut (seulement s'il est LUE).
CREATE TABLE lecture_ocr (
    dossier_id                UUID        PRIMARY KEY REFERENCES dossier (id),
    nom_de_naissance_etat     VARCHAR(9)  NOT NULL CHECK (nom_de_naissance_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    nom_de_naissance_texte    TEXT,
    prenoms_etat              VARCHAR(9)  NOT NULL CHECK (prenoms_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    prenoms_texte             TEXT,
    date_de_naissance_etat    VARCHAR(9)  NOT NULL CHECK (date_de_naissance_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    date_de_naissance_texte   TEXT,
    lieu_de_naissance_etat    VARCHAR(9)  NOT NULL CHECK (lieu_de_naissance_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    lieu_de_naissance_texte   TEXT,
    numero_document_etat      VARCHAR(9)  NOT NULL CHECK (numero_document_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    numero_document_texte     TEXT,
    date_expiration_etat      VARCHAR(9)  NOT NULL CHECK (date_expiration_etat IN ('LUE', 'ABSENTE', 'ILLISIBLE')),
    date_expiration_texte     TEXT,
    CONSTRAINT lecture_ocr_texte_si_lue CHECK (
        (nom_de_naissance_etat = 'LUE') = (nom_de_naissance_texte IS NOT NULL)
        AND (prenoms_etat = 'LUE') = (prenoms_texte IS NOT NULL)
        AND (date_de_naissance_etat = 'LUE') = (date_de_naissance_texte IS NOT NULL)
        AND (lieu_de_naissance_etat = 'LUE') = (lieu_de_naissance_texte IS NOT NULL)
        AND (numero_document_etat = 'LUE') = (numero_document_texte IS NOT NULL)
        AND (date_expiration_etat = 'LUE') = (date_expiration_texte IS NOT NULL))
);
