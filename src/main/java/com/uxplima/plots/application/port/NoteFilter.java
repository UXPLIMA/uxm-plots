package com.uxplima.plots.application.port;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * Somebody else's opinion of what a visitor wrote.
 *
 * <p>Requirement forty four asks for a word filter <b>hook</b>, which is a different thing from the word
 * list beside it. The list is the operator writing down words they will not have, and it is theirs. The
 * hook is for the filter they already run: every server of any size has one, it knows things this plugin
 * never will, and it is kept up to date by somebody whose job that is. A plot plugin that shipped its own
 * opinion of language would be a second filter disagreeing with the first, and the one people notice is
 * whichever lets something through.
 *
 * <p><b>This is the mechanism and never the game.</b> Nothing here knows a word. It is registered with the
 * server's own service manager by whatever plugin does the filtering, and it is looked up fresh each time,
 * so a filter that arrives after this plugin does is still found and one that goes away is let go.
 *
 * <p>The answer is the note as it should be written, which is one contract covering both things a filter
 * does. Handing back a different string is cleaning; handing back nothing is refusing. A contract with a
 * separate yes and a separate rewrite would be two calls and one of them would be forgotten.
 *
 * <p><b>It is called on whichever thread the note arrived on and it is somebody else's code.</b> A filter
 * that goes to a web service will hold that thread for as long as it takes.
 */
@FunctionalInterface
@NullMarked
public interface NoteFilter {

    /** A server with nothing registered, which is every server until somebody registers something. */
    NoteFilter EVERYTHING = Optional::of;

    /**
     * What should be written, or nothing at all.
     *
     * @param note what the visitor typed, already within the operator's length
     * @return the text to keep, which may be the same one cleaned, or empty to refuse the note
     */
    Optional<String> passed(String note);

    /** The filter, with a null reading as the one that allows everything. */
    static NoteFilter orEverything(@org.jspecify.annotations.Nullable NoteFilter found) {
        return Objects.requireNonNullElse(found, EVERYTHING);
    }
}
