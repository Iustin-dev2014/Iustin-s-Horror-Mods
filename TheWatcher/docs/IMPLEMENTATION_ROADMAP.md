# Implementation Roadmap

The approved feature set is delivered in independently testable vertical slices. Checkboxes track implementation status; a phase is not considered complete until its acceptance tests pass and its criteria are documented.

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
- [x] Persistent player behavior memory (UUID-keyed observations, bounded retention, per-player/global limits).
- [ ] Recovery journal for GameMode and world mutations.

## Phase 2 — Encounter and AI
- [x] Pure deterministic target selection: administrator, adaptive score, Fear fallback.
- [x] Target candidates filtered by eligibility and Watcher dimension.
- [x] Explicit AI state transition graph with transition reasons and game-time validation.
- [x] Explicit administrator state override transition path (permission enforcement remains pending).
- [x] Runtime player snapshot collection and target assignment.
- [x] Perception sensors for player routes, frequent areas, hiding, sleeping, block breaking, and block interaction.
- [x] Bounded/adaptive encounter scanning and scheduled memory-retention pruning.
- [ ] AI state persistence and admin override permission integration.
- [ ] Sensor-specific automated coverage and dedicated-server runtime validation.

## Phase 3 — Horror gameplay
- [ ] Fear progression and HUD synchronization.
- [ ] Hallucination event model and client presentation.
- [ ] Audio/camera effects.
- [ ] Ritual definitions, interruption, banishment, and defeat.

## Phase 4 — World and GameMode ownership
- [ ] World mutation journal and selective Undo.
- [ ] Safe restoration and crash recovery.
- [ ] GameMode ownership tracking and conflict handling.

## Phase 5 — Administration and API
- [ ] Commands, OP4 Control Panel, admin item.
- [ ] Player/entity/AI/Fear/world/ritual/history controllers.
- [ ] Audit and JSON/CSV export.
- [ ] Public API and compatibility adapters.

## Phase 6 — Release hardening
- [ ] Dedicated server and GameTest coverage.
- [ ] Performance/regression tests.
- [ ] Documentation, CI artifact, release candidate, PR review.

## Latest verified implementation snapshot
- Branch: `feature/the-watcher`
- Commit: `29e8b22a62432470f25f8e65110275a3413500ba`
- GitHub Actions: both repository workflows passed for this exact commit:
  - [The Watcher build](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/actions/runs/52603577084)
  - [Repository workflow](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/actions/runs/52603577030)
- CI success confirms the configured automated build/checks only. An in-game or dedicated-server runtime smoke test has not yet been performed.

The workspace foundation does not claim that later gameplay phases are already implemented.
