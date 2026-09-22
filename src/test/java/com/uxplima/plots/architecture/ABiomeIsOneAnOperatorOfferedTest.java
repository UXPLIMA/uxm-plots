package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot's biome is one the operator put in the world's file, and never a word a player typed.
 *
 * <p>This is the whole risk in the verb. Every biome the server has is a biome somebody would type, and
 * most of them have no business on a creative plot: a nether waste sets everything on fire, a deep dark
 * spawns what lives there, a mushroom island stops half the mobs the operator wanted, and a basalt delta
 * makes an entire district unusable. A free field would be all of them, and the plugin would be handing out
 * a world edit that no permission node covers.
 *
 * <p>So the word a player types is a key into a catalogue and stops there. What reaches the server is what
 * the operator wrote on the other side of that key. The two are one argument apart in one call, which is
 * exactly the kind of thing that survives a rewrite by accident.
 *
 * <p>The rest of this is about the change being visible. A biome writes no block, so nothing on the screen
 * changes until the client is sent the chunk again, and a biome change nobody can see is the same as no
 * biome change. That refresh has to happen from the region that owns each chunk, which is the one thing
 * Folia does not forgive.
 */
final class ABiomeIsOneAnOperatorOfferedTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path ADAPTER = MAIN.resolve(Path.of("adapter", "inbound", "PlotBiomes.java"));

    private static final Path OPERATIONS = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotOperations.java"));

    private static final Path RESOLVER = MAIN.resolve(Path.of("adapter", "outbound", "world", "Biomes.java"));

    private static final Path WORLD = Path.of("src", "main", "resources", "worlds", "creative.conf");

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
     * The arguments of the call opening at {@code from}, counted out by brackets.
     *
     * <p>Counted and not cut at the first bracket. The first draft of this stopped at the closing bracket
     * of {@code choice.biome()} and so never saw the text it was looking for, which is a guard that passes
     * a good file and would have passed a bad one.
     */
    private static String argumentsOf(String code, int from) {
        int open = code.indexOf('(', from);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the call at " + from + " has no closing bracket");
    }

    @Test
    @DisplayName("what reaches the server is the catalogue's biome, not the word the player typed")
    void thetypedWordNeverReachesTheServer() throws IOException {
        String body = bodyOf(codeOf(ADAPTER), "void set(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("the typed word is a key into the world's catalogue and stops there")
                .contains("world.biomeChoice(named)");

        int call = body.indexOf(".setBiome(");
        assertThat(call)
                .describedAs("if the verb stopped asking for the biome at all, everything below would"
                        + " pass on a command that does nothing")
                .isNotNegative();
        assertThat(argumentsOf(body, call))
                .describedAs("a free field would be every biome this server has, handed out by a plugin"
                        + " whose whole job is deciding what a player may do on somebody's land. These"
                        + " two are one argument apart in one call")
                .contains("choice.biome()")
                .doesNotContain("named");
    }

    @Test
    @DisplayName("one place in the plugin turns a biome name into a biome")
    void onlyOnePlaceResolvesABiome() throws IOException {
        List<String> asking = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                if (file.equals(RESOLVER)) {
                    continue;
                }
                if (codeOf(file).contains("RegistryKey.BIOME")) {
                    asking.add(file.getFileName().toString());
                }
            }
        }

        assertThat(asking)
                .describedAs("the generator and this verb both turn a name into a biome. Written twice"
                        + " they drift, and the drift is about namespaces: one accepting 'plains' and the"
                        + " other insisting on 'minecraft:plains' is a difference an operator finds by"
                        + " writing a world file that works and a catalogue entry that does not")
                .isEmpty();
    }

    @Test
    @DisplayName("the gate is asked off the thread the command arrived on, because it reads a database")
    void thegateIsAskedOnTheAsyncLane() throws IOException {
        String body = bodyOf(codeOf(ADAPTER), "void set(").replaceAll("\\s+", "");

        assertThat(body.indexOf("scheduler.async("))
                .describedAs("whether somebody owns a biome is a question for the unlock store, and a"
                        + " store asked from a command thread is a server that stops while it answers")
                .isNotNegative()
                .isLessThan(body.indexOf("maySet("));
    }

    @Test
    @DisplayName("the chunks are sent again when it finishes, from the region that owns each of them")
    void thechangeIsMadeVisible() throws IOException {
        String operations = codeOf(OPERATIONS);

        assertThat(bodyOf(operations, "Optional<Integer> setBiome(").replaceAll("\\s+", ""))
                .describedAs("a biome writes no block, so nothing on the screen changes until the client"
                        + " is sent the chunk again. A biome change nobody can see is the same as no"
                        + " biome change")
                .contains("showTheNewColour(");
        assertThat(bodyOf(operations, "void showTheNewColour(").replaceAll("\\s+", ""))
                .describedAs("and each chunk from the region that owns it. This runs on whichever region"
                        + " finished the last batch of the walk, and reaching into a chunk another thread"
                        + " owns is the one thing Folia does not forgive")
                .contains("scheduler.region(");
    }

    @Test
    @DisplayName("the shipped world file shows the block, because it is the file every world is copied from")
    void theshippedWorldShowsIt() throws IOException {
        String world = Files.readString(WORLD, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");

        assertThat(world)
                .describedAs("a catalogue an operator never finds is a catalogue they do not have, and"
                        + " this is the file they copy to make their second world")
                .containsPattern("(?m)^biomes \\{")
                .contains("permission");
    }
}
