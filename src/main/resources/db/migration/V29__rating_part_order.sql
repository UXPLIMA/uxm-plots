-- The order a voter's parts were scored in.
--
-- A rating is read back into a map in row order, and the row order is the engine's: SQLite hands rows back
-- in the order they were written, MySQL and MariaDB in primary key order, which is the alphabet. A window
-- then drew detail, effort, theme on one server and theme, detail, effort on another. The position is
-- written with the part and the read sorts on it, so every engine answers in the operator's order.
--
-- A part written before this has position 0, and the parts of one vote then sort by name, as they did on
-- MySQL already.
ALTER TABLE {prefix}rating_category ADD COLUMN position INT NOT NULL DEFAULT 0;
