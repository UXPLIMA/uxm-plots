# 0000. Record architecture decisions

- **Status**: accepted
- **Date**: 2026-08-28

## Context

A reader who opens a file later cannot see why it is as it is. Without a record, the same
question returns, and somebody answers it differently the second time.

## Decision

Record every architecture decision here, in the MADR style: a number, a title, a status, a
date, a context, a decision, and the consequences. The number never changes, and a record
is never deleted. A decision that is replaced gets the status `superseded by NNNN`.

Write a record when the decision is hard to reverse, or when it rejects an option that a
reader would otherwise choose. Do not write one for a routine choice.

## Index

| # | Title | Status |
|---|-------|--------|
| 0000 | Record architecture decisions | accepted |
| 0001 | Hexagonal architecture at every plugin size | accepted |
| 0002 | Consume uxmLib as modules, and shade it | accepted |
