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

## E2
- Two visible shortcuts under the game menu, enabled only for the corresponding preferences; wait for hero-ready state.
- Map uses original flat terrain tiles, doors, stairs, trap and heap sprites. Separate window; no FOV/visited/map writes.
- Run seed report uses the active run seed and per-floor data. New floors generated while enabled record initial items/rooms in an optional backwards-compatible level bundle field. Old/current floors without snapshots show remaining loot. Previously generated floors read raw Bundle arrays, without instantiating mobs or calling Dungeon.loadLevel(). Future ungenerated floors are explicitly marked unavailable. No search or seed entry. This is NOT full seed prediction; isolated replay remains pending.
- Test existing and new saves, portrait/landscape, both shortcuts on/off, floor navigation, branch floor, reload, and daily runs. No device verification yet.

## E3 — initial run seed prediction
- When Seed Report is enabled before a new ordinary run, the existing InterlevelScene worker speculatively generates 25 main floors before the real Dungeon.init. No manual seed input or search. The selected seed, hero and challenges are reused.
- Thread-local RNG stack, guarded FileUtils writes, journal/badge mutation guards, explicit Imp reset and actor/hero/level cleanup. Normal initialization follows. Best-effort isolation; not yet proof of all static-state cleanup. Budget checked between floors only.
- Per-slot independent cache validated by run token, game version, seed, class and challenges. Partial results not published. Old saves without cache show actual data. Actual floor snapshots override prediction; quest and trinket estimates labelled. Future results may diverge with gameplay-dependent or unseeded generation. Vault layout not implemented.
- Required runtime tests: fixed seed parity with enabled/disabled, global journal/badge and other-slot preservation, failed preview fallback, restart/cache reload, floor navigation and comparison to actual generation, iOS startup time. Not yet verified.

## E3 R2 — HUD preview interaction
- Fix the invalid `!Actor.processing()` gate. The scheduler retains the hero as current while awaiting input; permit the ready, living hero when the current actor is null or the hero. Other turns show a message using the normal GameScene window path.
- Both HUD and settings use a shared opener. Native scroll/seed icons replace red text buttons, at 65% resting opacity and 100% on press, with 18x18 input targets. Hidden icons disable and reset their pointer areas. Reserve the enemy indicator row. No seed cache format or generation changes.
- Verify at idle (both shortcuts and settings), while moving, after toggles, with an enemy indicator, and in portrait/landscape. Runtime touch tests not yet executed.

## E3 R3 — presentation refinement
- Seed report: omit item and room coordinates from display only; retain snapshot/cache format. Reuse the toolkit room translation tables, group equipment/consumables/other items/rooms/rewards, preserve prediction labels, and size the scroll window to content with a screen-height cap. Native arrow icons and a current-floor button.
- Map: pure black exterior, render plain wall/decorated wall only where adjacent to non-wall visible terrain, keep doors, hazards, loot and hero markers. No change to terrain or exploration flags.
- HUD: right-side vertical icon stack, same opacity and touch area, collapse hidden rows. No game generation or save changes. Runtime verification pending.

## E3 R4 — Imp vault and trinket catalyst
- Show predicted Imp quest and catalyst floor in mainline reports; actual current floor records take precedence locally. Capture final Imp rewards at actual room generation, not just in the cache. Avoid duplicating predicted rewards when actual entries exist.
- Generate the vault only in a second pre-run replay, after the mainline result is complete. Restore mutable vault solution arrays and room list; exclude final reward object identities from room loot, include mirror reward. Separate optional cache data; vault failure retains mainline. Existing format 3 reads still work; old runs require new game for vault data. Preview is speculative, especially unseeded consumable shuffle and gameplay-dependent loot. No active-run simulation.
- Show catalyst options on floor 1 and the floor containing the catalyst; hide items.keys.* in all report sections, not in game data. No change to game rules or save schema. Runtime verification pending.

## E3 R5 — run overview page
- Page 0 precedes floor 1 and is the default when opening the seed report. Dedicated Overview and Here buttons jump directly to page 0 or the current floor; arrows traverse 0–26.
- Overview summarizes catalyst choices, Ghost/Wandmaker/Imp rewards and vault loot from the existing initial cache, with floor labels. Without a cache it reads available actual snapshots, and explicitly marks missing data. No new generation or cache format change.
- Floor pages no longer repeat global quest/catalyst locations or catalyst choices on unrelated floors. Existing reward and vault sections remain on their relevant floors. Keys remain hidden. Runtime validation pending.

## E3 R6 — native scene miniature and current floor default
- Map preview composites existing scene terrain/water, occlusion shadows, terrain features, raised terrain, wall overlays, and custom decorative tilemaps. Copies image frames without constructing new live tilemaps or altering exploration state. Crop unused map margins, preserve black exterior and one-cell wall mask; 72% light outside current FOV, full brightness within FOV; keep secret/trap/loot/hero markers above the scene layers. Static miniature, not a screenshot of dynamic particle effects or actors. No seed or save changes.
- Seed window opens at Dungeon.depth and Dungeon.branch; Overview and Here shortcuts and page 0 remain available. Runtime verification pending, including all regions, custom terrain and vault, portrait/landscape and loot-only mode.

