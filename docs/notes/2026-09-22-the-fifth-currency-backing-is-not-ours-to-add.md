# The fifth currency backing is not ours to add

Date: 2026-09-22
Found while: reading requirement 66 to claim it.

## What the brief asks for

Requirement 66 names five things a currency may be backed by: an item, experience, a
placeholder with two commands, Vault, and Treasury.

`currencies.conf` documents four and `CurrencyFiles` knows four. A file that writes
`type = "treasury"` is answered in the console with "its type is 'treasury', which this
release does not know" and the currency reads as not ready, which is the right behaviour
for a type nobody implemented and is not the same as having implemented it.

## Why it is not added here

The four that exist are backed two ways. An item and experience live inside the player and
are read straight off them. Vault is reached through `EconomyBridge` in uxmLib, which
resolves classic Vault first and VaultUnlocked after it and hands back a dummy when neither
is there.

A Treasury backing is the same shape as the Vault one: a third party economy API, reached
past a presence guard, behind one interface every caller already speaks. **That is a
mechanism and CONTRACT.md puts mechanisms in uxmLib.** Writing it inside uxmPlots would put
a Treasury adapter in a plot plugin and leave the next plugin to write its own, which is
the thing the economy bridge exists to stop.

So the work is a `TreasuryEconomy` beside `VaultEconomy` and `VaultUnlockedEconomy`, a
version of uxmLib published, and one `case TREASURY` here. It crosses two repositories and
a release, and this loop is on uxmPlots.

## The question underneath it

Treasury was written as the successor to Vault and then VaultUnlocked was written as the
successor to Vault as well. uxmLib already speaks VaultUnlocked. Whether Treasury is still
worth a bridge in 2026 is a judgement about what servers actually run, and it is the
owner's.

If the answer is no, requirement 66 should lose the word rather than this staying open: a
brief that names a backing nobody will build is a brief that reads as unfinished for ever.

## What is true meanwhile

Requirement 66 is not claimed. The rest of it holds and is tested: the file is in the shape
uxmAuction uses, every price in every shipped file names a currency the file declares, and
`EveryShippedPriceWorksBareTest` holds that every one of them works on a server with
nothing installed.

## Resolved

The mechanism arrived in uxmLib as `TreasuryWallet` (in 0.111.0), which is where this note said it
belonged, and uxmPlots builds on it: a currency whose type is `treasury` is a `TreasuryCurrency`,
naming the Treasury currency it spends and how long a call may wait. Requirement 66 is claimed by
`TreasuryCurrencyTest`.

It needed one change the four other backings did not. `Payments` chose a lane from
`paysOffline()`, which answered two questions at once: can an absent player be reached, and does
the money live inside the player. Treasury is the one backing where they part. Its API takes a
player, so an absent one cannot be reached, and it waits on its economy for every answer, so it
must never move on a region's thread. `Currency.livesInThePlayer()` asks the second question on
its own, answers as before for every other backing, and `PaymentsLaneTest` holds all three shapes.
