package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

import com.uxplima.plots.adapter.outbound.SignFile;
import com.uxplima.uxmlib.hologram.Appearance;
import com.uxplima.uxmlib.hologram.Transform;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Every dial the library has, in the operator's hands.
 *
 * <p>Requirement thirty two ends with a clause that is easy to read past: the whole appearance block the
 * library offers is available. Not the six values somebody needed the day the sign was written. All of
 * them.
 *
 * <p>This is the failure that never looks like one. A sign is drawn, it reads well, it is billboarded and
 * scaled the way the file says, and an operator who wants a fixed colour behind the text goes looking for
 * the key, does not find it, and concludes the plugin cannot do it. The library could do it all along. The
 * only thing missing was a line in a reader.
 *
 * <p>So the guard is written against the library rather than against our own file. It reads the components
 * of {@link Appearance} and {@link Transform} and insists that each one is named here and reachable from
 * the file. The day the library grows a fourteenth value, this test goes red and tells us to widen the
 * reader, rather than the plugin quietly offering twelve of thirteen for another year.
 *
 * <p>The second half matters as much. <b>A value the operator did not write is not sent.</b> Unwritten
 * means the library's own answer, not a value of ours: a plugin that sent black for a background nobody
 * asked for would be choosing it for every server, and choosing it again the day the library changes its
 * mind.
 */
final class TheWholeAppearanceBlockIsTheOperatorsTest {

    private static final Path SHIPPED = Path.of("src", "main", "resources", "hologram.conf");

    /** What the operator writes for each value the library's appearance block carries. */
    private static final Map<String, String> KEYS = Map.ofEntries(
            Map.entry("billboard", "billboard"),
            Map.entry("seeThrough", "see-through"),
            Map.entry("glow", "glow"),
            Map.entry("background", "background"),
            Map.entry("textOpacity", "text-opacity"),
            Map.entry("lineWidth", "line-width"),
            Map.entry("textShadow", "text-shadow"),
            Map.entry("viewRange", "view-range"),
            Map.entry("brightness", "brightness"),
            Map.entry("alignment", "alignment"),
            Map.entry("shadowRadius", "shadow-radius"),
            Map.entry("shadowStrength", "shadow-strength"));

    /** The same, for the transform the appearance block holds as one component. */
    private static final Map<String, String> MOVEMENT = Map.ofEntries(
            Map.entry("transX", "translate-x"),
            Map.entry("transY", "translate-y"),
            Map.entry("transZ", "translate-z"),
            Map.entry("scaleX", "scale-x"),
            Map.entry("scaleY", "scale-y"),
            Map.entry("scaleZ", "scale-z"),
            Map.entry("yawDegrees", "yaw"),
            Map.entry("pitchDegrees", "pitch"));

    /** Every key above, written at once, so the reading path is proven rather than assumed. */
    private static final String EVERYTHING = """
            lines = ["<body>hello"]
            appearance {
              billboard = "FIXED"
              see-through = true
              text-shadow = false
              line-width = 120
              view-range = 2.0
              scale = 1.5
              scale-x = 2.0
              scale-y = 3.0
              scale-z = 4.0
              glow = "#ff0000"
              background = "#0000ff"
              text-opacity = 200
              brightness { block = 15, sky = 7 }
              alignment = "RIGHT"
              shadow-radius = 0.5
              shadow-strength = 0.25
              translate-x = 1.0
              translate-y = 2.0
              translate-z = 3.0
              yaw = 45.0
              pitch = 10.0
            }
            """;

