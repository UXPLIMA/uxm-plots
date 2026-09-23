package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Signing somebody's guestbook, and the owner keeping it.
 *
 * <p>The cases below are the ones that decide whether the feature is worth having. An owner who can write
 * in their own book writes their own reviews. A visitor with no cooldown turns a book into a wall. A book
 * with no limit grows until the window cannot draw it. And the pinned note has to survive all three, or
 * pinning means nothing.
 */
final class GuestbookTest {

    private static final Instant NOON = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeGuestbookRepository notes = new FakeGuestbookRepository();

    private Instant now = NOON;
    private Guestbook.Rules rules = new Guestbook.Rules(120, List.of(), Duration.ofHours(1), 50);

    /** What the server's own filter says. Everything through, until a test says otherwise. */
    private com.uxplima.plots.application.port.NoteFilter filter =
            com.uxplima.plots.application.port.NoteFilter.EVERYTHING;

    private final Guestbook guestbook = new Guestbook(plots, notes, () -> rules, () -> filter, new Clock() {

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });

    @Test
    @DisplayName("a merged build has one book, written from any square and read from any other")
    void aMergeHasOneBook() {
        PlotId member = PlotId.of("creative", 2, 2);
        plots.given(Plot.claimedBy(id, owner, NOON));
        plots.merge(member, id);

        guestbook.sign(visitor, member, "Lovely roof.");

        assertThat(guestbook.of(id)).hasSize(1);
        assertThat(guestbook.of(member))
                .describedAs("the same book from the other square")
                .hasSize(1);
        assertThat(guestbook.sign(visitor, id, "Again"))
                .describedAs("and the same wait, so a second square is not a second note")
                .isInstanceOf(Guestbook.Outcome.TooSoon.class);
    }

    @Nested
    @DisplayName("signing")
    final class Signing {

        @Test
        @DisplayName("writes a line a visitor left")
        void writesAVisitorsLine() {
            plots.given(Plot.claimedBy(id, owner, NOON));

            Guestbook.Outcome outcome = guestbook.sign(visitor, id, "  Lovely roof.  ");

            assertThat(outcome).isInstanceOf(Guestbook.Outcome.Written.class);
            assertThat(guestbook.of(id)).singleElement().satisfies(note -> {
                assertThat(note.text().value()).isEqualTo("Lovely roof.");
                assertThat(note.pinned()).isFalse();
            });
        }

        @Test
        @DisplayName("refuses the owner and everybody who builds there, because they are not visiting")
        void refusesTheOnesWhoBuildThere() {
            plots.given(Plot.claimedBy(id, owner, NOON).withMember(member, Set.of(TrustGrade.BUILD)));

            assertThat(guestbook.sign(owner, id, "Great work by me")).isInstanceOf(Guestbook.Outcome.NotAVisitor.class);
            assertThat(guestbook.sign(member, id, "Great work by us"))
                    .isInstanceOf(Guestbook.Outcome.NotAVisitor.class);
            assertThat(notes.size()).isZero();
        }

        @Test
        @DisplayName("makes the same visitor wait, which is what stops a book becoming a wall")
        void makesThemWait() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            guestbook.sign(visitor, id, "First");

            now = NOON.plus(Duration.ofMinutes(20));
            assertThat(guestbook.sign(visitor, id, "Second")).isInstanceOf(Guestbook.Outcome.TooSoon.class);

            now = NOON.plus(Duration.ofMinutes(61));
            assertThat(guestbook.sign(visitor, id, "Second")).isInstanceOf(Guestbook.Outcome.Written.class);
        }

        @Test
        @DisplayName("lets anybody write at once when the operator set no wait")
        void obeysAnOperatorWhoWantsNoWait() {
            rules = new Guestbook.Rules(120, List.of(), Duration.ZERO, 50);
            plots.given(Plot.claimedBy(id, owner, NOON));

            guestbook.sign(visitor, id, "First");

            assertThat(guestbook.sign(visitor, id, "Second")).isInstanceOf(Guestbook.Outcome.Written.class);
        }

