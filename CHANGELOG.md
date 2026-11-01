# Changelog

## [0.1.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.0.1...uxm-plots-v0.1.0) (2026-11-01)


### ⚠ BREAKING CHANGES

* **storage:** the SQLite database lives under data/ and moves there by itself on the first start. The config copy is in backups/.
* **config:** protection, rating, contests and network live in their own files. An existing config.conf is split automatically on the first start.
* **config:** leaderboards in config.conf is now leaderboard, contests.vote-reward.timezone is now time-zone, and editors/ is now editor/. The first start moves them; a setup that copies these files should use the new names.

### Features

* **storage:** keep the database in data/, config copies in backups/ ([#18](https://github.com/UXPLIMA/uxm-plots/issues/18)) ([33ea319](https://github.com/UXPLIMA/uxm-plots/commit/33ea319173a72ea32af5bcdc14b15aae4f658981))


### Bug Fixes

* **build:** point the plugin website at uxplima.com ([#9](https://github.com/UXPLIMA/uxm-plots/issues/9)) ([698d5a5](https://github.com/UXPLIMA/uxm-plots/commit/698d5a5697eb81d4b3dadd84d91eb13b6bb5d806))


### Code Refactoring

* **config:** give the four largest features their own files ([#17](https://github.com/UXPLIMA/uxm-plots/issues/17)) ([5d95cf5](https://github.com/UXPLIMA/uxm-plots/commit/5d95cf5b0e21d57007c7a0c9c25d5ce268315ae6))
* **config:** use the shared names for boards, zones and editors ([#15](https://github.com/UXPLIMA/uxm-plots/issues/15)) ([f5a519a](https://github.com/UXPLIMA/uxm-plots/commit/f5a519aa345146872855b0aa59f7246aa262bd5a))

## 0.0.1 (2026-10-27)

### Changed

- Versions restart at 0.0.1 under the UXPLIMA repository standard. Commands, permissions, configuration files and stored data stay as they were.
- The jar and a `SHA256SUMS` file are attached to every release.
