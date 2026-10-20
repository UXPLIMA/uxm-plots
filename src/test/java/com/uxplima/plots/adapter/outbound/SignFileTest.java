package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the sign over a plot says.
 *
 * <p>The line worth testing is the empty one. A plot nobody has rated has no rating, and an operator who
 * wrote a rating line gets a blank strip floating between the owner's name and the tags, which reads as a
 * fault in the plugin rather than as a build nobody has looked at yet. Every other case here is the file
 * being read the way an operator would expect after editing it on a running server.
 */
final class SignFileTest {

    private static SignFile fileOf(Path folder, String body) throws IOException {
        Path file = folder.resolve("hologram.conf");
        Files.writeString(file, body, StandardCharsets.UTF_8);
        return new SignFile(file, line -> {});
    }

    private static List<String> plainLinesOf(SignFile file, Map<String, String> words) {
        List<String> read = new ArrayList<>();
        for (Component line : file.linesFor(words)) {
            read.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return read;
    }

    @Nested
    @DisplayName("the lines")
    final class Lines {

        /** A line naming a catalogue line is read for the viewer first, and the plot's words land in it after. */
        @Test
        @DisplayName("a line naming a catalogue line is read for the viewer, then filled")
        void aKeyedLineIsReadThenFilled(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, "lines = [\"@plot.sign.votes\"]\n");
            Map<String, String> turkish = Map.of("@plot.sign.votes", "%plot_votes% oy");

            List<String> read = new ArrayList<>();
            for (Component line : file.linesFor(Map.of("plot_votes", "3"), line -> turkish.getOrDefault(line, line))) {
                read.add(PlainTextComponentSerializer.plainText().serialize(line));
            }

            assertThat(read).containsExactly("3 oy");
        }

        @Test
        @DisplayName("are the operator's words with this plugin's own words written into them")
        void filled(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, "lines = [\"<body>%plot_owner%\", \"<dim>%plot_visits% visitors\"]\n");

            // The theme's own tags are not installed in a test, so MiniMessage leaves them standing. What
            // matters here is that the words landed and that there are two lines.
            assertThat(plainLinesOf(file, Map.of("plot_owner", "Sirac", "plot_visits", "12")))
                    .hasSize(2)
                    .anyMatch(line -> line.contains("Sirac"))
                    .anyMatch(line -> line.contains("12 visitors"));
        }

        @Test
        @DisplayName("that come back empty are not drawn")
        void emptyOnesAreDropped(@TempDir Path folder) throws IOException {
            SignFile file =
                    fileOf(folder, "lines = [\"<body>%plot_owner%\", \"<body>%plot_rating%\", \"<dim>tags\"]\n");

            // A plot nobody has rated has no rating. An operator who wrote a rating line would otherwise
            // get a blank strip floating between the owner's name and the tags, which reads as a fault in
            // the plugin rather than as a build nobody has looked at yet.
            assertThat(plainLinesOf(file, Map.of("plot_owner", "Sirac", "plot_rating", "")))
                    .hasSize(2)
                    .anyMatch(line -> line.contains("Sirac"))
                    .anyMatch(line -> line.contains("tags"))
                    .noneMatch(line -> line.contains("%plot_rating%"));
        }

        @Test
        @DisplayName("that name only empty words are not drawn, whatever else the operator wrote around them")
        void aLineAboutNothingIsDropped(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(
                    folder,
                    "lines = [\"won %plot_honours% times, best %plot_honours_best%\","
                            + " \"tipped %plot_tips%\", \"level %plot_level%, %plot_tips%\"]\n");

            // The shipped sign wrote both of the first two, and on a plot that had won nothing and been
            // tipped nothing it drew "won  times, best" and "tipped" under every such build.
            assertThat(plainLinesOf(
                            file,
                            Map.of("plot_honours", "", "plot_honours_best", "", "plot_tips", "", "plot_level", "3")))
                    .describedAs("a line with one word that answered is still a line about something")
                    .containsExactly("level 3, ");
        }

        @Test
        @DisplayName("keep a word the vocabulary does not answer, so a typo is visible rather than silent")
        void unknownWord(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, "lines = [\"<body>%plot_ownr%\"]\n");

