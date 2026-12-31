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
- [x] OP4 Recovery Review interface with paginated active/conflict listings, explicit preserve/restore actions, and server-side authorization.
- [x] Run Gradle unit tests, Checkstyle, build, and dedicated GameTests against the current branch head after Recovery Review was added (GitHub Actions run 52951149831: success; 18/18 tasks executed; 1/1 required GameTests passed; artifact uploaded).
- [ ] Complete dedicated-server and multiplayer smoke testing of Recovery Review actions.

### Phase 4 implementation snapshot — implementation and automated validation complete
- World manipulation changes only existing, unpowered trapdoors and fence gates. It samples a bounded number of positions, never force-loads chunks, and uses the recovery journal before applying a change.
- Selective Undo restores a block only when its live state still equals the mod-applied state. If the live state differs from both recorded states, the operation becomes a conflict and leaves the external state untouched.
- GameMode ownership uses the durable journal. External GameMode changes are preserved as conflicts and are not automatically retried.
- The OP4 Recovery Review interface is available through `/watcher recovery`. It lists up to eight records per page, provides clickable navigation and actions, and re-authorizes every action server-side. Block conflicts support Restore Original / Preserve External; GameMode conflicts support the same choices, with original-mode restoration requiring the player to be online. Active GameMode entries can be restored safely when the player is online; offline recovery remains pending until login.
- Block conflict restoration refuses unloaded chunks and malformed journal state. Preserve External clears the journal record without modifying the current external state.
- The recovery GameTest uses a permitted unpowered Oak Trapdoor OPEN-state transition, verifies restoration, then verifies that an external GOLD_BLOCK change is preserved as a conflict. The production allowlist remains unchanged.
- A dedicated `.github/workflows/the-watcher-ci.yml` workflow now pins Java 17 / Gradle 8.8 and runs unit tests, Checkstyle, packaging, and the dedicated Forge GameTest server; it uploads the JAR on success.
- Current-head automated validation passed on commit `cba754310bb3199b5a4246e186de2476862e292a`; the branch head matches this tested commit. The remaining unchecked item is a real dedicated-server/multiplayer smoke test of the Recovery Review interface and actions.
  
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
- The user-supplied Build Hub run on 2026-12-31 completed `clean test check build runGameTestServer` successfully, including the corrected recovery GameTest (1/1 required tests passed). The conflict-preservation warning in that run was expected test behavior.
- After that successful run, the OP4 Recovery Review command interface, offline-safe GameMode conflict preservation, defensive block-conflict handling, and the dedicated The Watcher CI workflow were added.
- The current branch tip therefore needs a fresh CI run; the earlier successful run does not validate code committed afterward.
- The new CI workflow pins Java 17 and Gradle 8.8, runs unit tests, Checkstyle, full build and dedicated GameTests, and uploads the JAR on success.
- Do not treat source publication, a cancelled run, or an older successful run as a passing build.
- Dedicated-server and multiplayer smoke testing of the Recovery Review interface remain separate from automated validation.
