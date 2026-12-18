package fr.ocrnative.infrastructure;

import java.nio.file.Path;

/** À implémenter (US-4.3). */
final class ComposeImageReader {

    private ComposeImageReader() {
    }

    static String imageOf(Path compose, String service) {
        throw new UnsupportedOperationException("À implémenter : " + compose + " " + service);
    }

    static Path demoComposeFile() {
        throw new UnsupportedOperationException("À implémenter");
    }
}
