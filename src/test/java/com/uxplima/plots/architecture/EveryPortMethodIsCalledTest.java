package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every method a port declares is a method something calls.
 *
 * <p>A port is a promise in two directions: the application needs this, and an adapter provides it. A
 * method nobody calls has only the second half. It is implemented, it is tested, it compiles, and the thing
 * it was written for never happens.
 *
 * <p>That is not a hypothetical. {@code RatingRepository.forget}, {@code VisitRepository.forget} and their
 * SQL implementations were written, reviewed and shipped, and nothing ever called one of them. Abandoning a
 * plot left its ratings and its visits in the database for ever, and a plot is a square on a grid: the next
 * player to claim it got the same id, four and a half stars for a build they never saw, and a visit count
 * that put an empty square on the front page of the gallery.
 *
 * <p>No compiler warning can see this. Error Prone's unused checks are about a method nobody implements or
 * a field nobody reads; a port method has an implementation, and the implementation is reached through the
 * interface, so every tool in the build reads it as live.
 *
 * <p>An implementation does not count as a caller. A class that says {@code implements PlotRepository} and
 * writes the method body is answering the promise, not using it, and a port whose only mention is its own
 * implementation is exactly the shape this catches.
 */
final class EveryPortMethodIsCalledTest {

    private static final Path PORTS = Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "port");

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    /** The list of things a class or an interface answers to, up to the brace that opens its body. */
    private static final Pattern IMPLEMENTS = Pattern.compile("(?:implements|extends)\\s+([^{]+)\\{");

    /** How that list is cut. */
    private static final Pattern NAMES = Pattern.compile(",");

    /** A method a port declares: a return type, a name, an argument list, and a semicolon. */
    private static final Pattern DECLARED =
            Pattern.compile("(?m)^\\s{4}(?!//)[A-Za-z][\\w<>,.\\[\\]? ]*\\s+([a-z]\\w*)\\s*\\([^;{]*\\)\\s*;");

    @Test
    @DisplayName("every method a port declares is called by something that is not its own implementation")
    void everyportMethodIsCalled() throws IOException {
        List<String> dead = new ArrayList<>();
        Map<String, Set<String>> ports = declared();

        for (Map.Entry<String, Set<String>> port : ports.entrySet()) {
            List<String> callers = callersOf(port.getKey());
            for (String method : port.getValue()) {
                if (callers.stream().noneMatch(source -> source.contains("." + method + "("))) {
                    dead.add(port.getKey() + "." + method);
                }
            }
        }

        assertThat(dead)
                .describedAs("A port method nobody calls is a promise with only one half kept: it is"
                        + " implemented, it is tested, and the thing it was written for never happens. Call"
                        + " it, or take it off the port and out of every implementation.")
                .isEmpty();
    }

    @Test
    @DisplayName("the ports were really read, so a clean pass is not an empty scan")
    void theportsWereRead() throws IOException {
        Map<String, Set<String>> ports = declared();

        assertThat(ports)
                .describedAs("this plugin declares ports, so a walk over the port package that finds none is"
                        + " a broken walk rather than a plugin without ports")
                .isNotEmpty();
        assertThat(ports.values().stream().mapToInt(Set::size).sum())
                .describedAs("a port with no methods is a port this scan could not read")
                .isGreaterThan(ports.size());
    }

    /** Every port, by name, with the methods it declares. */
    private static Map<String, Set<String>> declared() throws IOException {
        Map<String, Set<String>> found = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(PORTS)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".java") || name.equals("package-info.java")) {
                    continue;
                }
                String source = Files.readString(file, StandardCharsets.UTF_8);
                if (!source.contains("interface ")) {
                    continue;
                }
                Set<String> methods = new LinkedHashSet<>();
                Matcher declared = DECLARED.matcher(source);
                while (declared.find()) {
                    methods.add(declared.group(1));
                }
                found.put(name.substring(0, name.length() - ".java".length()), methods);
            }
        }
        return found;
    }

    /**
     * Every source that could be calling this port, which is every source that does not answer it.
     *
     * <p>The port's own file is out, because a default method calling another is still the port talking to
     * itself. So is anything that implements it, for the reason in the class comment.
     */
    private static List<String> callersOf(String port) throws IOException {
        List<String> sources = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.getFileName().toString().equals(port + ".java")) {
                    continue;
                }
                String source = Files.readString(file, StandardCharsets.UTF_8);
                if (implementsIt(source, port)) {
                    continue;
                }
                sources.add(source);
            }
        }
        return sources;
    }

    /**
     * Whether this source answers the port.
     *
     * <p>Read off the {@code implements} clause and nothing else. Looking for the name with a comma in
     * front of it was the first attempt and it was wrong in a way worth remembering: a constructor taking
     * {@code (PlotRepository plots, GuestbookRepository notes)} reads exactly like an implements list, so
     * every use case that took two ports was excluded from being a caller of the second one, and the guard
     * reported half the estate as dead.
     */
    private static boolean implementsIt(String source, String port) {
        Matcher clause = IMPLEMENTS.matcher(source);
        while (clause.find()) {
            if (NAMES.splitAsStream(clause.group(1)).map(String::strip).anyMatch(port::equals)) {
                return true;
            }
        }
        return false;
    }
}
