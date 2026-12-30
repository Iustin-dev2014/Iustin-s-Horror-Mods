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

### Phase 3 implementation snapshot — pending verification
- Source implementation committed on feature/the-watcher.
- Fear progression is server-authoritative and per-player; offline Fear is frozen and the decay deadline is reset on login.
- Hallucination packets are targeted to one player; client presentation is isolated from server gameplay state.
- Echo Banishment binds to the canonical Watcher UUID, persists progress/deadlines, pauses if the entity withdraws or unloads, and rejects all Watcher entity joins during the temporary world-wide banishment window.
- Automated Gradle build, unit tests, and dedicated-server smoke tests have not yet been run for this snapshot. Phase 3 remains unchecked until those validations pass.
- Audio currently reuses a vanilla ambient sound; original audio assets and full entity animation/model work are not claimed as complete.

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
- Branch: feature/the-watcher
- Current source snapshot: 7d0085b586ca520fb2c107705ca5d91b8a750818
- Phase 1 and 2 were previously validated by the earlier CI baseline. That result does not validate the current Phase 3 commit.
- No GitHub Actions run is associated with the current Phase 3 commit. Do not treat source publication as a successful build.
- This roadmap distinguishes automated validation from manual dedicated-server and multiplayer smoke testing.