## Android CI
- Build the same enhanced core on Ubuntu using the original Android Gradle plugin, compile SDK and libGDX dependencies. CI excludes iOS and desktop modules only in its checkout. Original iOS workflow and game source are unchanged.
- Signed universal release APK; checks signature, alignment, package, version, minimum SDK, native libGDX and FreeType for all four ABIs, dex and Chinese assets. Official GitHub update service replaced by debugUpdates in the Android CI checkout to avoid incompatible official APKs.
- Stable package com.joebravo123.shpd.enhanced requires repository Actions secrets SHPD_ANDROID_KEYSTORE_BASE64 (base64 of a private PKCS12 keystore), SHPD_ANDROID_STORE_PASSWORD, SHPD_ANDROID_KEY_PASSWORD, SHPD_ANDROID_KEY_ALIAS. Keep the same key for all updates; never commit or publish the private key. With no secrets, build a separate com.joebravo123.shpd.enhanced.preview APK with a temporary key, for testing only. Partial secret configuration fails. Preview builds may require reinstall, and their data is separate from stable and official variants.
- Android runtime/seed parity requires actual device testing. No cross-platform save sharing or automatic unlocks are included.

## Android full-unlock edition
- Independent Android CI matrix edition with separate package com.joebravo123.shpd.enhanced.unlocked (or .unlocked.preview without signing secrets) and artifact. Standard Android and iOS remain unchanged in gameplay.
- At title initialization merge all global badge flags (including hero mastery and victory prerequisites), mark all catalog and bestiary entries seen and all document pages read. Use original global save APIs, preserve existing use/encounter counts and rankings, do not modify local run stats or active saves, do not enable debug mode or bypass in-run subclass progression. Idempotent merge; no achievement popups. The first synthetic victory suppresses the victory congratulations dialog. No automatic unlocking of paid store entitlements. Temporary preview signature still cannot guarantee future upgrades. Runtime validation pending.

## Android full-unlock R2
- Fix fresh install path bypassing TitleScene: merge profile flags in Badges.loadGlobal and Journal.loadGlobal after disk restore, including direct HeroSelect and journal entry. Skip synthetic mutations during seed simulation. Set intro false in title/hero selection; fresh Welcome continues to title so enhancement settings and run options are available before a first game. Preserve local run stats and real counters.
- JVM CI test uses real profile save/load in a temporary directory; verifies all badge/hero/catalog/bestiary/document flags, raw persisted profile flags and reload with unchanged counters. This does not replace Android UI/device validation.
- Automatic Android build defaults to unlocked only; workflow_dispatch offers unlocked, standard or both. Platform-only paths and documentation do not trigger the other platform. Full-unlock R2 app label distinguishes it from previous APK. Package and signing channels remain unchanged.

## E3 R7 — seed preview failure isolation and cache lifecycle
- New runs and fully deleted runs clear the slot's old preview sidecar and temporary file. Preview tokens are restricted to the exact JSON integer range. Cache identity validation remains strict (seed, hero, challenges, run token, game version).
- Increase the mainline between-floor time budget to 60 seconds; preserve completed floors when later generation fails or times out. Isolate per-floor report extraction failures; skip optional vault replay when mainline incomplete. Keep generated results in memory even on sidecar failure; verify persisted data, retry at real save, and embed a fallback bundle only while sidecar persistence fails. Never regenerate live Dungeon state to recover an existing run.
- Persist a diagnostic status in game.dat; show failure floor/type or cache reason for unavailable future pages and in overview. Combine actual floor records where forecasts are missing. No game-rule changes; old format-3 caches are readable. Actual device failure logs unavailable; exact observed root cause and runtime regression still require verification.

## E3 R8 — death remains isolation
- Root-cause candidate for reproducible generation IllegalStateException after death: Bones.get consumes the previous run's global bones.dat on the matching floor, violating FileUtils preview read-only guard. Preview now bypasses Bones.get before reading/mutating any state. Actual gameplay keeps the original remains mechanism; real floor snapshots capture remains. Existing RNG sub-scope is untouched. Forecasts intentionally omit cross-run remains, including their possible artifact-deck effects.
- Regression in Android full-unlock JVM smoke: seed a floor-3 bones file, enable both preview and file guard, call the remains hook for all 25 floors twice, verify byte-identical bones file, then verify real floor 3 returns remains and consumes them exactly once. This exercises the offending hook, not full device level generation.
- Error detail includes exception message and first stack frame for future diagnostics. Existing incomplete forecasts are not regenerated in live games; start a new run to validate the fix.

## E3 R9 — magic well room types
- Record actual WaterOfHealth/WaterOfAwareness blob class on the matching ordinary or secret well room, based on occupied cells inside room bounds (no RNG draws). Display localized well name in both initial forecasts and actual snapshots. Backward compatible optional fifth room field; legacy generated records can recover types from remaining live/saved blobs, without replacing existing snapshot items or fabricating spent well types. Legacy ungenerated forecasts have no well type until actual generation or a new run.
- Extend Android JVM smoke with room-cell mapping, saved blob offset and legacy enrichment checks. No gameplay changes.


## E3 R10 — upstream v4.0.4
- Merge upstream release v4.0.4 (2c0f83b57a248008c7db2c54f41c8f2a39c03475, version code 937) and retain R9 enhancement changes, including read-only seed preview, death remains isolation, and well type reporting.
- Retain bundle identifiers, signing flow, optional persisted snapshots, and profile-only Android unlock. Full-unlock patch anchors checked against merged sources.
- iOS runtime acceptance baseline: LiveContainer-Ultimate 3.8.15.1. No OpenGL workaround or backend changes.
