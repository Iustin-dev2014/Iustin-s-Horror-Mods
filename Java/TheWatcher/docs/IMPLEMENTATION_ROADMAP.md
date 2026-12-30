# Implementation Roadmap

The approved feature set is delivered in independently testable vertical slices. A phase is complete only when its implementation, automated acceptance tests, and documented operational constraints are verified.

## Phase 0 — Workspace foundation
- [x] Independent ForgeGradle workspace and mod metadata.
- [x] Dedicated source roots for common and client code.
- [x] Initial entity registration and renderer wiring.
- [x] Server TOML configuration baseline.
- [x] Fear domain value and initial unit tests.
- [x] Independent CI workflow.

## Phase 1 — World lifecycle and persistence
- [x] Overworld-owned SavedData with explicit schema version.
- [x] Server lifecycle initialization.
- [x] Global canonical Watcher UUID shared across dimensions.
- [x] Duplicate Watcher rejection on entity join.
- [x] Canonical lease release for killed/discarded entities.
- [x] Persistent per-player Fear keyed by UUID.
- [x] Fear values frozen while offline (no offline decay/update path).
- [x] Persistence, lease, and Fear unit tests.
- [x] Persistent player behavior memory with UUID-keyed observations, retention pruning, per-player bounds, and a global storage cap.
- [x] Durable GameMode and world-mutation recovery journal.
- [x] Safe restoration: restore only when live state still equals the mod-applied state; preserve and mark external conflicts.
- [x] Recovery markers distinguish interrupted operations from active operations, so ordinary reconnects/chunk reloads do not trigger premature restoration.
- [x] Recovery on server start/stop, config disable, player login, and affected chunk load.
- [x] OP4-only conflict resolution; block-entity mutations rejected until block-entity NBT snapshots are supported.
- [x] Recovery journal unit tests and dedicated GameTest server coverage.

## Phase 2 — Encounter and AI
- [x] Pure deterministic target selection: administrator, adaptive score, Fear fallback.
- [x] Target candidates filtered by eligibility and Watcher dimension.
- [x] Runtime player snapshot collection and server-authoritative target assignment.
- [x] Explicit AI state transition graph with transition reasons and game-time validation.
- [x] AI state, timers, and next encounter evaluation persisted in Watcher entity NBT.
- [x] OP4 authorization for administrator AI overrides and pinned-target controls.
- [x] Perception sensors for player routes, frequent areas, hiding, sleeping, block breaking, and block interaction.
- [x] Bounded adaptive encounter evaluation intervals and scheduled memory-retention pruning.
- [x] Sensor sampling, AI persistence, scheduler, target selection, state machine, and permission-policy unit coverage.
- [x] Dedicated GameTest server execution in CI.

## Phase 3 — Horror gameplay
- [ ] Fear progression and HUD synchronization.
- [ ] Hallucination event model and client presentation.
- [ ] Audio/camera effects.
- [ ] Ritual definitions, interruption, banishment, and defeat.

## Phase 4 — World and GameMode ownership
- [ ] Gameplay integration of world mutation rules and selective Undo.
- [ ] Safe restoration UX and crash-recovery conflict resolution UI.
- [ ] GameMode manipulation triggers and complete gameplay ownership integration.

## Phase 5 — Administration and API
- [ ] Commands, OP4 Control Panel, admin item.
- [ ] Player/entity/AI/Fear/world/ritual/history controllers.
- [ ] Audit and JSON/CSV export.
- [ ] Public API and compatibility adapters.

## Phase 6 — Release hardening
- [ ] Full dedicated-server and GameTest coverage for all gameplay systems.
- [ ] Performance/regression tests and profiling.
- [ ] Documentation, CI artifact, release candidate, PR review.

## Latest verified implementation snapshot
- Branch: `feature/the-watcher`
- Code commit: `be09fab0ce9892a0a0607bc581b6c9806e52c86a`
- CI: [The Watcher build, unit tests, static analysis, artifact build, and dedicated GameTest server](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/actions/runs/52608788959) — **success**.
- The dedicated GameTest server validates safe block restoration and preservation of externally modified blocks. Unit tests cover GameMode recovery decisions and OP4 permission policy.
- This is automated dedicated GameTest validation, not a manual multiplayer/live-server smoke test.

Phases 1 and 2 are complete. Later phases remain explicitly unchecked and are not represented as implemented.
