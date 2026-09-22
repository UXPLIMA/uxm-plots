package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.uxplima.plots.domain.PlotFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every flag requirement thirteen names is a flag this plugin has.
 *
 * <p>Requirement thirteen is a sentence with thirty two things in it, and a sentence is the easiest kind
 * of requirement to be nearly finished with. <b>This plugin had thirty one of them.</b> Flying was in the
 * brief, in no enum, in no file and in no listener, and it is the only one of the thirty two that is not
 * about a block or a mob, so none of the listeners that read the others had a shape for it and nobody
 * noticed.
 *
 * <p>Counting them is not enough. A count is right the day somebody writes it and stays right while the
 * wrong flag is swapped for the missing one, so each of the brief's own words is beside the flag it is,
 * and a word this table cannot place is a red build.
 *
 * <p>The brief is read as well as the enum. A table written from a sentence is a table that goes on
 * describing a sentence nobody has read since: if the brief is rewritten or renumbered, the words below
 * stop being in it and this says so rather than quietly holding an old promise.
 *
 * <p>A flag the plugin has and the brief does not name is not a defect. The brief asks for a set at least
 * as wide as the market's, and the chat channel and the hologram are two the market does not have.
 */
final class EveryFlagTheBriefNamesExistsTest {

    private static final Path BRIEF = Path.of("..", "..", "uxm-briefs", "uxm-plots.md");

    /** Each of requirement thirteen's own words, beside the flag it is. */
    private static Map<String, PlotFlag> whatTheBriefNames() {
        Map<String, PlotFlag> named = new LinkedHashMap<>();
        named.put("Break", PlotFlag.BREAK);
        named.put("place", PlotFlag.PLACE);
        named.put("pvp", PlotFlag.PVP);
        named.put("pve", PlotFlag.PVE);
        named.put("explosions", PlotFlag.EXPLOSIONS);
        named.put("fire\n    spread", PlotFlag.FIRE_SPREAD);
        named.put("vehicle use", PlotFlag.VEHICLE_USE);
        named.put("TNT placing", PlotFlag.TNT_PLACING);
        named.put("ice and snow forming", PlotFlag.ICE_FORM);
        named.put("snow forming", PlotFlag.SNOW_FORM);
        named.put("grass", PlotFlag.GRASS_GROW);
        named.put("crop and vine growth", PlotFlag.CROP_GROW);
        named.put("vine growth", PlotFlag.VINE_GROW);
        named.put("water\n    and lava flow", PlotFlag.WATER_FLOW);
        named.put("lava flow", PlotFlag.LAVA_FLOW);
        named.put("redstone", PlotFlag.REDSTONE);
        named.put("pressure plates", PlotFlag.PRESSURE_PLATE);
        named.put("doors", PlotFlag.DOOR);
        named.put("levers", PlotFlag.LEVER);
        named.put("buttons", PlotFlag.BUTTONS);
        named.put("item drop", PlotFlag.ITEM_DROP);
        named.put("item pickup", PlotFlag.ITEM_PICKUP);
        named.put("mob spawning", PlotFlag.MOB_SPAWNING);
        named.put("entry", PlotFlag.ENTRY);
        named.put("hostile damage", PlotFlag.HOSTILE_DAMAGE);
        named.put("hunger", PlotFlag.HUNGER);
        named.put("fall damage", PlotFlag.FALL_DAMAGE);
        named.put("fly", PlotFlag.FLY);
        named.put("item frame and armour stand\n    use", PlotFlag.ITEM_FRAME_USE);
        named.put("armour stand\n    use", PlotFlag.ARMOUR_STAND_USE);
        named.put("leaf decay", PlotFlag.LEAF_DECAY);
        named.put("portal use", PlotFlag.PORTAL_USE);
        return Map.copyOf(named);
    }

    /** Requirement thirteen's own paragraph, from its number to the next one. */
    private static String theRequirement() throws IOException {
        String brief = Files.readString(BRIEF, StandardCharsets.UTF_8);
        int from = brief.indexOf("13. **A flag set at least as wide as the market's.**");
        assertThat(from)
                .describedAs("requirement thirteen is not where it was. The table below was written from"
                        + " its words, so a brief that moved or was rewritten is a table describing"
                        + " something nobody has read since.")
                .isNotNegative();
        int to = brief.indexOf("\n14. ", from);
        return to < 0 ? brief.substring(from) : brief.substring(from, to);
    }

    @Test
    @DisplayName("every flag the brief names is one the plugin has")
    void everynamedFlagExists() throws IOException {
        String requirement = theRequirement();
        List<String> unfound = new ArrayList<>();

        for (String word : whatTheBriefNames().keySet()) {
            if (!requirement.contains(word)) {
                unfound.add(word);
            }
        }

        // Every entry is a word taken out of the brief, so an entry the brief no longer says is an entry
        // that has stopped meaning anything. The flags themselves are on the other side of the map, so
        // the day one of them is deleted this file does not compile.
        assertThat(unfound)
                .describedAs("the table is written from the brief's own sentence, so a word that is not in"
                        + " it any more is a promise nobody is making")
                .isEmpty();
    }

    @Test
    @DisplayName("the brief names thirty two of them, and thirty two is what the table holds")
    void thebriefNamesThirtyTwo() {
        assertThat(whatTheBriefNames())
                .describedAs("a sentence with thirty two things in it is the easiest kind of requirement"
                        + " to be nearly finished with, and this plugin had thirty one")
                .hasSize(32);
        assertThat(whatTheBriefNames().values())
                .describedAs("and no two words are the same flag, which is how a count stays right while"
                        + " the wrong flag is swapped for the missing one")
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("flying is one of them, because it is the one that was not")
    void flyingIsOneOfThem() throws IOException {
        assertThat(theRequirement())
                .describedAs("it is the only one of the thirty two that is not about a block or a mob, so"
                        + " none of the listeners that read the others had a shape for it")
                .contains("fly");
        assertThat(whatTheBriefNames()).containsEntry("fly", PlotFlag.FLY);
    }
}
