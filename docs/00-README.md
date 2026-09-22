# Document Index

> Read the documents in the order below. Each one is complete on its own, but it assumes
> that you read the earlier ones.

| # | File | Purpose | When to read |
|---|------|---------|--------------|
| 0 | `00-README.md` | This index | First |
| 1 | `01-architecture.md` | The layers, the package tree, and the fences | Before you touch any code |
| 2 | `02-build.md` | The build, the version catalog, and the shaded jar | Before you edit a build file |
| 3 | `03-conventions.md` | Names, comments, and configuration | Before every commit |
| 4 | `04-i18n.md` | The message key and the locale catalogs | Before you add any visible string |
| 5 | `05-testing.md` | What to test at which layer, and how to write a guard | Before you write a test |
| 6 | `06-ai-guidelines.md` | How Claude works in this repository | At the start of every session |
| 7 | `07-research.md` | How we study another plugin, and what we may take from it | Before you clone a competitor |
| 8 | `08-plots.md` | What the plugin does, and every knob an operator has | When you need the whole picture |
| n/a | `adr/` | Architecture decision records. Start at `adr/0000` | When you question a locked decision |
| n/a | `notes/` | Lessons and open defects | When you find a defect, and during a cleanup |
| n/a | `research/` | Our analysis of another plugin | When you study a competitor |

`scripts/check-docs.py` fails the build when this index and `docs/` disagree, in either
direction. Run it before you commit.

## How the documents relate

```
                    CLAUDE.md (root rules)
                           │
        ┌──────────────────┼──────────────────┐
        ▼                  ▼                  ▼
  06-ai-guidelines   01-architecture     03-conventions
        │                  │                  │
        │                  ├── 02-build       │
        │                  ├── 04-i18n ───────┘
        │                  ├── 05-testing
        │                  ├── 07-research
        │                  └── adr/ (locked decisions)
        │
        └── it governs how Claude edits everything above

  notes/    : lessons and open defects; compact it regularly
  research/ : our analysis of other plugins
```