        @Test
        @DisplayName("says how many characters are allowed rather than a sentence nobody can act on")
        void saysTheLimit() {
            rules = new Guestbook.Rules(10, List.of(), Duration.ZERO, 50);
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(guestbook.sign(visitor, id, "far too many characters"))
                    .isEqualTo(new Guestbook.Outcome.TooLong(10));
        }

        @Test
        @DisplayName("refuses a word the operator will not have, whatever case it was typed in")
        void refusesAForbiddenWord() {
            rules = new Guestbook.Rules(120, List.of("badger"), Duration.ZERO, 50);
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(guestbook.sign(visitor, id, "What a BADGER of a build"))
                    .isInstanceOf(Guestbook.Outcome.NotAllowed.class);
            assertThat(notes.size()).isZero();
        }

        @Test
        @DisplayName("refuses markup, so nothing a visitor writes can repaint the window")
        void refusesMarkup() {
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(guestbook.sign(visitor, id, "<click:run_command:/op me>nice</click>"))
                    .isInstanceOf(Guestbook.Outcome.NotAllowed.class);
        }

        @Test
        @DisplayName("says so when nobody owns the plot")
        void refusesAnUnclaimedPlot() {
            assertThat(guestbook.sign(visitor, id, "Hello")).isInstanceOf(Guestbook.Outcome.NotClaimed.class);
        }
    }

    @Nested
    @DisplayName("keeping the book")
    final class Keeping {

        @Test
        @DisplayName("drops the oldest to make room, and never the pinned one")
        void makesRoomWithoutLosingThePinned() {
            rules = new Guestbook.Rules(120, List.of(), Duration.ZERO, 2);
            plots.given(Plot.claimedBy(id, owner, NOON));

            guestbook.sign(visitor, id, "Oldest");
            GuestbookNote oldest = guestbook.of(id).get(0);
            guestbook.pin(owner, id, oldest.author(), oldest.when());

            now = NOON.plusSeconds(60);
            guestbook.sign(other, id, "Middle");
            now = NOON.plusSeconds(120);
            guestbook.sign(visitor, id, "Newest");

            List<GuestbookNote> book = guestbook.of(id);
            assertThat(book).hasSize(2);
            assertThat(book.get(0).text().value()).isEqualTo("Oldest");
            assertThat(book.get(0).pinned()).isTrue();
            assertThat(book.get(1).text().value()).isEqualTo("Newest");
        }

        @Test
        @DisplayName("comes down to a limit the operator lowered on a running server")
        void comesDownToALoweredLimit() {
            rules = new Guestbook.Rules(120, List.of(), Duration.ZERO, 10);
            plots.given(Plot.claimedBy(id, owner, NOON));
            for (int index = 0; index < 6; index++) {
                now = NOON.plusSeconds(index);
                guestbook.sign(visitor, id, "Note " + index);
            }

            rules = new Guestbook.Rules(120, List.of(), Duration.ZERO, 2);
            now = NOON.plusSeconds(100);
            guestbook.sign(visitor, id, "The one that triggers it");

            assertThat(guestbook.of(id)).hasSize(2);
        }

        @Test
        @DisplayName("keeps one note at the top, so pinning a second takes the first down")
        void keepsOnePinned() {
            rules = new Guestbook.Rules(120, List.of(), Duration.ZERO, 50);
            plots.given(Plot.claimedBy(id, owner, NOON));
            guestbook.sign(visitor, id, "First");
            now = NOON.plusSeconds(60);
            guestbook.sign(other, id, "Second");

            List<GuestbookNote> book = guestbook.of(id);
            guestbook.pin(owner, id, book.get(1).author(), book.get(1).when());
            guestbook.pin(owner, id, book.get(0).author(), book.get(0).when());

            assertThat(guestbook.of(id).stream().filter(GuestbookNote::pinned).toList())
                    .singleElement()
                    .satisfies(note -> assertThat(note.text().value()).isEqualTo("Second"));
        }

        @Test
        @DisplayName("lets whoever wrote a note take it back without asking the owner")
        void letsAnAuthorTakeItBack() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            guestbook.sign(visitor, id, "I regret this");
            GuestbookNote note = guestbook.of(id).get(0);

            assertThat(guestbook.remove(visitor, id, note.author(), note.when()))
                    .isInstanceOf(Guestbook.Outcome.Removed.class);
            assertThat(guestbook.of(id)).isEmpty();
        }

        @Test
        @DisplayName("refuses a stranger who wants to tidy somebody else's book")
        void refusesAStranger() {
            plots.given(Plot.claimedBy(id, owner, NOON));
            guestbook.sign(visitor, id, "Mine");
            GuestbookNote note = guestbook.of(id).get(0);

            assertThat(guestbook.remove(other, id, note.author(), note.when()))
                    .isInstanceOf(Guestbook.Outcome.NotYours.class);
            assertThat(guestbook.pin(other, id, note.author(), note.when()))
                    .isInstanceOf(Guestbook.Outcome.NotYours.class);
            assertThat(guestbook.of(id)).hasSize(1);
        }

        @Test
        @DisplayName("says so when the note somebody named is not there any more")
        void saysWhenTheNoteIsGone() {
            plots.given(Plot.claimedBy(id, owner, NOON));

            assertThat(guestbook.remove(owner, id, visitor, NOON)).isInstanceOf(Guestbook.Outcome.NoSuchNote.class);
            assertThat(guestbook.pin(owner, id, visitor, NOON)).isInstanceOf(Guestbook.Outcome.NoSuchNote.class);
        }
    }

    @Test
    @DisplayName("a note the server's own filter would not have is held back and nothing is written")
    void afilterMayRefuse() {
        plots.given(Plot.claimedBy(id, owner, NOON));
        filter = note -> java.util.Optional.empty();

        Guestbook.Outcome outcome = guestbook.sign(visitor, id, "something the filter will not have");

        assertThat(outcome).isInstanceOf(Guestbook.Outcome.HeldBack.class);
        assertThat(guestbook.of(id))
                .describedAs(
                        "held back means not written. A note refused and stored is a note the owner" + " reads anyway")
                .isEmpty();
    }

    @Test
    @DisplayName("what is kept is what the filter handed back, not what the visitor typed")
    void whatIsKeptIsWhatCameBack() {
        plots.given(Plot.claimedBy(id, owner, NOON));
        filter = note -> java.util.Optional.of("cleaned up");

        guestbook.sign(visitor, id, "as it was typed");

        assertThat(guestbook.of(id))
                .singleElement()
                .satisfies(note -> assertThat(note.text().value())
                        .describedAs("checking the typed line and then storing it is a filter that cleans"
                                + " nothing, and both lines are right there and either one compiles")
                        .isEqualTo("cleaned up"));
    }

    @Test
    @DisplayName("a filter that cleans a forbidden word out lets the note through")
    void thefilterIsAskedFirst() {
        plots.given(Plot.claimedBy(id, owner, NOON));
        rules = new Guestbook.Rules(64, java.util.List.of("badger"), java.time.Duration.ZERO, 10);
        filter = note -> java.util.Optional.of(note.replace("badger", "friend"));

        Guestbook.Outcome outcome = guestbook.sign(visitor, id, "hello badger");

        assertThat(outcome)
                .describedAs("asked after the operator's list, a filter could never clean anything: the"
                        + " note would already have been refused for the word it was about to take out")
                .isInstanceOf(Guestbook.Outcome.Written.class);
        assertThat(guestbook.of(id))
                .singleElement()
                .satisfies(note -> assertThat(note.text().value()).isEqualTo("hello friend"));
    }

    @Test
    @DisplayName("with nothing registered, a note is written as it was typed")
    void withoutAFilterNothingChanges() {
        plots.given(Plot.claimedBy(id, owner, NOON));

        guestbook.sign(visitor, id, "as it was typed");

        assertThat(guestbook.of(id))
                .singleElement()
                .satisfies(note -> assertThat(note.text().value()).isEqualTo("as it was typed"));
    }
}
