package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * This plugin carries the guards its own content asks for.
 *
 * <p>Every guard in this directory is copied from plugin to plugin by hand, and a plugin that grows a
 * feature after the copy never gets the guard that covers it. This plugin is the proof: it shipped ten
 * windows with neither window rule, a hundred branches with no branch rule, and a catalogue of sounds
 * and materials with nothing asking the server whether any of them exist. None of that was a decision.
 * It was a copy that happened before those things were written.
 *
 * <p>So the rule runs the other way round. Nothing is asked of a plugin that does not have the thing: a
 * plugin with no window needs no window rule, and demanding one would leave a guard whose own
 * non-vacuity case cannot pass. What is asked is that a plugin <b>which has the thing</b> has the guard
 * that reads it.
 *
 * <p>This is the guard that survives the copy, because it is the one that notices the copy was
 * incomplete.
 *
 * <p>Guards are asked for by fragment rather than by exact name, and that is not laziness. One rule has
 * several names across the estate, each chosen for what its own plugin calls the thing: the seam rule is
 * {@code EveryCommandVerbHasASinkTest} in some repositories and
 * {@code EverySeamTheEffectEngineOffersIsWiredTest} here, where it grew to ask about every seam by
 * reflection rather than two by name. Renaming files to satisfy a scan would be the scan wagging the
 * estate.
 */
final class EveryGuardThisPluginNeedsIsHereTest {

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    private static final Path GUARDS = Path.of("src", "test", "java");

    /** A sound named in a shipped file, in either of the two spellings this estate writes. */
    private static final Pattern SOUND = Pattern.compile("(?m)(\\[sound\\]|sound:)[A-Za-z0-9_.:]*[._][A-Za-z0-9_.:]*");

    /**
     * A line of the engine's grammar in a shipped file, which is what an effect list is made of. The
     * quotes are part of it: a bracket on its own is a table in a comment as often as it is an action.
     */
    private static final Pattern ACTIONLINE = Pattern.compile("\"\\[[a-z-]+\\][^\"]*\"");

    /** A tile line in a shipped file, which the library draws off the catalogue by path. */
    private static final Pattern TILE = Pattern.compile("\"tile:\\S+ @");

    /** A button gated on a permission node, which is how a staff window's door is written. */
    private static final Pattern HOLDS = Pattern.compile("plots:holds:");

    /** A material named in a shipped file, which is a screaming-case word under a material-ish key. */
    private static final Pattern MATERIAL =
            Pattern.compile("(?m)(material|icon|item)[a-z-]*\\s*=\\s*\"?[A-Z][A-Z0-9_]{2,}");

