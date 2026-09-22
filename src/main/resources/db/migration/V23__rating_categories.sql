-- What a voter said part by part, when the operator asked for parts.
--
-- A table of its own rather than columns, because how many parts there are is the operator's and a
-- column per name would be a migration every time they changed their mind.
--
-- The primary key carries the category, so one player has one row per part and cannot have two. The
-- overall number stays in uxmplots_rating and is worked out from these: one opinion in three parts is
-- still one opinion, and the way this goes wrong everywhere else is three rows counting three times.
--
-- A row whose category the operator has since deleted is left alone rather than swept. It costs
-- nothing while the category is not named, and it is still there if they put the name back.
CREATE TABLE IF NOT EXISTS uxmplots_rating_category (
    world     VARCHAR(64) NOT NULL,
    x         INT         NOT NULL,
    z         INT         NOT NULL,
    player_id VARCHAR(36) NOT NULL,
    category  VARCHAR(32) NOT NULL,
    stars     INT         NOT NULL,
    PRIMARY KEY (world, x, z, player_id, category)
);
