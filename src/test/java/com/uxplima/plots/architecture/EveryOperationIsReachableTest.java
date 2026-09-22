package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every block operation a plot has is one that something calls.
 *
 * <p>There is a guard for ports already: {@code EveryPortMethodIsCalledTest} holds that an interface the
 * application declares is an interface the application uses. {@code PlotOperations} is not a port. It is an
 * adapter, it holds every verb that writes blocks on a plot, and nothing was watching it.
 *
 * <p><b>Two of its methods were dead.</b> {@code markClaimed} carried a comment saying that a claim runs
 * it, and no claim did: every wall on every server kept the colour the generator laid down. {@code setSurface}
 * was written whole, with a plan behind it and a test under the plan, and no command ever reached it. Both
 * compiled, both were covered by their own tests, and neither did anything at all.
 *
 * <p>That is the shape of this defect and it is the third time this plugin has shipped it: a cross boundary
 * switch nothing read, three flags nothing read, and two operations nothing called. Reading the feature
 * never finds it, because the code that would hold the defect is the code that is not there. The only thing
 * that finds it is a list read off one place and a demand that each entry reach something.
 *
 * <p><b>It reads calls and not a call graph.</b> An operation reached only from a method that nothing
 * itself calls passes this, and that is the honest limit of reading source text. It is still the check that
 * would have caught both of the two: neither was called from anywhere at all.
 *
 * <p>So the list is read off {@code PlotOperations} itself. An operation added on a Tuesday is demanded on
 * the Tuesday, and a verb somebody writes and forgets to plumb in fails the build rather than the server.
 */
final class EveryOperationIsReachableTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path OPERATIONS = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotOperations.java"));

    /** A public method of the class: the modifier, a return type, then the name. */
    private static final Pattern DECLARED =
            Pattern.compile("public\\s+(?!record|enum|interface|final|class)[\\w.<>,\\[\\]\\s]+?\\s+(\\w+)\\s*\\(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is asked where it runs. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    /**
     * Every operation there is, read off the class rather than listed here.
     *
     * <p>A list here would be right on the day somebody wrote it and silently short on the day somebody
     * added the tenth operation, which is the only day it matters.
     */
    private static List<String> everyOperation() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(OPERATIONS));
        while (declared.find()) {
            String name = declared.group(1);
            if (!name.equals("PlotOperations")) {
                found.add(name);
            }
        }
        assertThat(found)
                .describedAs("a reader that finds no operation would let every test below pass by having"
                        + " nothing to demand, which is how a guard dies quietly")
                .contains("reset", "clear", "setSurface", "markClaimed", "snapshot", "restore");
        return found;
    }

    @Test
    @DisplayName("every operation is called by something outside the class that holds it")
    void everyOperationIsCalled() throws IOException {
        List<String> unreachable = new ArrayList<>(everyOperation());

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.equals(OPERATIONS)) {
                    continue;
                }
                String code = codeOf(file).replaceAll("\\s+", "");
                unreachable.removeIf(name -> code.contains("." + name + "("));
            }
        }

        assertThat(unreachable)
                .describedAs("an operation nothing calls compiles, passes its own tests and does nothing"
                        + " at all. Two of these shipped: a wall mark no claim ran, and a floor no command"
                        + " reached. Neither shows up in a log and neither shows up in the game")
                .isEmpty();
    }

    @Test
    @DisplayName("every operation really hands work to the queue, so a clean pass is not a class of stubs")
    void everyOperationSubmitsWork() throws IOException {
        String code = codeOf(OPERATIONS);
        List<String> idle = new ArrayList<>();

        for (String name : everyOperation()) {
            String body = bodyOf(code, " " + name + "(").replaceAll("\\s+", "");
            if (!body.contains("submit(") && !body.contains("queue.") && !body.contains("waiting")) {
                idle.add(name);
            }
        }

        assertThat(idle)
                .describedAs("if the plans stopped being handed over, every call site above would still"
                        + " be there and not one block would change, which is the same silence from the"
                        + " other end")
                .isEmpty();
    }

    @Test
    @DisplayName("a floor is refused before it is laid, not after")
    void thegateComesBeforeTheWork() throws IOException {
        String body = bodyOf(codeOf(MAIN.resolve(Path.of("adapter", "inbound", "PlotSurfaces.java"))), "void lay(")
                .replaceAll("\\s+", "");

        assertThat(body.indexOf("mayLay("))
                .describedAs("a pattern laid and then refused is a look the owner has and was told they"
                        + " may not have, which is worse than either answer on its own")
                .isNotNegative()
                .isLessThan(body.indexOf("write(owner"));

        // And the thing the gate comes before really writes. The call moved out of lay when the ground
        // face arrived, because that one face writes from inside a picture, and a guard that kept
        // looking for it in lay would have passed on an empty write.
        assertThat(bodyOf(codeOf(MAIN.resolve(Path.of("adapter", "inbound", "PlotSurfaces.java"))), "void write(")
                        .replaceAll("\\s+", ""))
                .contains("operations.setSurface(");
    }

    @Test
    @DisplayName("the gate is asked off the thread the command arrived on, because it reads a database")
    void thegateIsAskedOnTheAsyncLane() throws IOException {
        String body = bodyOf(codeOf(MAIN.resolve(Path.of("adapter", "inbound", "PlotSurfaces.java"))), "void lay(")
                .replaceAll("\\s+", "");

        assertThat(body.indexOf("scheduler.async("))
                .describedAs("whether somebody owns a floor is a question for the unlock store, and a"
                        + " store asked from a command thread is a server that stops while it answers")
                .isNotNegative()
                .isLessThan(body.indexOf("mayLay("));
    }
}
