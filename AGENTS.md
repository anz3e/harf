# Agent notes for this repo

This is a **fork** of FUTO Keyboard. Before changing anything, read:

1. [`FORK.md`](FORK.md) — every change this fork makes to upstream, the invariants that must not
   break, the expected conflict points when syncing upstream, and the verification checklist.
2. [`dictionaries/ATTRIBUTION.md`](dictionaries/ATTRIBUTION.md) — dictionary provenance and
   licences. Do not remove attribution.

Rules of thumb for this repo:

- `java/assets/layouts` and `java/assets/futo-swipe` are **vendored** (not submodules). Keep them
  that way; upstream stores layout changes in a submodule and swipe models in Git LFS.
- Build with JDK 21. `VERSION_CODE` and `VERSION_NAME` must be passed explicitly (shallow clone,
  no tags).
- Release builds must be signed via the untracked `keystore.properties` and local keystore under
  `keystore/`. Never commit either.
- There is no `release` branch: releases are GitHub Releases published by pushing a `vX.Y` tag
  after committing the matching `## [X.Y]` section in `CHANGELOG.md`. See `FORK.md` section 4.
- When upstream moves, run `tools/sync-upstream.sh` and follow `FORK.md` section 3.
