package fr.ocrnative.infrastructure.ocr;

import fr.ocrnative.infrastructure.ComposeImageReaderAccess;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Les variables OCR documentées (application.yml, README) parviennent au conteneur de la démo : sinon
 * {@code OCRNATIVE_OCR_FACTICE_CAS_PAR_DEFAUT=ecarts docker compose up} serait sans effet.
 */
class VariablesOcrDeLaDemoTest {

    private static final Pattern VARIABLE_OCR = Pattern.compile("\\$\\{(OCRNATIVE_OCR_[A-Z_]+)");

    @Test
    void chaque_variable_ocr_de_l_application_est_transmise_par_docker_compose() throws IOException {
        Set<String> variables = new TreeSet<>();
        try (InputStream configuration = getClass().getResourceAsStream("/application.yml")) {
            Matcher variable = VARIABLE_OCR.matcher(new String(configuration.readAllBytes(), StandardCharsets.UTF_8));
            while (variable.find()) {
                variables.add(variable.group(1));
            }
        }

        assertThat(variables).hasSize(9);
        assertThat(ComposeImageReaderAccess.environnementDuBackend()).containsAll(variables);
    }
}
