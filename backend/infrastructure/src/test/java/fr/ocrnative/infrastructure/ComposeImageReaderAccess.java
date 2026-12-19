package fr.ocrnative.infrastructure;

import java.util.Set;

/** Ouvre la lecture du docker-compose.yml de la démo aux tests des autres paquets. */
public final class ComposeImageReaderAccess {

    private ComposeImageReaderAccess() {
    }

    public static Set<String> environnementDuBackend() {
        return ComposeImageReader.environmentOf(ComposeImageReader.demoComposeFile(), "backend");
    }
}
