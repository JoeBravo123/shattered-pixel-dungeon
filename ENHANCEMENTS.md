# SHPD 4.0.3 enhanced (E1)

Based on the working iOS baseline after title-screen supporter-button removal. The bundle identifier and save schema are unchanged. The enhanced branch is separate from ios-build.

## E1 features
All preferences default to false and persist using existing game preferences. Main menu -> Enhancements, or in-game Settings -> Data -> Enhancements. Disable all resets the five preferences. Daily runs and daily replay disable all gameplay helpers.

- True item names: show unidentified item identity in its info window, without calling identify.
- Item levels and curses: show hidden level and cursed state for applicable items.
- Enemy stats: show HP, base evasion, XP, not predicted damage or hit chance.
- Floor map and secrets: read-only snapshot of current floor, secret doors and traps. No change to visited/mapped/FOV.
- Loot: mark heaps on the current-floor snapshot and show first four item entries in inspected containers. Does not generate future floors.

## Deferred
SeedFinder from the separate toolkit project, future floor / special room prediction, exact combat/RNG prediction, backup/restore and auto-explore need separate integration and verification. They do not have nonfunctional switches in E1.

## Test checklist
- Fresh install: all five switches off; verify normal run, item/monster info, preferences persist.
- Enable one helper at a time and verify only that output changes. Confirm unidentified items remain unidentified and no map state changes.
- Check portrait/landscape title, settings, floor map, back button; close and re-open game.
- Verify all helpers are disabled in daily/replay.
- Verify existing 4.0.3 container saves are retained; back up first.
