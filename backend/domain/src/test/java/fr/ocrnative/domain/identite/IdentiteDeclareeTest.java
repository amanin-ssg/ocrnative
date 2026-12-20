package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import fr.ocrnative.domain.Horloge;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static fr.ocrnative.domain.saisie.Champ.DATE_EXPIRATION;
import static fr.ocrnative.domain.saisie.Champ.NUMERO_DOCUMENT;
import static fr.ocrnative.domain.saisie.Champ.PRENOMS;
import static fr.ocrnative.domain.saisie.CodeErreur.DOCUMENT_EXPIRE;
import static fr.ocrnative.domain.saisie.CodeErreur.FORMAT_NUMERO_DOCUMENT;
import static fr.ocrnative.domain.saisie.CodeErreur.OBLIGATOIRE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentiteDeclareeTest {

    private static final Horloge LE_18_DECEMBRE_2026 = () -> Instant.parse("2026-12-18T12:00:00Z");

    private static SaisieIdentite saisieConforme() {
        return new SaisieIdentite(
                "  Dupont-Moreau ",
                null,
                "Marie,   Louise",
                new SaisieDate("14", "7", "1990"),
                "Lyon (69)",
                " ab12 cd345 ",
                new SaisieDate("03", "05", "2033"));
    }

    @Test
    void une_saisie_conforme_donne_une_identite_au_numero_normalise_en_majuscules_sans_espace() {
        ResultatValidation resultat = IdentiteDeclaree.valider(saisieConforme(), LE_18_DECEMBRE_2026);

        assertThat(resultat).isInstanceOf(ResultatValidation.Valide.class);
        IdentiteDeclaree identite = ((ResultatValidation.Valide) resultat).identite();
        assertThat(identite.numeroDocument().valeur()).isEqualTo("AB12CD345");
    }

    @Test
    void la_valeur_brute_saisie_est_conservee_a_cote_de_la_valeur_normalisee() {
        IdentiteDeclaree identite = valide(saisieConforme());

        assertThat(identite.numeroDocument().brute()).isEqualTo(" ab12 cd345 ");
        assertThat(identite.nomDeNaissance().brute()).isEqualTo("  Dupont-Moreau ");
        assertThat(identite.nomDeNaissance().valeur()).isEqualTo("Dupont-Moreau");
        assertThat(identite.prenoms().brute()).isEqualTo("Marie,   Louise");
        assertThat(identite.prenoms().valeur()).isEqualTo("Marie, Louise");
        assertThat(identite.lieuDeNaissance().valeur()).isEqualTo("Lyon (69)");
        assertThat(identite.dateDeNaissance().brute()).isEqualTo(new SaisieDate("14", "7", "1990"));
        assertThat(identite.dateDeNaissance().valeur()).isEqualTo(LocalDate.of(1990, 7, 14));
        assertThat(identite.dateExpiration().valeur()).isEqualTo(LocalDate.of(2033, 5, 3));
    }

    @Test
    void le_nom_d_usage_est_facultatif() {
        assertThat(valide(saisieConforme()).nomDUsage()).isEmpty();
    }

    @Test
    void le_nom_d_usage_renseigne_est_conserve() {
        SaisieIdentite saisie = saisieConforme();
        SaisieIdentite avecNomDUsage = new SaisieIdentite(saisie.nomDeNaissance(), " Martin  Durand ", saisie.prenoms(),
                saisie.dateDeNaissance(), saisie.lieuDeNaissance(), saisie.numeroDocument(), saisie.dateExpiration());

        NomDUsage nomDUsage = valide(avecNomDUsage).nomDUsage().orElseThrow();
        assertThat(nomDUsage.brute()).isEqualTo(" Martin  Durand ");
        assertThat(nomDUsage.valeur()).isEqualTo("Martin Durand");
    }

    @Test
    void toutes_les_erreurs_sont_renvoyees_et_pas_seulement_la_premiere() {
        SaisieIdentite saisie = saisieConforme();
        SaisieIdentite fautive = new SaisieIdentite(saisie.nomDeNaissance(), saisie.nomDUsage(), "",
                saisie.dateDeNaissance(), saisie.lieuDeNaissance(), "AB12", new SaisieDate("17", "12", "2026"));

        ResultatValidation resultat = IdentiteDeclaree.valider(fautive, LE_18_DECEMBRE_2026);

        assertThat(resultat).isInstanceOf(ResultatValidation.Invalide.class);
        assertThat(((ResultatValidation.Invalide) resultat).erreurs()).containsExactly(
                new ErreurDeSaisie(PRENOMS, OBLIGATOIRE),
                new ErreurDeSaisie(NUMERO_DOCUMENT, FORMAT_NUMERO_DOCUMENT),
                new ErreurDeSaisie(DATE_EXPIRATION, DOCUMENT_EXPIRE));
    }

    @Test
    void une_saisie_entierement_absente_signale_chaque_champ_obligatoire() {
        SaisieIdentite vide = new SaisieIdentite(null, null, null, null, null, null, null);

        ResultatValidation resultat = IdentiteDeclaree.valider(vide, LE_18_DECEMBRE_2026);

        assertThat(((ResultatValidation.Invalide) resultat).erreurs()).containsExactly(
                new ErreurDeSaisie(Champ.NOM_DE_NAISSANCE, OBLIGATOIRE),
                new ErreurDeSaisie(PRENOMS, OBLIGATOIRE),
                new ErreurDeSaisie(Champ.DATE_DE_NAISSANCE, OBLIGATOIRE),
                new ErreurDeSaisie(Champ.LIEU_DE_NAISSANCE, OBLIGATOIRE),
                new ErreurDeSaisie(NUMERO_DOCUMENT, OBLIGATOIRE),
                new ErreurDeSaisie(DATE_EXPIRATION, OBLIGATOIRE));
    }

    @Test
    void un_nom_saisi_en_accents_combinants_est_normalise_en_nfc() {
        SaisieIdentite saisie = saisieConforme();
        String heloiseNfd = "He\u0301loi\u0308se";
        SaisieIdentite enNfd = new SaisieIdentite(heloiseNfd, saisie.nomDUsage(), saisie.prenoms(),
                saisie.dateDeNaissance(), saisie.lieuDeNaissance(), saisie.numeroDocument(), saisie.dateExpiration());

        NomDeNaissance nom = valide(enNfd).nomDeNaissance();

        assertThat(nom.brute()).isEqualTo(heloiseNfd);
        assertThat(nom.valeur()).isEqualTo("H\u00e9lo\u00efse");
    }

    @Test
    void une_identite_ne_peut_pas_etre_assemblee_avec_une_expiration_avant_la_naissance() {
        IdentiteDeclaree identite = valide(saisieConforme());
        Horloge en2040 = () -> Instant.parse("2040-01-01T12:00:00Z");
        ResultatValidation autreValidation = IdentiteDeclaree.valider(new SaisieIdentite("Dupont", null, "Marie",
                new SaisieDate("01", "01", "2035"), "Lyon (69)", "AB12CD345", new SaisieDate("01", "01", "2050")), en2040);
        DateDeNaissance neeEn2035 = ((ResultatValidation.Valide) autreValidation).identite().dateDeNaissance();

        assertThatThrownBy(() -> new IdentiteDeclaree(identite.nomDeNaissance(), identite.nomDUsage(), identite.prenoms(),
                neeEn2035, identite.lieuDeNaissance(), identite.numeroDocument(), identite.dateExpiration()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void une_identite_se_reconstitue_a_l_identique_depuis_ses_valeurs_brutes_et_normalisees() {
        IdentiteDeclaree identite = valide(saisieConforme());

        IdentiteDeclaree reconstituee = new IdentiteDeclaree(
                NomDeNaissance.reconstituer(identite.nomDeNaissance().brute(), identite.nomDeNaissance().valeur()),
                identite.nomDUsage().map(nom -> NomDUsage.reconstituer(nom.brute(), nom.valeur())),
                Prenoms.reconstituer(identite.prenoms().brute(), identite.prenoms().valeur()),
                DateDeNaissance.reconstituer(identite.dateDeNaissance().brute(), identite.dateDeNaissance().valeur()),
                LieuDeNaissance.reconstituer(identite.lieuDeNaissance().brute(), identite.lieuDeNaissance().valeur()),
                NumeroDocument.reconstituer(identite.numeroDocument().brute(), identite.numeroDocument().valeur()),
                DateExpiration.reconstituer(identite.dateExpiration().brute(), identite.dateExpiration().valeur()));

        assertThat(reconstituee).isEqualTo(identite);
    }

    private static IdentiteDeclaree valide(SaisieIdentite saisie) {
        ResultatValidation resultat = IdentiteDeclaree.valider(saisie, LE_18_DECEMBRE_2026);
        assertThat(resultat).isInstanceOf(ResultatValidation.Valide.class);
        return ((ResultatValidation.Valide) resultat).identite();
    }
}
