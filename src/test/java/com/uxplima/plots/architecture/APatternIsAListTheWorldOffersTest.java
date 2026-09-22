package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A floor is a list of materials with weights, laid from the world's own catalogue.
 *
 * <p>Requirement twenty four: a pattern is a list, a floor is any number of materials with weights and not
 * a single block, a border is the same, both come from the world's catalogue, and a permission or a
 * purchase may gate an entry.
 *
 * <p><b>"Not a single block" is the sentence that separates this from every competitor in the market.</b>
 * A floor command that takes a material is a floor command that takes any material, which is a player
 * writing bedrock, or command blocks, or spawners, across a plot. Taking the pattern out of a catalogue is
 * what makes the feature safe, and the weights are what make it worth having: three parts stone to one
 * part gold is a floor somebody wants, and it cannot be said with one block.
 *
 * <p><b>A weight is not a dice roll.</b> The sequence repeats, so a floor laid twice is the same floor. A
 * random one would be a build an owner cannot repair, because relaying the pattern would not match what
 * was there, and the owner would have no way back.
 *
 * <p>The gate is a permission or a purchase, which is one question rather than two: the same reader that
 * answers for a disc or a border answers here, so a server cannot end up selling a floor that a node also
 * gates and having the two disagree.
 */
final class APatternIsAListTheWorldOffersTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path PATTERN = MAIN.resolve(Path.of("domain", "world", "BlockPattern.java"));

    private static final Path LAYING = MAIN.resolve(Path.of("adapter", "inbound", "PlotSurfaces.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "worlds", "creative.conf");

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
    @DisplayName("a pattern is any number of materials with weights, and the sequence repeats")
    void apatternIsAWeightedList() throws IOException {
        String pattern = codeOf(PATTERN).replaceAll("\\s+", "");

        assertThat(pattern)
                .describedAs("three parts stone to one part gold is a floor somebody wants, and it cannot"
                        + " be said with one block")
                .contains("publicrecordWeighted(Stringmaterial,intweight)");
        assertThat(bodyOf(codeOf(PATTERN), "public List<String> sequence()").replaceAll("\\s+", ""))
                .describedAs("a weight is not a dice roll. A floor laid twice is the same floor, or an"
                        + " owner who relays it cannot get back what was there")
                .contains("for(intslot=0;slot<part.weight();slot++){laid.add(part.material());}")
                .doesNotContain("Random");
    }

    @Test
    @DisplayName("a surface is laid from the world's catalogue, never from a word somebody typed")
    void thecatalogueDecides() throws IOException {
        String laying = bodyOf(
                        codeOf(LAYING),
                        "public void lay(Player owner, PlotId plot, PlotWorldSpec world, Surface surface, String named)")
                .replaceAll("\\s+", "");

        // A floor command that takes a material takes any material, which is a player writing bedrock,
        // command blocks or spawners across a plot. The catalogue is what makes the feature safe.
        assertThat(laying)
                .describedAs("what the player typed is a name to look up, not a block to lay")
                .contains("Optional<BlockPattern>wanted=world.pattern(surface,named);")
                .contains("if(wanted.isEmpty()){");
        assertThat(laying)
                .describedAs("and nothing here reads a material off what they said")
                .doesNotContain("Material.matchMaterial")
                .doesNotContain("Material.valueOf");
    }

    @Test
    @DisplayName("a permission and a purchase are one question, asked before anything is written")
    void thegateIsOneQuestion() throws IOException {
        String laying = bodyOf(
                        codeOf(LAYING),
                        "public void lay(Player owner, PlotId plot, PlotWorldSpec world, Surface surface, String named)")
                .replaceAll("\\s+", "");

        assertThat(bodyOf(codeOf(LAYING), "private boolean mayLay(Player owner, Surface surface, BlockPattern pattern)")
                        .replaceAll("\\s+", ""))
                .describedAs("the same reader that answers for a disc or a border answers here, so a"
                        + " server cannot sell a floor that a node also gates and have the two disagree")
                .contains("owning.mayUse(")
                .contains("pattern.permission()");
        assertThat(laying.indexOf("if(!mayLay(owner,surface,pattern)){"))
                .describedAs("and it is asked before the picture is taken and the blocks are written")
                .isNotNegative()
                .isLessThan(laying.indexOf("write(owner,plot,world,surface,pattern,words)"));
    }

    @Test
    @DisplayName("the shipped world offers a pattern for every face, with a weight that is not one")
    void theshippedWorldShowsIt() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        // A shipped catalogue with one material per entry would document the feature as the thing it is
        // not, and every operator who copied it would write single block floors for ever.
        for (String face : List.of("floor {", "wall {", "border {")) {
            assertThat(shipped)
                    .describedAs(
                            "a world offers something for %s, or an owner who types the command is"
                                    + " told this world has nothing",
                            face)
                    .contains(face);
        }
        assertThat(shipped)
                .describedAs(
                        "and one entry shows a weight that is not one, which is the whole of what a" + " weight is for")
                .contains("weight = 3");
    }
}