    private static Set<String> componentsOf(Class<?> record) {
        return Arrays.stream(java.util.Objects.requireNonNull(record.getRecordComponents()))
                .map(RecordComponent::getName)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private static SignFile fileOf(Path folder, String body) throws IOException {
        Path file = folder.resolve("hologram.conf");
        Files.writeString(file, body, StandardCharsets.UTF_8);
        return new SignFile(file, line -> {});
    }

    @Test
    @DisplayName("every value the library's appearance block carries has a key in our file")
    void nothingTheLibraryOffersIsOutOfReach() {
        Set<String> named = new LinkedHashSet<>(KEYS.keySet());
        // The transform is one component of the appearance and eight values to an operator, so it is
        // named through its own record rather than as a word nobody could write in a file.
        named.add("transform");

        assertThat(componentsOf(Appearance.class))
                .describedAs("an appearance value with no key is a thing the library can do and this"
                        + " plugin cannot, which is not a missing feature anybody reports: the operator"
                        + " looks for the key, does not find it, and concludes it cannot be done")
                .containsExactlyInAnyOrderElementsOf(named);
        assertThat(componentsOf(Transform.class))
                .describedAs("the transform moves, turns and stretches the sign, and each of those is a" + " key")
                .containsExactlyInAnyOrderElementsOf(MOVEMENT.keySet());
    }

    @Test
    @DisplayName("every one of those keys is written in the file we ship, so it is found without asking")
    void theshippedFileNamesThemAll() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        for (String key : keysInOrder()) {
            // Commented out is enough and is usually right: a key that is off until somebody writes it
            // leaves the library's own answer standing. What is not enough is a key nobody can find.
            assertThat(shipped)
                    .describedAs(
                            "hologram.conf never mentions '%s', so an operator would have to read"
                                    + " our source to learn it exists",
                            key)
                    .containsPattern("(?m)^\\s*#?\\s*" + key + "\\s*[={]");
        }
    }

    @Test
    @DisplayName("every one of them is read out of the file and lands on the sign")
    void everykeyIsRead(@TempDir Path folder) throws IOException {
        SignFile.Look look = fileOf(folder, EVERYTHING).appearance();

        assertThat(look.billboard()).isEqualTo(Display.Billboard.FIXED);
        assertThat(look.seeThrough()).isTrue();
        assertThat(look.textShadow()).isFalse();
        assertThat(look.lineWidth()).isEqualTo(120);
        assertThat(look.viewRange()).isEqualTo(2.0f);
        assertThat(look.scale()).isEqualTo(1.5f);
        assertThat(look.scaleX()).isEqualTo(2.0f);
        assertThat(look.scaleY()).isEqualTo(3.0f);
        assertThat(look.scaleZ()).isEqualTo(4.0f);
        assertThat(look.glow()).isEqualTo(Color.fromRGB(0xff0000));
        assertThat(look.background()).isEqualTo(Color.fromRGB(0x0000ff));
        assertThat(look.textOpacity()).isEqualTo((byte) 200);
        assertThat(look.brightness()).isEqualTo(new Display.Brightness(15, 7));
        assertThat(look.alignment()).isEqualTo(TextDisplay.TextAlignment.RIGHT);
        assertThat(look.shadowRadius()).isEqualTo(0.5f);
        assertThat(look.shadowStrength()).isEqualTo(0.25f);
        assertThat(look.translateX()).isEqualTo(1.0f);
        assertThat(look.translateY()).isEqualTo(2.0f);
        assertThat(look.translateZ()).isEqualTo(3.0f);
        assertThat(look.yaw()).isEqualTo(45.0f);
        assertThat(look.pitch()).isEqualTo(10.0f);
    }

    @Test
    @DisplayName("a value nobody wrote is not sent, so the library's own answer stands")
    void whatWasNotWrittenIsNotChosenForThem(@TempDir Path folder) throws IOException {
        SignFile.Look look = fileOf(folder, "lines = [\"<body>hello\"]\nappearance { scale = 1.4 }\n")
                .appearance();

        assertThat(look.glow()).isNull();
        assertThat(look.background()).isNull();
        assertThat(look.textOpacity()).isNull();
        assertThat(look.brightness()).isNull();
        assertThat(look.alignment()).isNull();
        assertThat(look.shadowRadius()).isNull();
        assertThat(look.shadowStrength()).isNull();
        assertThat(look.scaleX())
                .describedAs("an axis nobody wrote is the scale they did write, so a sign stays square")
                .isNull();
    }

    private static List<String> keysInOrder() {
        List<String> keys = new java.util.ArrayList<>(KEYS.values());
        keys.addAll(MOVEMENT.values());
        keys.add("scale");
        return keys;
    }
}
