-- What visitors have written on a plot.
--
-- Several rows per player per plot, unlike a rating. A rating is an opinion and a second one
-- replaces the first; a note is a visit, and somebody who comes back a month later has something
-- else to say. The cooldown is what stops a book becoming a wall of one person.
--
-- The key is the plot, the author and the moment, because that is how a note is named: "the one
-- from yesterday" is what a player means, and a generated number would be a second thing to store
-- and a second thing to show them.
--
-- pinned is 1 for the one note the owner put at the top. One per plot, which the plugin keeps: SQL
-- cannot say "at most one row per plot has this" without a trigger, and a trigger is a rule living
-- somewhere nobody reading the plugin would look.
CREATE TABLE IF NOT EXISTS uxmplots_note (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    author_id   VARCHAR(36)  NOT NULL,
    written_at  BIGINT       NOT NULL,
    note        VARCHAR(256) NOT NULL,
    pinned      INT          NOT NULL,
    PRIMARY KEY (world, x, z, author_id, written_at)
);
