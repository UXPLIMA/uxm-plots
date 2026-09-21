-- How a plot presents itself: who may arrive, and whether the gallery shows it at all.
--
-- A plot with no row here is open and listed, the same way a flag nobody touched has no row. An
-- owner who never opened the window costs nothing, and a default the operator changes reaches
-- every plot that never disagreed with it.
--
-- policy is 'open', 'trusted' or 'closed'. A value this version does not know is read as the
-- default rather than thrown over, so a row written by a newer release cannot stop an older one.
-- hidden is 1 when the owner asked the gallery to leave it out. Closed and hidden are separate on
-- purpose: locking a gate and hiding a build are two decisions, and a product that ties them
-- together makes an owner choose between privacy and credit.
CREATE TABLE IF NOT EXISTS uxmplots_listing (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    policy      VARCHAR(16)  NOT NULL,
    hidden      INT          NOT NULL,
    PRIMARY KEY (world, x, z)
);

-- The words a plot wears, one row each. Which words exist is catalogues/tags.conf and not this
-- table: a tag the operator removes from the file stops being offered and the rows that carry it
-- are left alone, because an operator who removes a tag for a month has not asked to erase what
-- every builder wrote.
--
-- No index on tag. The gallery filters in memory over the plots the repository already holds, so
-- an index here would be a write cost paid for a read nobody makes.
CREATE TABLE IF NOT EXISTS uxmplots_tag (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    tag         VARCHAR(24)  NOT NULL,
    PRIMARY KEY (world, x, z, tag)
);
