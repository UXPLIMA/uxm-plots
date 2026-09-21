# 6. How Claude works in this repository

Read this document at the start of every session.

## 6.1 Order of work

1. Read `CLAUDE.md`.
2. Read this document.
3. Read `docs/01-architecture.md` before you touch code.
4. Read the document that owns the subject before you change a file.

## 6.2 Evidence before a claim

Never say that work is complete before you show the output that proves it. If you cannot
run the check, say so. Do not describe an expected result as a real one.

A green result is not proof on its own. Read what the check actually compares. In the
plugin canon, `verify-canon.sh` passed for months while it validated a stale document.

## 6.3 No source is correct by default

uxmLib and uxmEssentials are the reference, not the authority. Both hold real defects, and
this repository already departs from them in three places, each for a stated reason:

- `docs/` is versioned here. In uxmEssentials it is ignored, which is how its canon rotted
  without review.
- The version catalog is never copied into a document. uxmEssentials keeps a second copy in
  `docs/04-build.md`, and the copy fell six months behind.
- uxmLib is taken as individual modules. `uxmlib-all` is the aggregate of every one of
  them, and a plugin that takes it ships classes it never calls.

When you find a better way, propose it with the reason. Do not copy a pattern because it is
there.

## 6.4 Report a defect on the same day

Tell the user immediately. If the repair must wait, write a note in `docs/notes/` first,
stating what is wrong, where, and why it matters. A defect that lives only in a
conversation is lost.

## 6.5 Do not guess

- Do not guess a version. Read `gradle/libs.versions.toml`.
- Do not guess a uxmLib signature. Read the source in the library repository, `uxm-lib/` in the workspace.
- Do not guess what the user wants when two readings lead to different work. Ask.

Guess nothing that a command can answer.

## 6.6 Documents

- A document that disagrees with the code is a defect.
- Never write that a file, a test, or a guard exists before you confirm it.
- Run `scripts/check-docs.py` before you commit.
- Write a lesson in `docs/notes/` when you make a mistake, and compact that directory
  regularly.

## 6.7 Writing style

- English everywhere, under ASD-STE100. Short sentences, active voice, one instruction per
  sentence.
- Turkish to the user, in the same simple style.
- Never an em dash or an en dash. See `docs/03-conventions.md` 3.7.
- Never mention an assistant in a commit, a comment, or a document.
