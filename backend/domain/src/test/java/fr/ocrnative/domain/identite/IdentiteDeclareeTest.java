package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.Horloge;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static fr.ocrnative.domain.identite.Champ.DATE_EXPIRATION;
import static fr.ocrnative.domain.identite.Champ.NUMERO_DOCUMENT;
import static fr.ocrnative.domain.identite.Champ.PRENOMS;
import static fr.ocrnative.domain.identite.CodeErreur.DOCUMENT_EXPIRE;
import static fr.ocrnative.domain.identite.CodeErreur.FORMAT_NUMERO_DOCUMENT;
import static fr.ocrnative.domain.identite.CodeErreur.OBLIGATOIRE;
import static org.assertj.core.api.Assertions.assertThat;

class IdentiteDeclareeTest {

    private static final Horloge LE_18_DECEMBRE_2026 = () -> LocalDate.of(2026, 12, 18);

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

    private static IdentiteDeclaree valide(SaisieIdentite saisie) {
        ResultatValidation resultat = IdentiteDeclaree.valider(saisie, LE_18_DECEMBRE_2026);
        assertThat(resultat).isInstanceOf(ResultatValidation.Valide.class);
        return ((ResultatValidation.Valide) resultat).identite();
    }
}
