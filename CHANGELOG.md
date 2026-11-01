# Changelog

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
