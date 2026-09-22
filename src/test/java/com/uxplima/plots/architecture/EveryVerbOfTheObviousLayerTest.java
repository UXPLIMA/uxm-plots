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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every verb of the obvious layer is answered, and every answer is the same rule.
 *
 * <p>The brief writes the layer as one sentence with eleven verbs in it: no building, breaking,
 * interacting, container access, entity damage, vehicle use, bucket, spawn egg, ender pearl, chorus fruit
 * or item pickup on a plot the player may not build on. A sentence is easy to agree with and easy to read
 * as finished, and this plugin read it as finished while four of the eleven had no answer at all.
 *
 * <p>The four were not obscure. A boat and an item on the floor were guarded by their flag and by nothing
 * else, which meant an owner could close them to everybody or open them to everybody and had no third
 * answer. A spawn egg was asked for the grade a door needs, so anybody allowed to open a door could fill
 * the plot with cows. A pearl was not asked anything, and a wall with nobody at the gate is a wall over
 * which anybody may throw one.
 *
 * <p>So the eleven are written out here, in the brief's own words, once. The list does not rot the way a
 * list of flags would, because it is not our list: it is a sentence in a document that is finished.
 *
 * <p>The second half matters more than the first. A verb answered by a handler that works out the answer
 * for itself is a twelfth rule, and the rule that is wrong is always the one nobody thought to test. So
 * every handler here asks {@code refuse}, {@code refuse} is the only thing in the whole listener package
 * that asks {@link com.uxplima.plots.adapter.inbound.PlotAccess}, and {@code refuse} really refuses.
 *
 * <p>Requirement sixteen names the verbs: building, breaking, interacting, container access, entity
 * damage, vehicle use, bucket, spawn egg, ender pearl, chorus fruit and item pickup. The list is read off
 * the brief rather than off the listener, so a verb nobody wired is a verb this reports.
 */
final class EveryVerbOfTheObviousLayerTest {

    private static final Path LISTENERS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "listener");

    private static final Path OBVIOUS = LISTENERS.resolve("PlotProtectionListener.java");

    /** A handler: the annotation, then the signature, then the body this cuts out. */
    private static final Pattern HANDLER = Pattern.compile("@EventHandler\\b[^\\n]*\\n\\s*public void (\\w+)\\(");

    /**
     * The eleven, each against the thing in the file that answers it.
     *
     * <p>Keyed by the brief's word rather than by the class, so a failure reads as the verb that has no
     * answer instead of as a name somebody has to go and look up.
     */
    private static Map<String, String> everyVerb() {
        Map<String, String> verbs = new LinkedHashMap<>();
        verbs.put("building", "BlockPlaceEvent");
        verbs.put("breaking", "BlockBreakEvent");
        verbs.put("interacting", "PlayerInteractEvent");
        verbs.put("container access", "TrustGrade.CONTAINER");
        verbs.put("entity damage", "EntityDamageByEntityEvent");
        verbs.put("vehicle use", "VehicleEnterEvent");
        verbs.put("bucket, filling one", "PlayerBucketFillEvent");
        verbs.put("bucket, emptying one", "PlayerBucketEmptyEvent");
        verbs.put("spawn egg", "_SPAWN_EGG");
        verbs.put("ender pearl", "TeleportCause.ENDER_PEARL");
        verbs.put("chorus fruit", "TeleportCause.CONSUMABLE_EFFECT");
        verbs.put("item pickup", "EntityPickupItemEvent");
        return verbs;
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * One method body, counted out by braces from the place its name appears.
     *
     * <p>A method body and never the file. A question asked of a whole file is answered by any line
     * anywhere in it, which is how a guard passes a change that moved the answer somewhere it does not
     * run.
     */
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
    @DisplayName("every verb the brief names is answered by something")
    void everyVerbIsAnswered() throws IOException {
        String code = codeOf(OBVIOUS);
        List<String> unanswered = new ArrayList<>();

        for (Map.Entry<String, String> verb : everyVerb().entrySet()) {
            if (!code.contains(verb.getValue())) {
                unanswered.add(verb.getKey());
            }
        }

        assertThat(unanswered)
                .describedAs("a verb with no answer is a hole nobody finds by reading the code, because"
                        + " the code that would hold it is the code that is not there. Four of these"
                        + " eleven were missing for months and every one of them looked covered")
                .isEmpty();
    }

    @Test
    @DisplayName("every handler asks the one rule instead of working the answer out again")
    void everyHandlerAsksTheOneRule() throws IOException {
        String code = codeOf(OBVIOUS);
        List<String> deciding = new ArrayList<>();

        Matcher handler = HANDLER.matcher(code);
        while (handler.find()) {
            String name = handler.group(1);
            String body = bodyOf(code, "public void " + name + "(");
            // Letting go of what was remembered about a player who has left is bookkeeping rather than
            // a decision, and it is the only handler here that decides nothing.
            if (!body.contains("refuse(") && !body.contains("refusals.forget(")) {
                deciding.add(name);
            }
        }

        assertThat(deciding)
                .describedAs("a handler that works out for itself who may do what is a second copy of the"
                        + " access rule, and the copy that is wrong is the one nobody thought to test")
                .isEmpty();
    }

    @Test
    @DisplayName("one place in the whole listener package asks who may do what")
    void onlyOnePlaceAsks() throws IOException {
        List<String> asking = new ArrayList<>();
        int times = 0;

        try (Stream<Path> files = Files.list(LISTENERS)) {
            for (Path file : files.sorted().toList()) {
                String code = codeOf(file).replaceAll("\\s+", "");
                int found = code.split("access.decide\\(", -1).length - 1;
                if (found > 0) {
                    asking.add(file.getFileName().toString());
                    times += found;
                }
            }
        }

        assertThat(asking).containsExactly("PlotProtectionListener.java");
        assertThat(times)
                .describedAs("the point of one rule is that there is one of it. A second caller is a"
                        + " second grade, a second refusal line and a second answer for the bypass, and"
                        + " none of those differences is visible from where they are written")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("a spawn egg is asked for the grade a build needs, not the grade a door needs")
    void aspawnEggIsABuild() throws IOException {
        String body = bodyOf(codeOf(OBVIOUS), "TrustGrade gradeFor(").replaceAll("\\s+", "");

        int egg = body.indexOf("isSpawnEgg(");
        int build = body.indexOf("returnTrustGrade.BUILD;");
        int rest = body.indexOf("holdsItems(");

        assertThat(build)
                .describedAs("a spawn egg leaves a living thing standing on the plot after the click is"
                        + " over. Asked as an interaction it is open to everybody a door is open to")
                .isNotNegative();
        assertThat(egg).isNotNegative();
        assertThat(egg)
                .describedAs("and the egg has to be asked about before the block is, or a spawn egg used"
                        + " on a chest is a container question and a spawn egg used on grass is an"
                        + " interaction, which is the bug this replaced")
                .isLessThan(build)
                .isLessThan(rest);
    }

    @Test
    @DisplayName("the one rule really refuses, so a clean pass is not a listener that asks and shrugs")
    void theoneRuleReallyRefuses() throws IOException {
        String body = bodyOf(codeOf(OBVIOUS), "boolean refuse(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("if this went, every test above would pass by the question being asked and"
                        + " the answer being thrown away, which is the defect they exist to catch")
                .contains("refusals.say(player,decision);")
                .contains("returntrue;");
    }
}
