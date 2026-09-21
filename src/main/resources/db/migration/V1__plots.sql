-- One row per claimed plot. An unclaimed plot has no row at all: the grid already says where every plot
-- is, so a row for each one would be millions of rows saying nothing.
--
-- world, x, z are the plot's identity and they never change. The display name is on top of them and may
-- change or go away, which is why nothing else keys off it.
CREATE TABLE IF NOT EXISTS uxmplots_plot (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    owner_id    VARCHAR(36)  NOT NULL,
    plot_name   VARCHAR(255) NULL,
    claimed_at  BIGINT       NOT NULL,
    PRIMARY KEY (world, x, z)
);

-- Who may do what on a plot, one row per player per grade. A grade per row rather than a set in one
-- column, so a grade can be granted or taken away without reading and rewriting the others, and so a
-- query can ask who may build without parsing anything.
CREATE TABLE IF NOT EXISTS uxmplots_member (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    grade       VARCHAR(16)  NOT NULL,
    PRIMARY KEY (world, x, z, player_id, grade)
);

-- Who may not come in, whatever else they hold.
CREATE TABLE IF NOT EXISTS uxmplots_ban (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    PRIMARY KEY (world, x, z, player_id)
);

-- What a player's plot list and a limit check both ask for.
CREATE INDEX IF NOT EXISTS uxmplots_plot_owner ON uxmplots_plot (owner_id);
