# Changelog

## [0.2.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.1.0...uxm-plots-v0.2.0) (2026-12-07)


### Features

* **message:** read German, Spanish, French, Portuguese and Russian ([#20](https://github.com/UXPLIMA/uxm-plots/issues/20)) ([9cf1ac2](https://github.com/UXPLIMA/uxm-plots/commit/9cf1ac2003618cf82901bf4792bd6b22f6b418f7))


### Bug Fixes

* **command:** answer a short or unknown command with its usage ([#31](https://github.com/UXPLIMA/uxm-plots/issues/31)) ([c87a93c](https://github.com/UXPLIMA/uxm-plots/commit/c87a93c35178094aa7bf5352cdec6f00e2f1b648)), closes [#30](https://github.com/UXPLIMA/uxm-plots/issues/30)
* **command:** give flags, boards, locks and contests the right reply ([#29](https://github.com/UXPLIMA/uxm-plots/issues/29)) ([cda8b50](https://github.com/UXPLIMA/uxm-plots/commit/cda8b50505d9cd6fcefe5b2746141a621e7999a0)), closes [#28](https://github.com/UXPLIMA/uxm-plots/issues/28)
* **config:** grant admin nodes via admin.* and lift bans in the window ([#23](https://github.com/UXPLIMA/uxm-plots/issues/23)) ([5b93539](https://github.com/UXPLIMA/uxm-plots/commit/5b9353936912cccbdead15ebd029570c39262a9f))
* **core:** hang a planted board above the ground and move it on reload ([#27](https://github.com/UXPLIMA/uxm-plots/issues/27)) ([ff90778](https://github.com/UXPLIMA/uxm-plots/commit/ff907787dfa63c19afbe0417d2e23ae0b5c953f3)), closes [#25](https://github.com/UXPLIMA/uxm-plots/issues/25)
* **menu:** draw window titles without colour ([#22](https://github.com/UXPLIMA/uxm-plots/issues/22)) ([d1c1df7](https://github.com/UXPLIMA/uxm-plots/commit/d1c1df7ffc6240c67782bb1fd52970ce5d20aec5))
* **menu:** mark the tab on screen and read shop and gallery tiles right ([#35](https://github.com/UXPLIMA/uxm-plots/issues/35)) ([394a46b](https://github.com/UXPLIMA/uxm-plots/commit/394a46b8dad6aed2f676c3b0ba9c3f011c07e4c6)), closes [#34](https://github.com/UXPLIMA/uxm-plots/issues/34)
* **message:** paint the theme's roles in sign and board lines ([#26](https://github.com/UXPLIMA/uxm-plots/issues/26)) ([40f842c](https://github.com/UXPLIMA/uxm-plots/commit/40f842c934a79fe9ffcd539bc5462b3de30618f9)), closes [#24](https://github.com/UXPLIMA/uxm-plots/issues/24)
* **message:** read money, time left and counts the way players say them ([#33](https://github.com/UXPLIMA/uxm-plots/issues/33)) ([06562f5](https://github.com/UXPLIMA/uxm-plots/commit/06562f5030f000085ee7a9af1d2543120e7ff382)), closes [#32](https://github.com/UXPLIMA/uxm-plots/issues/32)

## [0.1.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.0.1...uxm-plots-v0.1.0)

### Changed

- The documentation has an operator guide.
- The shipped comments speak to the server owner; notes meant for developers are gone.
- The shipped `config.conf` lists `storage` right after `language`, and `menu` last.
- The SQLite database lives under data/ and moves there by itself on the first start. The config copy is in backups/.
- Protection, rating, contests and network live in their own files. An existing config.conf is split automatically on the first start.
- Leaderboards in config.conf is now leaderboard, contests.vote-reward.timezone is now time-zone, and editors/ is now editor/. The first start moves them; a setup that copies these files should use the new names.
- Use the shared names for boards, zones and editors.

### Fixed

- Point the plugin website at uxplima.com.

## 0.0.1 (2026-10-27)

### Changed

- Versions restart at 0.0.1 under the UXPLIMA repository standard. Commands, permissions, configuration files and stored data stay as they were.
- The jar and a `SHA256SUMS` file are attached to every release.
