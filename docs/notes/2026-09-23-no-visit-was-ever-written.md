# No visit was ever written

Date: 2026-09-23
Found while: reading every store back through a real database.

## What happened

`SqlVisitRepository` passed the key of its upsert as one string, `"world, x, z, player_id"`. The
library read that as the name of one column. No bound column has that name, so it refused the
statement.

The statement was built before the `try` that logs a failed write. So the refusal was thrown out of
the worker task, past the plugin's own warning. What the server log could show was the scheduler's
generic line about a task that threw, once for every visit, with no `event=` name an operator would
search for. Every visit was held in memory and none reached the disk. After
a restart, every plot had no visitors: the count on the list, the trend and "you were last here" all
started again from nothing.

It went unseen because no test had ever written a store to a database. Every test of a visit read
the count held in memory.

## The rule

- A key of more than one column is a list, one name per column.
- A statement is built inside the `try` that reports its failure, so a refusal on a worker thread is
  logged under the plugin's own event name.
- Every store is tested against a real SQLite file: written through one instance, read back through
  a second that shares only the file. The `*StorageRoundTripTest` classes do this.

## Resolved

The same day. The key is a list, the statement is built inside the `try`, and
`SocialStorageRoundTripTest` records two visits, restarts the store and reads one visitor back.
