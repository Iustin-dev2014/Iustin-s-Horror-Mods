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
- [x] Fear progression and HUD synchronization.
- [x] Hallucination event model and client presentation.
- [x] Audio/camera effects (vanilla ambient audio remains a documented placeholder).
- [x] Ritual definitions, interruption, banishment, and ritual-only defeat.
- [ ] Run Gradle unit tests, Checkstyle, build, and dedicated GameTests against the current branch head.
- [ ] Complete dedicated-server and multiplayer smoke testing.

### Phase 3 implementation snapshot — implementation complete, validation pending
- Fear progression is server-authoritative and per-player; offline Fear is frozen and the decay deadline is reset on login.
- Hallucination packets are targeted to one player; client presentation is isolated from server gameplay state.
- Echo Banishment binds to the canonical Watcher UUID, persists progress/deadlines, pauses if the entity withdraws or unloads, and rejects all Watcher entity joins during the temporary world-wide banishment window.
- Phase 3 source and unit-test additions are present in the feature branch. The latest known successful Actions run is commit 33b8544, which predates the Phase 3 implementation; it is not evidence that Phase 3 passed.
- The Build Hub's The Watcher build runs `gradle --no-daemon clean test check build runGameTestServer`; it must be run against the current feature branch before Phase 3 can be declared fully verified.
- Audio currently reuses a vanilla ambient sound; original audio assets and full entity animation/model work are not claimed as complete.

## Phase 4 — World and GameMode ownership
- [x] Server-authoritative, bounded world manipulation for unpowered trapdoors and fence gates, with durable mutation journaling and lifecycle restoration.
- [x] OP4-gated selective Undo API with live-state comparison and conflict preservation.
- [x] Configurable GameMode triggers from high Fear, an actual hallucination event, or random chance; only the current Watcher target is affected.
- [x] Restore owned GameMode changes on expiry, target change, logout/login recovery, Watcher removal, module disable, and server recovery.
- [ ] OP4 Recovery Review UI for active mutations and conflicts, including explicit preserve/restore conflict resolution.
- [ ] Run Gradle unit tests, Checkstyle, build, and dedicated GameTests against the current Phase 4 source.
- [ ] Complete dedicated-server and multiplayer smoke testing.

### Phase 4 implementation snapshot — initial gameplay slice
- World manipulation changes only existing, unpowered trapdoors and fence gates. It samples a bounded number of positions, never force-loads chunks, and uses the existing recovery journal before applying a change.
- Selective Undo restores a block only when its live state still equals the mod-applied state. If the live state differs from both recorded states, the operation becomes a conflict and leaves the external change untouched.
- GameMode ownership uses the existing durable journal. External GameMode changes are preserved as conflicts and are not automatically retried; OP4 resolution remains explicit.
- The Recovery Review UI is not implemented yet. The service exposes the server-side listing and resolution primitives for the later Control Panel integration.
- The recovery GameTest now uses a permitted unpowered Oak Trapdoor OPEN-state transition, then verifies restoration and preservation of a later external GOLD_BLOCK change. The previous STONE-to-DIRT fixture violated the production allowlist and was invalid; the production safety policy remains unchanged.
- The latest supplied Build Hub run passed compilation, JUnit, Checkstyle, and `build`, but its GameTest failed because of that invalid fixture. The corrected GameTest has been committed; it still requires a fresh Build Hub run before this phase can be marked validated.


## Phase 5 — Administration and API
- [ ] Commands, OP4 Control Panel, admin item.
- [ ] Player/entity/AI/Fear/world/ritual/history controllers.
- [ ] Audit and JSON/CSV export.
- [ ] Public API and compatibility adapters.

## Phase 6 — Release hardening
- [ ] Full dedicated-server and GameTest coverage for all gameplay systems.
- [ ] Performance/regression tests and profiling.
- [ ] Documentation, CI artifact, release candidate, PR review.

## Latest implementation and validation snapshot
- Active development branch: `feature/the-watcher`; `main` and Monster Villager remain untouched by this work.
- The supplied Build Hub run checked out `feature/the-watcher` at `63d438689ba0` and passed compilation, unit tests, Checkstyle, packaging, and `build`; its required recovery GameTest exposed an invalid test fixture (STONE-to-DIRT), not a reason to weaken the production allowlist.
- The recovery GameTest fixture has since been corrected to exercise a supported unpowered Oak Trapdoor OPEN-state toggle, verify restoration, and verify that an external GOLD_BLOCK change is preserved as a conflict.
- Deprecated `ResourceLocation` constructor usages reported by that run were replaced with the Forge 1.20.1 `ResourceLocation.tryBuild` factory.
- A fresh full Build Hub run against the current branch tip is still required. Until it passes, Phase 3 and Phase 4 automated validation remain pending.
- Do not treat source publication, a cancelled run, or an older successful run as a passing build.
- Dedicated-server and multiplayer smoke testing remain separate from automated validation.
