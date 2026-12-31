# Phase 4 — World and GameMode Ownership

**Target runtime:** Minecraft 1.20.1 · Forge 47.4.0 · Java 17

## World manipulation

The first gameplay integration is intentionally narrow and reversible. During STALKING, HUNTING, or ATTACK, the server may sample a bounded set of positions around the current target and toggle an existing unpowered trapdoor or fence gate.

Safety invariants:

- The server is authoritative; no client packet requests a world mutation.
- The configured interval, Fear threshold, chance, radius, and mutation budget bound the work.
- One attempt samples at most 512 candidate positions and applies at most 64 mutations, further limited by `maximumWorldChangesPerEvent`.
- Unloaded chunks are skipped. The system never force-loads chunks.
- Only trapdoors and fence gates with an unpowered state are eligible. The allowlist is enforced both by the gameplay service and at the recovery-service boundary. Doors, containers, inventories, block entities, arbitrary blocks, and powered redstone devices are excluded.
- `RecoveryService.applyBlockMutations` writes and flushes the original/applied block-state journal before changing the world.
- Existing lifecycle recovery restores owned changes when the Watcher is removed, enters the DISAPPEARING AI state, gameplay is disabled, or the server stops. Recovery remains conditional on the live state still matching the mod-applied state.

## Selective Undo and conflict handling

The OP4-gated `RecoveryService.undoBlockMutation` API supports a single journal entry:

1. If the live state equals the recorded applied state, restore the original state and remove the entry.
2. If the live state already equals the original state, remove the stale entry without changing the world.
3. If the live state matches neither recorded state, mark a conflict and preserve the external state.

The service exposes OP4-gated snapshots of block and GameMode journal entries. Existing conflict-resolution methods require OP4 and make the administrator explicitly choose whether to restore the original state or preserve the external state.

Known conflicts are excluded from automatic recovery retries. This prevents a later shutdown/reload from silently overwriting a third-party or administrator change.

## GameMode ownership

Only the Watcher's current target can receive a temporary GameMode change. The trigger policy supports:

- Fear reaching the configured threshold.
- A hallucination event actually being sent to that target.
- A configured random chance, evaluated only after the minimum Fear threshold is met.

The destination pool is independently configurable for Survival, Adventure, Spectator, and Creative. Spectator is disabled by default. If Spectator is enabled, a player whose Spectator mode is still owned by this mod remains eligible as the current target until restoration; an externally selected Spectator mode does not gain that exception.

Before applying a mode, the existing recovery journal is flushed with the player's original and applied GameModes. The temporary effect expires after the configured duration and is restored when the Watcher changes target, the affected player disconnects, the Watcher is removed, the module is disabled, or recovery runs during server lifecycle handling. Offline entries remain pending for login recovery.

If the live GameMode differs from both the original and mod-applied values, the system preserves the external change and marks a conflict. Automatic recovery does not retry known conflicts; OP4 must resolve them explicitly.

## Configuration

New settings are in `the_watcher-server.toml`:

| Section | Key | Default |
|---|---|---:|
| worldManipulation | enabled | true |
| worldManipulation | minimumFear | 55 |
| worldManipulation | intervalTicks | 200 |
| worldManipulation | chancePercent | 35 |
| worldManipulation | radius | 8 |
| gameModeManipulation | enabled | true |
| gameModeManipulation | fearTriggerEnabled | true |
| gameModeManipulation | hallucinationTriggerEnabled | true |
| gameModeManipulation | randomChancePercent | 3 |
| gameModeManipulation | minimumFear | 70 |
| gameModeManipulation | durationTicks | 200 |
| gameModeManipulation | evaluationIntervalTicks | 200 |
| gameModeManipulation | allowSurvival | true |
| gameModeManipulation | allowAdventure | true |
| gameModeManipulation | allowSpectator | false |
| gameModeManipulation | allowCreative | false |

## Automated tests and remaining work

Pure policy tests cover Fear/hallucination/random GameMode triggers, input bounds, world-manipulation chance boundaries, the strict block-state allowlist, idempotent recovery scheduling, and preservation of known recovery conflicts.

The OP4 Recovery Review UI is not implemented in this phase slice yet. The server-side list and resolution APIs are ready for Control Panel integration.

The recovery GameTest exercises only a permitted unpowered Oak Trapdoor OPEN-state toggle. It verifies successful restoration to the original closed state, then applies the same permitted mutation at a second position and simulates an external replacement with GOLD_BLOCK. Recovery must mark that entry as a conflict and preserve GOLD_BLOCK. A previous fixture attempted STONE-to-DIRT and was correctly rejected by the production allowlist; the fixture has been corrected without weakening that allowlist.

The last supplied Build Hub run passed compilation, JUnit, Checkstyle, and packaging, but the invalid GameTest fixture failed. The corrected fixture and ResourceLocation deprecation cleanup are committed. A fresh dedicated-server GameTest, Checkstyle, full Gradle build, and multiplayer smoke test must still run against the current branch head before Phase 4 can be marked complete.