    @Test
    @DisplayName("a plugin that builds an action context guards the seams it has to wire")
    void theseamGuardIsHere() throws IOException {
        if (!sourceHolds("ActionContext.builder(")) {
            return;
        }
        assertThat(guardNamed("Seam") || guardNamed("CommandVerbHasASink") || guardNamed("BossBar"))
                .describedAs("[console] and [player] dispatch through a sink the caller wires, and"
                        + " [bossbar] asks for a delay before it shows the bar. An unwired seam is a verb"
                        + " the operator wrote that does not happen, and it is invisible from a file that"
                        + " reads correctly.")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that ships a sound name guards the sound names")
    void thesoundGuardIsHere() throws IOException {
        if (!shippedMatches(SOUND)) {
            return;
        }
        assertThat(guardNamed("ShippedSoundExists"))
                .describedAs("a sound the server does not have is silence, and silence is what a click"
                        + " that was meant to answer sounds like")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that ships a material name guards the material names")
    void thematerialGuardIsHere() throws IOException {
        if (!shippedMatches(MATERIAL)) {
            return;
        }
        assertThat(guardNamed("ShippedMaterialExists"))
                .describedAs("a material this version does not have is a tile with words in it and no"
                        + " item, and item names do move between versions")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that writes an action line guards that the line is readable")
    void thereadableLineGuardIsHere() throws IOException {
        if (!shippedMatches(ACTIONLINE)) {
            return;
        }
        assertThat(guardNamed("Readable"))
                .describedAs("a line the engine cannot read takes its whole list down and does it"
                        + " quietly: the runner falls back to the plugin's own wording and nothing looks"
                        + " broken")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that ships a message catalogue guards that every key is read")
    void thedeadKeyGuardIsHere() throws IOException {
        if (!shipsACatalogue()) {
            return;
        }
        assertThat(guardNamed("KeyIsRead"))
                .describedAs("a key nothing sends is a line a translator was paid for and a player can"
                        + " never be shown, and the other catalogue guards cannot see it: one proves the"
                        + " languages agree with each other, the other proves a window names nothing"
                        + " unwritten")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that ships a window guards the keys it names and the ids it names")
    void thewindowGuardsAreHere() throws IOException {
        if (!shipsWindows()) {
            return;
        }
        assertThat(guardNamed("WindowKeyIsWritten"))
                .describedAs("a window names no words of its own, and a key nobody wrote is drawn as the"
                        + " key itself on the tile")
                .isTrue();
        assertThat(guardNamed("IdIsRegistered"))
                .describedAs("a tile that names an id nothing registers opens, draws, and does nothing"
                        + " when it is clicked")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin with a command branch guards that the branch can be renamed")
    void thebranchGuardIsHere() throws IOException {
        if (!sourceHolds("@Subcommand(") && !sourceHolds("@FromConfig(")) {
            return;
        }
        assertThat(guardNamed("BranchIsConfigurable"))
                .describedAs("every command can be renamed, aliased and disabled, and a branch compiled"
                        + " in is a branch commands.conf cannot reach: the rename does nothing, enabled ="
                        + " false leaves the word in the tree, and neither says anything")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that reads an operator's line guards that it reads through Operands")
    void theoperandsGuardIsHere() throws IOException {
        if (!sourceHolds("ActionContext.builder(") && !sourceHolds("ConditionRequest.builder(")) {
            return;
        }
        // Not any guard with Operands in its name. OperandsResolvePlaceholdersTest asks that no reader uses
        // the identity resolver, and it passes on a plugin that never installs a skill source; a first
        // version of this case accepted it and a break that took the skill guard away passed.
        assertThat(guardNamed("StandardOperands") || guardNamed("SkillSource"))
                .describedAs("uxmLib is relocated into each plugin, so the skill source a line reads is this"
                        + " plugin's own and nothing another plugin installs reaches it. Without the guard a"
                        + " skill comparison an operator writes is never true and nothing says so.")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that asks the content hooks guards that their plugins load first")
    void thevendorGuardIsHere() throws IOException {
        if (!sourceHolds("ContentHooks.")) {
            return;
        }
        assertThat(guardNamed("VendorLoadsFirst") || guardNamed("SkillSource"))
                .describedAs("a content hook is built once at start, and a plugin it talks to that loads"
                        + " later is one it never finds")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that builds an editor guards that every button is drawn and every setting has one")
    void theeditorGuardsAreHere() throws IOException {
        if (!sourceHolds("EntityEditorView.")) {
            return;
        }
        assertThat(guardNamed("ButtonHasASlot"))
                .describedAs("the window draws a button only where its layout has a slot, and says nothing"
                        + " about the rest")
                .isTrue();
        assertThat(guardNamed("SettingHasAButton"))
                .describedAs("a setting added to a file is a setting nobody can reach in game until the"
                        + " editor grows with it")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin whose shutdown takes things down guards that each is built once")
    void theteardownGuardIsHere() throws IOException {
        if (!sourceHolds("voidshutdown()")) {
            return;
        }
        assertThat(guardNamed("ShutdownTakesDown"))
                .describedAs("a helper called twice overwrites the handle to its first build, and shutdown"
                        + " then leaves that one running")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that ships a tile guards that the library can draw it")
    void thetileGuardIsHere() throws IOException {
        if (!shippedMatches(TILE)) {
            return;
        }
        assertThat(guardNamed("TileFactIsWritten"))
                .describedAs("a tile's title and facts are lines of the catalogue the library looks up by path, and"
                        + " one that is missing is drawn as its path. Every window of this plugin printed paths"
                        + " until that guard read the library's grammar rather than the files' own.")
                .isTrue();
    }

    @Test
    @DisplayName("a plugin that gates a button on a node guards that every door asks it")
    void thedoorGuardIsHere() throws IOException {
        if (!shippedMatches(HOLDS)) {
            return;
        }
        assertThat(guardNamed("AsksItsNode"))
                .describedAs("a window link that asks nothing is a side door past the node its command asks for")
                .isTrue();
    }

    @Test
    @DisplayName("every question above is one this plugin really has to answer")
    void everygateIsOpenHere() throws IOException {
        // Each case above returns early when this plugin does not have the thing, which is right and is
        // also how all thirteen could quietly become nothing. This plugin has all thirteen today, so the early
        // return is unreachable, and if one of these ever goes false it is a feature that left rather
        // than a guard that is passing on air.
        assertThat(sourceHolds("ActionContext.builder("))
                .describedAs("builds a context")
                .isTrue();
        assertThat(sourceHolds("@FromConfig("))
                .describedAs("has command branches")
                .isTrue();
        assertThat(shippedMatches(SOUND)).describedAs("ships a sound name").isTrue();
        assertThat(shippedMatches(MATERIAL))
                .describedAs("ships a material name")
                .isTrue();
        assertThat(shippedMatches(ACTIONLINE))
                .describedAs("writes an action line")
                .isTrue();
        assertThat(shipsACatalogue()).describedAs("ships a catalogue").isTrue();
        assertThat(shipsWindows()).describedAs("ships a window").isTrue();
        assertThat(sourceHolds("ContentHooks."))
                .describedAs("asks the content hooks")
                .isTrue();
        assertThat(sourceHolds("EntityEditorView."))
                .describedAs("builds an editor")
                .isTrue();
        assertThat(sourceHolds("voidshutdown()"))
                .describedAs("takes things down at stop")
                .isTrue();
        assertThat(shippedMatches(TILE)).describedAs("ships a tile").isTrue();
        assertThat(shippedMatches(HOLDS))
                .describedAs("gates a button on a node")
                .isTrue();
    }

    @Test
    @DisplayName("the scan reads this plugin, so it cannot pass by finding nothing")
    void thescanReadsThePlugin() throws IOException {
        assertThat(java())
                .describedAs("a plugin with no source is a broken read rather than a plugin with no needs")
                .isNotEmpty();
        assertThat(guards())
                .describedAs("this plugin has guards, so a scan that finds none is reading the wrong place")
                .hasSizeGreaterThan(50);
    }

    /** Whether a guard whose name holds {@code fragment} is here. */
    private static boolean guardNamed(String fragment) throws IOException {
        return guards().stream().map(path -> path.getFileName().toString()).anyMatch(name -> name.contains(fragment));
    }

    @Test
    @DisplayName("a plugin that resolves a language guards that nothing reads the client's instead")
    void theclientLanguageGuardIsHere() throws IOException {
        if (!sourceHolds("new LanguageResolver(")) {
            return;
        }
        assertThat(guardNamed("NoClientLanguageIsReadTest"))
                .describedAs("a line that reads player.locale() skips the forced language, the player's own"
                        + " choice and follow-client; uxmCrates did it in four places until 2026-10-12")
                .isTrue();
        assertThat(guardNamed("LanguageOfAnotherPlayerTest"))
                .describedAs("an operator sets the language of another player, and a test proves it lands")
                .isTrue();
    }

    private static boolean sourceHolds(String token) throws IOException {
        for (Path file : java()) {
            if (withoutSpaces(Files.readString(file, StandardCharsets.UTF_8)).contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean shippedMatches(Pattern pattern) throws IOException {
        for (Path file : shipped()) {
            if (pattern.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The source with every space taken out, which is what a token search reads.
     *
     * <p>A guard that looks for a text fragment can be defeated by the formatter: {@code spotlessApply}
     * wraps a long chain at the dot, so {@code ActionContext.builder(} becomes two lines and the text
     * this scan wants is never in the file. The break that triggers the wrap is the same break that
     * makes the line longer, so the guard would be blind in a case close to the one it exists for.
     */
    private static String withoutSpaces(String body) {
        return body.replaceAll("\\s+", "");
    }

    private static List<Path> java() throws IOException {
        return under(SOURCE, ".java");
    }

    private static List<Path> guards() throws IOException {
        List<Path> found = new ArrayList<>();
        for (Path file : under(GUARDS, ".java")) {
            if (file.toString().replace('\\', '/').contains("/architecture/")) {
                found.add(file);
            }
        }
        return found;
    }

    /** Every file a first boot writes out, apart from the words, which name no sound and no material. */
    private static List<Path> shipped() throws IOException {
        List<Path> found = new ArrayList<>();
        for (Path file : under(RESOURCES, ".conf")) {
            if (!file.toString().replace('\\', '/').contains("/messages/")) {
                found.add(file);
            }
        }
        return found;
    }

    /** Whether this plugin ships words of its own, which is where a key nothing sends hides. */
    private static boolean shipsACatalogue() throws IOException {
        return under(RESOURCES, ".conf").stream()
                .anyMatch(path -> path.toString().replace('\\', '/').contains("/messages/"));
    }

    /** Whether this plugin ships a window an operator may rewrite. */
    private static boolean shipsWindows() throws IOException {
        return under(RESOURCES, ".conf").stream()
                .anyMatch(path -> path.toString().replace('\\', '/').contains("/menus/"));
    }

    private static List<Path> under(Path root, String suffix) throws IOException {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(suffix))
                    .toList();
        }
    }
}
