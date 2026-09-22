-- What one server tells the others has happened, when the transport is the database.
--
-- A row says what changed and never what it changed to. A row carrying the plot's contents would be a
-- second copy of the truth travelling beside the first and arriving in a different order, and the two
-- would disagree the first time anybody claimed and renamed a plot in the same second.
--
-- sender is the server's own id, written so a server can skip its own rows. Redis pub/sub hands a
-- publisher its own messages back and so does a table everybody reads, so the skipping is the same
-- problem for both transports and is solved in the same place.
--
-- The rows are swept by age rather than by having been read, because there is no "read by everybody":
-- a server that was off for a week should not hold the whole estate's rows open.
CREATE TABLE IF NOT EXISTS uxmplots_change (
    id      BIGINT      NOT NULL,
    sent_at BIGINT      NOT NULL,
    sender  VARCHAR(64) NOT NULL,
    kind    VARCHAR(16) NOT NULL,
    about   VARCHAR(96) NOT NULL,
    PRIMARY KEY (id)
);
