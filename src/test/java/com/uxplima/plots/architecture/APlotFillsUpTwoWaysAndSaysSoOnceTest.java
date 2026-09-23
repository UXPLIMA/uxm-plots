package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot fills up two ways, and only the person who filled it is told.
 *
 * <p>Requirement eighteen: a cap per type and a cap in total, per plot, with the refusal told to the
 * player who caused it. Three clauses, and the middle one is the one that matters most and reads like a
 * duplicate of the first.
 *
 * <p><b>A per type cap alone is not a cap.</b> A server that allows twenty of each kind allows twenty
 * armour stands and twenty item frames and twenty minecarts and twenty of everything else the game has,
 * which on one plot is thousands of entities and on a hundred plots is a server that stops ticking. The
 * total is the number that actually holds a world up, and it is the one an operator forgets to set because
 * the per type table is the one they were editing.
 *
 * <p>So a kind the table does not name falls back to a default rather than to no limit. An operator who
 * named five kinds has not said the other hundred are unlimited, and reading it that way would make the
 * table a list of the only things that are capped.
 *
 * <p>Both are skipped whole when the world sets neither, because counting entities in a plot is the
 * expensive part and a server that wants none of this should pay nothing for it. That is the same rule
 * every safety layer here follows.
 *
 * <p>And the telling is narrow on purpose. A player who placed one too many is told; a mob that spawned on
 * its own is not, because there is nobody to tell and a message about it would arrive while somebody was
 * standing in a field.
 */
final class APlotFillsUpTwoWaysAndSaysSoOnceTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path LISTENER =
            MAIN.resolve(Path.of("adapter", "inbound", "listener", "EntityLimitListener.java"));

    private static final Path LIMITS = MAIN.resolve(Path.of("domain", "world", "EntityLimits.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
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

    @Test
    @DisplayName("a plot is full when one kind is full or when everything together is")
    void bothcapsAreAsked() throws IOException {
        String asking = bodyOf(codeOf(LISTENER), "private boolean isFull(Location at, EntityType type)")
                .replaceAll("\\s+", "");

        // The branch and its answer, not the branch alone: a cap that is counted and then ignored is the
        // shape two guards in this estate have already been written wrong in.
        assertThat(asking)
                .describedAs("a per type cap alone is not a cap: twenty of each kind is thousands on one"
                        + " plot, and the total is the number that holds a world up")
                // Counted over the whole build, with the cap once for every plot of land a merge holds.
                .contains("if(perType>0&&build.get().count(piece->PlotEntities.countOfType(in,piece,type))"
                        + ">=perType*build.get().plots()){returntrue;}")
                .contains("returnlimits.total()>0&&build.get().count(piece->PlotEntities.countAll(in,piece))"
                        + ">=limits.total()*build.get().plots();");
    }

    @Test
    @DisplayName("a kind the operator did not name falls back to a number, not to no limit")
    void anunnamedKindHasADefault() throws IOException {
        String looking =
                bodyOf(codeOf(LIMITS), "public int forType(String type)").replaceAll("\\s+", "");

        assertThat(looking)
                .describedAs("an operator who named five kinds has not said the other hundred are"
                        + " unlimited, and reading it that way makes the table a list of the only things"
                        + " that are capped")
                .contains("perType.getOrDefault(type.toUpperCase(Locale.ROOT),perTypeDefault)");
    }

    @Test
    @DisplayName("a world that caps nothing pays nothing")
    void nocapMeansNoCounting() throws IOException {
        String asking = bodyOf(codeOf(LISTENER), "private boolean isFull(Location at, EntityType type)")
                .replaceAll("\\s+", "");

        // Counting the entities in a plot is the expensive part, and it comes after the question that
        // skips it. A server that wants none of this pays nothing for it, which is the rule every safety
        // layer in this plugin follows.
        assertThat(asking.indexOf("if(!limits.limitsAnything()){returnfalse;}"))
                .describedAs("the skip is asked before anything is counted")
                .isNotNegative()
                .isLessThan(asking.indexOf("PlotEntities.countOfType("));
    }

    @Test
    @DisplayName("only somebody who caused it is told")
    void onlythecauserIsTold() throws IOException {
        String telling = bodyOf(codeOf(LISTENER), "private void tell(@Nullable Player player)")
                .replaceAll("\\s+", "");

        assertThat(telling)
                .describedAs("a mob that spawned on its own has nobody to tell, and a message about it"
                        + " would arrive while somebody was standing in a field")
                .contains("if(player!=null){refusals.sayPlotIsFull(player);}");
    }
}
