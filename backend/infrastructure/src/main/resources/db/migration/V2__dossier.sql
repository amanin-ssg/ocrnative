-- Dossiers déposés par l'usager (#6, US-6.2) : identité brute et normalisée, métadonnées de la pièce.

-- Compteur annuel des numéros OCR-AAAA-NNNNNN : la ligne de l'année est verrouillée le temps de l'incrément,
-- donc deux dépôts simultanés n'obtiennent jamais le même numéro.
CREATE TABLE compteur_numero_dossier (
    annee   INTEGER PRIMARY KEY CHECK (annee BETWEEN 1000 AND 9999),
    dernier INTEGER NOT NULL CHECK (dernier BETWEEN 1 AND 999999)
);

CREATE TABLE dossier (
    id                            UUID PRIMARY KEY,
    annee                         INTEGER      NOT NULL,
    sequence                      INTEGER      NOT NULL,
    numero                        VARCHAR(15)  NOT NULL GENERATED ALWAYS AS
                                      ('OCR-' || lpad(annee::text, 4, '0') || '-' || lpad(sequence::text, 6, '0')) STORED,
    statut                        VARCHAR(20)  NOT NULL CHECK (statut IN ('SOUMIS')),
    soumis_le                     DATE         NOT NULL,

    -- identité : valeur brute saisie (trace, #12) et valeur normalisée
    nom_de_naissance_brut         TEXT         NOT NULL,
    nom_de_naissance              VARCHAR(100) NOT NULL,
    nom_d_usage_brut              TEXT,
    nom_d_usage                   VARCHAR(100),
    prenoms_brut                  TEXT         NOT NULL,
    prenoms                       VARCHAR(100) NOT NULL,
    date_de_naissance_jour_brut   TEXT         NOT NULL,
    date_de_naissance_mois_brut   TEXT         NOT NULL,
    date_de_naissance_annee_brut  TEXT         NOT NULL,
    date_de_naissance             DATE         NOT NULL,
    lieu_de_naissance_brut        TEXT         NOT NULL,
    lieu_de_naissance             VARCHAR(100) NOT NULL,
    numero_document_brut          TEXT         NOT NULL,
    numero_document               CHAR(9)      NOT NULL,
    date_expiration_jour_brut     TEXT         NOT NULL,
    date_expiration_mois_brut     TEXT         NOT NULL,
    date_expiration_annee_brut    TEXT         NOT NULL,
    date_expiration               DATE         NOT NULL,

    -- pièce jointe : le fichier est sur disque, nommé par l'UUID du dossier
    piece_type                    VARCHAR(4)   NOT NULL CHECK (piece_type IN ('JPEG', 'PNG', 'PDF')),
    piece_taille                  BIGINT       NOT NULL CHECK (piece_taille > 0),
    piece_nombre_de_pages         INTEGER      NOT NULL CHECK (piece_nombre_de_pages >= 1),
    piece_empreinte_sha256        CHAR(64)     NOT NULL,
    piece_reference               TEXT         NOT NULL,

    CONSTRAINT dossier_numero_unique UNIQUE (annee, sequence),
    CONSTRAINT dossier_nom_d_usage_complet CHECK ((nom_d_usage IS NULL) = (nom_d_usage_brut IS NULL)),
    CONSTRAINT dossier_expiration_apres_naissance CHECK (date_expiration > date_de_naissance)
);

CREATE UNIQUE INDEX dossier_numero ON dossier (numero);
