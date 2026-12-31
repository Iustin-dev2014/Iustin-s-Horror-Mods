# Phase 4 — World and GameMode Ownership

**Target runtime:** Minecraft 1.20.1 · Forge 47.4.0 · Java 17 · Gradle 8.8

## World manipulation

The first gameplay integration is intentionally narrow and reversible. During STALKING, HUNTING, or ATTACK, the server may sample a bounded set of positions around the current target and toggle an existing unpowered trapdoor or fence gate.

Safety invariants:

- The server is authoritative; clients cannot request arbitrary world mutations.
- The configured interval, Fear threshold, chance, radius, and mutation budget bound the work.
- One attempt samples at most 512 candidate positions and applies at most 64 mutations, further limited by `maximumWorldChangesPerEvent`.
- Unloaded chunks are skipped. The system never force-loads chunks.
- Only trapdoors and fence gates with an unpowered state are eligible. The allowlist is enforced both by the gameplay service and at the recovery-service boundary. Doors, containers, inventories, block entities, arbitrary blocks, and powered redstone devices are excluded.
- `RecoveryService.applyBlockMutations` writes and flushes the original/applied block-state journal before changing the world.
- Lifecycle recovery restores owned changes when the Watcher is removed, enters the DISAPPEARING AI state, gameplay is disabled, or the server stops. Recovery is conditional on the live state still matching the mod-applied state.

## Selective Undo and conflict handling

The OP4-gated `RecoveryService.undoBlockMutation` API supports a single journal entry:

1. If the live state equals the recorded applied state, restore the original state and remove the entry.
2. If the live state already equals the original state, remove the stale entry without changing the world.
3. If the live state matches neither recorded state, mark a conflict and preserve the external state.

The service exposes OP4-gated snapshots of block and GameMode journal entries. Known conflicts are excluded from automatic recovery retries, preventing later shutdown/reload from silently overwriting a third-party or administrator change.

Explicit conflict resolution is intentionally destructive only when the administrator selects **Restore Original**. **Preserve External** clears the journal record without changing the live world/player state. Block conflict restoration refuses unloaded chunks and does not force-load them; malformed or unsafe journal state fails closed.

## GameMode ownership

Only the Watcher's current target can receive a temporary GameMode change. The trigger policy supports:

- Fear reaching the configured threshold.
- A hallucination event actually being sent to that target.
- A configured random chance, evaluated only after the minimum Fear threshold is met.

The destination pool is independently configurable for Survival, Adventure, Spectator, and Creative. Spectator is disabled by default. If Spectator is enabled, a player whose Spectator mode is still owned by this mod remains eligible as the current target until restoration; an externally selected Spectator mode does not gain that exception.

Before applying a mode, the existing recovery journal is flushed with the player's original and applied GameModes. The temporary effect expires after the configured duration and is restored when the Watcher changes target, the affected player disconnects, the Watcher is removed, the module is disabled, or recovery runs during server lifecycle handling. Offline entries remain pending for login recovery.

If the live GameMode differs from both the original and mod-applied values, the system preserves the external change and marks a conflict. Automatic recovery does not retry known conflicts; OP4 must resolve them explicitly. The OP4 interface can preserve an offline player's external GameMode conflict by UUID; restoring the original GameMode requires that player to be online.

## OP4 Recovery Review interface

Run `/watcher recovery` in-game as an OP4 player. The command opens a paginated, clickable chat interface backed by the server's durable recovery journal. Each page contains up to eight records; navigation and all actions are server commands, not trusted client state.

Available actions:

| Record | State | Action |
|---|---|---|
| Block mutation | Active / recovery pending | **Undo** — restores only if the live block still equals the mod-applied state. |
| Block mutation | Conflict | **Restore Original** or **Preserve External**. |
| GameMode | Active / recovery pending, player online | **Restore** — uses the safe ownership comparison. |
| GameMode | Active / recovery pending, player offline | Shows that restoration is pending until login. |
| GameMode | Conflict, player online | **Restore Original** or **Preserve External**. |
| GameMode | Conflict, player offline | **Preserve External**; original-mode restoration is unavailable until the player is online. |

Security and operational properties:

- The root command requires permission level 4 and is player-only when opening the review.
- Every action is checked again on the logical server; clickable chat components do not grant authority.
- Journal IDs are UUIDs. Invalid IDs and stale/missing records are refused.
- The interface displays record type, state, dimension/position or player identity, and a short journal ID.
- Lists are sorted and paginated to avoid flooding chat on servers with many journal entries.
- Explicit restoration is never performed as a side effect of merely opening or paging through the review.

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

## Automated tests and acceptance procedure

Pure policy tests cover Fear/hallucination/random GameMode triggers, input bounds, world-manipulation chance boundaries, the strict block-state allowlist, idempotent recovery scheduling, and preservation of known recovery conflicts.

The dedicated recovery GameTest exercises a permitted unpowered Oak Trapdoor OPEN-state toggle. It verifies successful restoration to the original closed state, then applies the same permitted mutation at a second position and simulates an external replacement with GOLD_BLOCK. Recovery must mark that entry as a conflict and preserve GOLD_BLOCK. The invalid historical STONE-to-DIRT fixture was replaced; the production allowlist was not weakened.

The branch now has a dedicated `.github/workflows/the-watcher-ci.yml` workflow. It pins Java 17 and Gradle 8.8 and runs:

```bash
gradle --no-daemon --console=plain clean test check build runGameTestServer --stacktrace
```

The workflow also uploads the built JAR after a successful validation. **The current Recovery Review implementation must pass this workflow before automated validation is considered complete.** A separate dedicated-server/multiplayer smoke test remains necessary to verify the command UI and interactive actions against a real world save.
