# 1. The artifact holds the gym data; the repo gets a backup

Date: 2026-11-29 · Status: superseded by [ADR 0002](0002-the-app-holds-gym-data.md)

## Context
In the cooking context the repo is the master copy and the page is rebuilt from it (ADR 0001 in the `home` repo, `docs/adr/0001-repo-is-source-of-truth.md`). The gym tracker is different: Eric logs sets on his phone between sets, away from the repo. He wanted an installable Android app, but Claude's "Install as app" is desktop-only (Nov 2026). A web app he installs himself was considered and deferred to keep things simple.

## Decision
A private Claude artifact holds the routine and the logs, saved by the page itself. Eric edits the routine from the page. Now and then the data is exported to this repo as a backup and so Claude can read it.

## Consequences
- The page is edited by its user, unlike `library.html`, and there is no build script that regenerates it from repo files.
- The repo copy can be out of date; the artifact wins.
- Moving to a web app he installs himself later means moving the data out of the artifact. The backup export is that path.
