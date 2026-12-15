-- The name each player last joined under.
--
-- A plot's owner, a guestbook author or a builder this server never met was written out as a 36 character id:
-- on a network a player who only ever played on another server has no name on this one. Every server writes
-- the name with the moment, so any server can name anybody who has been on the network.
ALTER TABLE {prefix}last_seen ADD COLUMN player_name VARCHAR(16) NOT NULL DEFAULT '';