            assertThat(plainLinesOf(file, Map.of("plot_owner", "Sirac")))
                    .hasSize(1)
                    .anyMatch(line -> line.contains("%plot_ownr%"));
        }
    }

    @Test
    @DisplayName("no file means no sign anywhere")
    void nofile(@TempDir Path folder) {
        SignFile file = new SignFile(folder.resolve("hologram.conf"), line -> {});

        assertThat(file.enabled()).isFalse();
        assertThat(file.lineCount()).isZero();
    }

    @Test
    @DisplayName("a file with no lines is a file that says nothing, so no sign is drawn")
    void nolines(@TempDir Path folder) throws IOException {
        SignFile file = fileOf(folder, "enabled = true\nlines = []\n");

        assertThat(file.enabled())
                .describedAs("enabled with nothing to say is a sign that would be an empty box in the air")
                .isFalse();
    }

    @Test
    @DisplayName("enabled = false turns it off with the lines still written")
    void turnedOff(@TempDir Path folder) throws IOException {
        SignFile file = fileOf(folder, "enabled = false\nlines = [\"<body>hello\"]\n");

        assertThat(file.enabled()).isFalse();
        assertThat(file.lineCount())
                .describedAs("the operator's words are kept, so turning it back on is one word")
                .isEqualTo(1);
    }

    @Nested
    @DisplayName("the appearance")
    final class Look {

        @Test
        @DisplayName("is read out of the file")
        void read(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, """
                    lines = ["<body>hello"]
                    height = 4.5
                    appearance {
                      billboard = "FIXED"
                      see-through = true
                      text-shadow = false
                      line-width = 120
                      view-range = 2.0
                      scale = 1.5
                    }
                    """);

            assertThat(file.height()).isEqualTo(4.5d);
            assertThat(file.appearance().billboard()).isEqualTo(org.bukkit.entity.Display.Billboard.FIXED);
            assertThat(file.appearance().seeThrough()).isTrue();
            assertThat(file.appearance().textShadow()).isFalse();
            assertThat(file.appearance().lineWidth()).isEqualTo(120);
            assertThat(file.appearance().viewRange()).isEqualTo(2.0f);
            assertThat(file.appearance().scale()).isEqualTo(1.5f);
        }

        @Test
        @DisplayName("falls back rather than refusing when a word is not one we know")
        void unknownWord(@TempDir Path folder) throws IOException {
            List<String> said = new ArrayList<>();
            Path file = folder.resolve("hologram.conf");
            Files.writeString(
                    file,
                    "lines = [\"<body>hello\"]\nappearance { billboard = \"SIDEWAYS\" }\n",
                    StandardCharsets.UTF_8);

            SignFile read = new SignFile(file, said::add);

            // One word in one file must never cost a server its signs, and the operator has to be told.
            assertThat(read.enabled()).isTrue();
            assertThat(read.appearance().billboard()).isEqualTo(org.bukkit.entity.Display.Billboard.CENTER);
            assertThat(said).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("the themes")
    final class Themes {

        @Test
        @DisplayName("change what they say and keep the rest of what the operator wrote")
        void changeOneThing(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, """
                    lines = ["<body>hello"]
                    appearance { billboard = "FIXED", line-width = 120, scale = 1.0 }
                    themes {
                      big { scale = 2.0 }
                    }
                    """);

            // Requirement seventy one sells these, so an operator writing one number means one number. A
            // theme read against nothing would be a theme that quietly forgets the line width they set
            // for every sign on the server.
            assertThat(file.appearanceOf("big").scale()).isEqualTo(2.0f);
            assertThat(file.appearanceOf("big").lineWidth()).isEqualTo(120);
            assertThat(file.appearanceOf("big").billboard()).isEqualTo(org.bukkit.entity.Display.Billboard.FIXED);
        }

        @Test
        @DisplayName("are what a plot wears, and the operator's own look is what it wears without one")
        void theoperatorsLookIsTheDefault(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, """
                    lines = ["<body>hello"]
                    appearance { scale = 1.0 }
                    themes {
                      big { scale = 2.0 }
                    }
                    """);

            assertThat(file.appearanceOf(null).scale()).isEqualTo(1.0f);
            assertThat(file.appearanceOf("").scale()).isEqualTo(1.0f);
            assertThat(file.themes()).containsExactly("big");
        }

        @Test
        @DisplayName("a name nothing answers is a choice that is no longer on offer, not a fault")
        void anunknownThemeIsTheDefault(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, """
                    lines = ["<body>hello"]
                    appearance { scale = 1.4, line-width = 120 }
                    themes {
                      big { scale = 2.0 }
                    }
                    """);

            // The operator took an entry out of the catalogue and somebody's plot still names it. Every
            // other personality choice goes quietly back to the server's own answer in that case, and a
            // sign that refused to draw would be the one place it did not.
            //
            // The operator's numbers are deliberately not the shipped ones. A first version of this used
            // a scale of one, which is what a sign falls to when it falls all the way to the plainest
            // look, so a break that fell past the operator's own appearance passed it.
            assertThat(file.appearanceOf("gone").scale()).isEqualTo(1.4f);
            assertThat(file.appearanceOf("gone").lineWidth()).isEqualTo(120);
        }

        @Test
        @DisplayName("a file with no themes block has no themes, which is every file until somebody writes one")
        void nothemesIsFine(@TempDir Path folder) throws IOException {
            SignFile file = fileOf(folder, """
                    lines = ["<body>hello"]
                    appearance { scale = 1.4 }
                    """);

            assertThat(file.themes()).isEmpty();
            assertThat(file.appearanceOf("big").scale()).isEqualTo(1.4f);
        }
    }
}
