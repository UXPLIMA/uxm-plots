package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A channel for the people standing in one plot, with a door the owner holds and a window for staff.
 *
 * <p>Requirement forty seven is three clauses and each of them is a different kind of mistake.
 *
 * <p><b>Its own format.</b> A line drawn once and broadcast is a line every reader gets in whichever
 * language the console happens to be set to. A channel is a handful of people, so it is drawn for each of
 * them, and what they read is a key an operator rewrites rather than a sentence in Java.
 *
 * <p><b>The owner may close it.</b> Closed is not silenced: the line goes to the server as usual, because
 * a message that vanished would read as the server having eaten it. The player is told once rather than
 * once a line, and the branch is what makes it once.
 *
 * <p><b>Staff may read every channel with a node.</b> They read a different line from the people in the
 * plot, and they should: somebody watching six channels needs to know which one they are looking at and
 * somebody standing in a plot does not.
 *
 * <p>And one rule that is nobody's clause and everybody's problem: what a player typed goes in as a
 * placeholder and never as text. Somebody who typed a colour tag sees those characters. They do not
 * repaint the line, and they certainly do not get a click that runs a command for whoever reads it.
 */
final class APlotChannelIsOneRoomWithADoorTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path LISTENER =
            MAIN.resolve(Path.of("adapter", "inbound", "listener", "PlotChatListener.java"));

    private static final Path CHANNEL = MAIN.resolve(Path.of("adapter", "inbound", "PlotChat.java"));

    private static final Path KEYS = MAIN.resolve(Path.of("application", "message", "Keys.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs("there is no method matching '%s' any more, so this guard reads nothing", signature)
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
                    return code.substring(open, index + 1).replaceAll("\\s+", "");
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the line is drawn for each reader, in a format the operator wrote")
    void thelineIsDrawnForEachReader() throws IOException {
        String saying = bodyOf(codeOf(LISTENER), "private void say(Player speaker, PlotId plot, String said)");

        assertThat(saying)
                .describedAs("a line rendered once and broadcast is everybody reading the plugin's own"
                        + " words in whichever language the console happens to be set to")
                .contains("for(Playerlistener:server.getOnlinePlayers())")
                .contains("messages.send(")
                .contains("Keys.PLOT_CHAT_LINE");
        assertThat(codeOf(KEYS))
                .describedAs("and the format is a key with a default, which is how every line in this"
                        + " plugin is an operator's to rewrite")
                .contains("PLOT_CHAT_LINE(\"plot.chat.line\"");
    }

    @Test
    @DisplayName("what a player typed is a placeholder and never text")
    void whattheyTypedIsAPlaceholder() throws IOException {
        String saying = bodyOf(codeOf(LISTENER), "private void say(Player speaker, PlotId plot, String said)");

        // Nobody's clause and everybody's problem. A line built by putting what somebody typed into the
        // format is a line where a colour tag repaints it and a click tag runs a command for whoever
        // reads it.
        assertThat(saying)
                .describedAs("somebody who typed a tag sees those characters rather than what they do")
                .contains("Text.placeholder(\"message\",said)");
    }

    @Test
    @DisplayName("a closed channel sends the line to the server rather than nowhere, and says so once")
    void aclosedChannelIsNotASilence() throws IOException {
        String listening = bodyOf(codeOf(LISTENER), "public void onChat(AsyncChatEvent event)");

        // Closed is the owner's door, not a mute. The line going nowhere would read as the server having
        // eaten it, and a warning per message would be the plugin shouting over the conversation it just
        // refused to carry.
        assertThat(listening)
                .describedAs("the owner closed the channel, so the line is an ordinary line again")
                .contains("if(!flags.isOn(plot.get(),PlotFlag.CHAT))");
        int closed = listening.indexOf("PlotFlag.CHAT");
        int cancelled = listening.indexOf("event.setCancelled(true);");
        assertThat(closed)
                .describedAs("the flag is asked before the line is taken out of the server's chat, or a"
                        + " closed channel swallows it")
                .isLessThan(cancelled);
        assertThat(listening)
                .describedAs("and told once, which the branch is what makes")
                .contains("if(chat.tellOnceThatItIsClosed(speaker.getUniqueId(),plot.get()))");
        assertThat(listening.indexOf("chat.heardIn(speaker.getUniqueId());"))
                .describedAs("a line carried by an open channel makes the next shut one news again. Without it"
                        + " a plot that reopened and shut again says nothing the second time")
                .isGreaterThan(cancelled);
    }

    @Test
    @DisplayName("staff read every channel behind a node, and read a different line from the room")
    void staffReadADifferentLine() throws IOException {
        String saying = bodyOf(codeOf(LISTENER), "private void say(Player speaker, PlotId plot, String said)");

        assertThat(saying)
                .describedAs("somebody watching six channels needs to know which one they are looking at,"
                        + " and somebody standing in a plot does not")
                .contains("listener.hasPermission(PlotChat.SPY)")
                .contains("watching?Keys.PLOT_CHAT_WATCHED:Keys.PLOT_CHAT_LINE");
        assertThat(saying)
                .describedAs("a watcher who is standing in the plot is in the room rather than at the"
                        + " window, or staff would read every line twice")
                .contains("booleanwatching=!inside&&listener.hasPermission(PlotChat.SPY)");
        assertThat(codeOf(CHANNEL))
                .describedAs("and the node is a node, so an operator decides who holds it")
                .contains("SPY = \"uxmplots.chat.spy\"");
    }

    @Test
    @DisplayName("somebody another plugin has muted is muted here too")
    void amuteIsObeyed() throws IOException {
        String listening = codeOf(LISTENER).replaceAll("\\s+", "");

        // A mute every other channel on the server obeyed and this one did not would be the first thing
        // anybody found, and it would be found by the person who was muted.
        assertThat(listening)
                .describedAs(
                        "taking a line out of the server's chat is not a reason to carry one nobody" + " else would")
                .contains("@EventHandler(priority=EventPriority.LOW,ignoreCancelled=true)publicvoidonChat(");
    }
}
