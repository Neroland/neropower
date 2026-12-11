package za.co.neroland.neropower.command;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Minecraft 26.4 (and Fabric API's command mixin there) accepts only vanilla's permission check in a command
 * node's {@code requires(...)}; a lambda, method reference or composed predicate crashes world creation. Every
 * other condition belongs in the command's execution. This scans the active (vcsVersion) source of every server
 * command; code in disabled Stonecutter blocks and comments is ignored.
 */
class CommandRequirementsScanTest {

    /** What a {@code requires(...)} may hold: a helper that returns {@code Commands.hasPermission(...)}. */
    private static final Set<String> ALLOWED = Set.of("gamemasters()");

    private static final Pattern REQUIRES = Pattern.compile("\\.requires\\(");

    @Test
    void requiresHoldsOnlyAPermissionCheck() throws IOException {
        Path root = repoRoot();
        List<String> bad = new ArrayList<>();
        int scanned = 0;
        for (String tree : List.of("common", "fabric", "forge", "neoforge")) {
            Path src = root.resolve(tree).resolve("src/main/java");
            if (!Files.isDirectory(src)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> walk = Files.walk(src)) {
                files = walk.filter(p -> p.toString().endsWith(".java")).toList();
            }
            scanned += files.size();
            for (Path file : files) {
                String code = stripComments(Files.readString(file, StandardCharsets.UTF_8));
                Matcher m = REQUIRES.matcher(code);
                while (m.find()) {
                    String arg = argument(code, m.end()).replaceAll("\\s+", "");
                    boolean ok = ALLOWED.contains(arg)
                            || (arg.startsWith("Commands.hasPermission(") && !arg.contains("->")
                                    && !arg.contains("::"));
                    if (!ok) {
                        bad.add(root.relativize(file) + ": requires(" + arg + ")");
                    }
                }
            }
        }
        assertTrue(scanned > 0, "no sources found; is the scan reading the right folder?");
        assertTrue(bad.isEmpty(), "requires(...) must hold only a permission check on 26.4: " + bad);
    }

    /** The text between the opening parenthesis at {@code start} and its matching close. */
    private static String argument(String code, int start) {
        int depth = 1;
        for (int i = start; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return code.substring(start, i);
            }
        }
        return code.substring(start);
    }

    /** Drops block and line comments (Stonecutter keeps inactive code in block comments). */
    private static String stripComments(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    private static Path repoRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("stonecutter.gradle.kts"))) {
            dir = dir.getParent();
        }
        assertTrue(dir != null, "repository root not found");
        return dir;
    }
}
