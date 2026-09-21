# 7. Competitor research

We study other plugins to understand what a server operator already expects. This document
states where their source goes, what we may take from it, and how we record what we learn.

## 7.1 The licence rule (read this before you clone anything)

Most competitor plugins are GPL or AGPL. Our plugins are closed source. Copying a single
method from a GPL plugin into our code would force us to publish that plugin under the GPL.

Therefore:

- **Study the pattern. Never copy the code.** Read how a plugin solves a problem, close the
  file, then write our own solution.
- **Never paste competitor code into our repository.** Not into a source file, not into a
  document, and not into a comment.
- **Never commit competitor source.** See §7.2.
- A short quotation in an analysis document is acceptable when it shows an interface shape
  or a configuration key. Keep it to a few lines, and name the source and the licence.

When a permissively licensed project (MIT, Apache 2.0, BSD) informs a design, we may follow
it more closely. Record the debt in the analysis document and in the plugin README.

If you are unsure about a licence, stop and ask the user.

## 7.2 Where competitor source goes

Competitor source lives in one shared pool outside every repository:

```
/home/references/<plugin-name>/
```

The pool is on the machine, not in version control. No repository holds it, and no
repository refers to a path inside it from a build file.

Use the helper to clone into the pool:

```bash
scripts/fetch-reference.sh https://github.com/<owner>/<repo>
```

The script clones at depth 1, records the commit, and writes the licence into the index at
`references/INDEX.md` in the workspace. Read that index before you clone, because the plugin may
already be there.

`.gitignore` blocks the usual names (`references/`, `rakipler/`, `competitors/`) so that a
clone inside a repository cannot be committed by mistake. That is a safety net, not a
permission. Use the pool.

## 7.3 Reference URLs

The user gives a URL when a plugin is worth studying. Record it in the analysis document,
with the date and the commit that you read. A URL without a commit is not reproducible,
because the plugin changes.

## 7.4 How to write an analysis

An analysis lives in `docs/research/`, and it **is** committed. It holds our writing, not
their code.

Name the file with the date first, then the subject:
`docs/research/2026-08-28-cosmetics-competitors.md`.

An analysis answers four questions:

1. **What does it do that we do not?** A feature list, ordered by how often an operator
   would miss it.
2. **How does it do the hard part?** The mechanism, in our words. Name the trade off.
3. **What does it do badly?** The gap that we can win on.
4. **What do we take?** A decision, not a summary. State which feature enters our plugin,
   and which one we reject and why.

An analysis that only lists features is not finished. The value is in question 4.

## 7.5 Keeping the analysis honest

- State the version and the commit that you read.
- Separate what you observed from what you inferred. Mark an inference as an inference.
- Do not claim a behaviour that you did not see in the source or in the running server.
- An analysis ages. When you return to a subject, check the date first, then re-read.
