# Plan: distributing on F-Droid

Status: **agreed with Rhea on 2026-12-01, nothing implemented yet.**

The app is eligible for F-Droid in principle: GPLv3, no accounts, no analytics,
no telemetry. What stands in the way is packaging, not licensing — with one
exception, CBR.

## Decisions already made

1. **Drop CBR from the F-Droid flavour.** junrar is under the UnRAR licence,
   which F-Droid treats as non-free; the GPLv3 §7 exception does not change
   that. CBZ is unaffected (plain ZIP, no junrar), and ZIP-based `.cbr` files
   still open through the ZIP reader. Without junrar that flavour is
   straightforwardly GPLv3 and `LICENSE-EXCEPTION.md` does not apply to it.
2. **Keep libmobi and Foxlet.** Both are free software (LGPL-3.0-or-later and
   MIT). They stay in as **pinned git submodules** instead of being cloned or
   prebuilt at build time, so the build needs no network and is reproducible.
3. **The F-Droid flavour does not self-update.** The daily update check is
   disabled there rather than argued about; F-Droid expects updates to come
   from F-Droid.
4. **A real CBR file gets an honest message** in that flavour: this build does
   not support CBR, the full build does, or convert the comic to CBZ. No dead
   menu entry and no silent failure.

## Why submodules rather than the current approach

F-Droid's metadata reference says third-party source belongs in a
revision-pinned srclib, and that **git submodules are the better choice**
because they stay updatable. Today the CI clones libmobi at `v0.12` and consumes
a Foxlet AAR built from pinned commit `0eff2a15032362115848a496ce1df8ed9fc68650`.

Submodules are worth doing regardless of F-Droid: they make GitHub builds
reproducible, remove a network dependency from CI, and put both dependencies on
a seam, so replacing either with better code later is a contained change.

## Work to do

- [ ] Add `app/src/main/cpp/libmobi` as a submodule pinned at `v0.12`; drop the
      clone step from `.github/workflows/build.yml`.
- [ ] Add the Foxlet source as a submodule pinned at `0eff2a15…`; build the AAR
      in the recipe's `build` step, replicating the CI's `ndkVersion` patch, and
      pass `-PfoxletAar=`.
- [ ] Add a `foss` product flavour: no junrar dependency, no update check, and
      the CBR notice above.
- [ ] Check how F-Droid's build server resolves Gradle dependencies — the
      metadata reference does not say, and the Foxlet build step depends on it.
      Confirm before committing to keeping translation in that flavour.
- [ ] Write the metadata: description, screenshots, icon, categories,
      changelogs per version.

## Suggested order

**IzzyOnDroid first.** It accepts the existing GitHub releases nearly as-is —
no source build, non-free dependencies tolerated — so it is a real listing in
days rather than weeks, and it needs only metadata. Prepare the F-Droid `foss`
flavour afterwards, in parallel with that listing.

## Fallbacks

- If the Foxlet build step proves fragile on their builders, ship the `foss`
  flavour without translation first and add it in a later version; F-Droid
  accepts updates.
- The full build (CBR, translation, update check) stays the GitHub/Play
  distribution either way.
