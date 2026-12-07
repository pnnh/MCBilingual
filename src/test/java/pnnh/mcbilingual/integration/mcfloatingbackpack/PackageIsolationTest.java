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
    private static final Path MAIN = Path.of("src/main/java");
    private static final String FORBIDDEN = "pnnh.mcfloatingbackpack";
    private static final String ONLY_USER = "BackpackSearchCompat.java";

    @Test
    void onlyBackpackSearchCompatMentionsTheBackpackPackage() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(MAIN)) {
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
}
