# Implementation Roadmap

The approved feature set is delivered in independently testable vertical slices.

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
- [ ] Persistent player behavior memory.
- [ ] Recovery journal for GameMode and world mutations.

## Phase 2 — Encounter and AI
- [x] Pure deterministic target selection: administrator, adaptive score, Fear fallback.
- [x] Target candidates filtered by eligibility and Watcher dimension.
- [x] Explicit AI state transition graph with transition reasons and game-time validation.
- [x] Explicit administrator state override transition path.
- [ ] Runtime player snapshot collection and target assignment.
- [ ] Perception sensors and adaptive tick scheduler.
- [ ] AI state persistence and admin override permission integration.

## Phase 3 — Horror gameplay
- Fear progression and HUD synchronization.
- Hallucination event model and client presentation.
- Audio/camera effects.
- Ritual definitions, interruption, banishment, and defeat.

## Phase 4 — World and GameMode ownership
- World mutation journal and selective Undo.
- Safe restoration and crash recovery.
- GameMode ownership tracking and conflict handling.

## Phase 5 — Administration and API
- Commands, OP4 Control Panel, admin item.
- Player/entity/AI/Fear/world/ritual/history controllers.
- Audit and JSON/CSV export.
- Public API and compatibility adapters.

## Phase 6 — Release hardening
- Dedicated server and GameTest coverage.
- Performance/regression tests.
- Documentation, CI artifact, release candidate, PR review.

A phase is complete only when its tests pass and its acceptance criteria are documented. The workspace foundation does not claim that later gameplay phases are already implemented.
