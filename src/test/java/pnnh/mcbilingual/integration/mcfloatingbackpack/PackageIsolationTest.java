package pnnh.mcbilingual.integration.mcfloatingbackpack;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class PackageIsolationTest {
    private static final String FORBIDDEN = "pnnh.mcfloatingbackpack";
    private static final String ONLY_USER = "BackpackSearchCompat.java";

    @Test
    void onlyBackpackSearchCompatMentionsTheBackpackPackage() throws IOException {
        Path main = mainSources();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(main)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).toList();
        }
        assertFalse(files.isEmpty());
        for (Path file : files) {
            boolean mentions = Files.readString(file).contains(FORBIDDEN);
            if (file.getFileName().toString().equals(ONLY_USER)) {
                assertTrue(mentions, file + " is the one class that must use the backpack API");
            } else {
                assertFalse(mentions, file + " must not reference " + FORBIDDEN);
            }
        }
    }

    /**
     * MDG unit tests do not use the project directory as the working directory.
     */
    private static Path mainSources() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            Path candidate = dir.resolve("src/main/java");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("src/main/java was not found from " + Path.of("").toAbsolutePath());
    }
}
