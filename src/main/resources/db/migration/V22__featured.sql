-- The gallery's two rows: what the staff pinned, and what a player paid to show.
--
-- One table and a column saying which row, rather than two tables. They are the same shape and the
-- difference between them is a rule about where they are drawn, not about what is written down.
--
-- There is no "showing" column. Whether a row is on the wall is the clock's answer, worked out from
-- from_at and until_at on every draw. A stored flag would be wrong between the moment a sponsorship
-- runs out and the moment a sweep got to it, which is exactly the moment somebody paid for.
--
-- A build can be in both rows at once. Staff may pin something a player has also paid for, and the two
-- claims are different claims: the primary key is the pair.
CREATE TABLE IF NOT EXISTS uxmplots_featured (
    world    VARCHAR(64) NOT NULL,
    x        INT         NOT NULL,
    z        INT         NOT NULL,
    row_kind VARCHAR(16) NOT NULL,
    put_by   VARCHAR(36) NOT NULL,
    from_at  BIGINT      NOT NULL,
    until_at BIGINT      NOT NULL,
    PRIMARY KEY (world, x, z, row_kind)
);
