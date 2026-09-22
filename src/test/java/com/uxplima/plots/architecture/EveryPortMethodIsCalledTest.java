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
 *
 * <p><b>The call has to be on something of that type.</b> Asking only whether a file contains
 * {@code .close(} anywhere was what this did first, and it let {@code Estate.close} through on the day it
 * was added: {@code PlotCommand} calls {@code sessions().close(player, id)} on a build session, and
 * {@code .close(} is {@code .close(}. The hole is not random. The likely name for a port method is the
 * name everything else uses for the same idea: close, save, load, find, all, of, size, name, forget. Those
 * are most of a port, and every one of them is a word some other type in the tree also answers to.
 *
 * <p>So a call counts when it is made on a name declared as the port or as one of the classes that answer
 * it. The second half matters: the composition root holds several stores by their concrete type so the
 * doctor can count rows, and a rule that only accepted the interface would call those methods dead.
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
            Set<String> names = namesOf(port.getKey());
            for (String method : port.getValue()) {
                if (callers.stream().noneMatch(source -> calls(source, names, method))) {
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

    /** A class, a record or an enum, by name. */
    private static final Pattern DEFINES =
            Pattern.compile("(?m)^(?:public |final |abstract )*(?:class|record|enum) (\\w+)");

    /**
     * Every name in the tree that holds one of these: a field, a parameter, a local, or a method returning
     * one.
     *
     * <p>Both the port and the classes that answer it, for the reason in the class comment. Gathered from
     * the whole tree rather than per file, which is looser than it could be and deliberately so: this
     * guard is looking for a method nobody calls at all, and a name used for a plot repository in one file
     * is not going to be used for something else in another.
     */
    private static Set<String> namesOf(String port) throws IOException {
        Set<String> kinds = new LinkedHashSet<>();
        kinds.add(port);
        Set<String> names = new LinkedHashSet<>();
        List<String> all = everySource();
        for (String source : all) {
            if (implementsIt(source, port)) {
                Matcher defines = DEFINES.matcher(source);
                while (defines.find()) {
                    kinds.add(defines.group(1));
                }
            }
        }
        for (String source : all) {
            for (String kind : kinds) {
                add(
                        names,
                        Pattern.compile("\\b" + kind + "\\s+(\\w+)\\s*[;,)=]").matcher(source));
                add(names, Pattern.compile("\\b" + kind + "\\s+(\\w+)\\s*\\(").matcher(source));
                add(
                        names,
                        Pattern.compile("\\b" + kind + ">\\s+(\\w+)\\s*[;,)=]").matcher(source));
            }
        }
        return names;
    }

    private static void add(Set<String> names, Matcher found) {
        while (found.find()) {
            names.add(found.group(1));
        }
    }

    /** Whether this source calls the method on something that holds the port. */
    private static boolean calls(String source, Set<String> names, String method) {
        for (String name : names) {
            if (source.contains(name + "." + method + "(")
                    || source.contains(name + "()." + method + "(")
                    || source.contains(name + ".get()." + method + "(")
                    || source.contains(name + "::" + method)) {
                return true;
            }
        }
        return false;
    }

    /** Every source in the tree, read once. */
    private static List<String> everySource() throws IOException {
        List<String> sources = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                sources.add(Files.readString(file, StandardCharsets.UTF_8));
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
