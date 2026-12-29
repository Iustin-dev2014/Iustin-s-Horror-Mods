# THE WATCHER — Technical Design

**Status:** Approved architecture baseline  
**Runtime:** Minecraft 1.20.1 / Forge 47.4.0 / Java 17  
**Build:** Independent Gradle 8.8 workspace

## 1. Architectural invariants

1. Server-authoritative gameplay.
2. One active Watcher per server world, regardless of dimension.
3. Persistent player identity uses UUID, never player name.
4. Client-only classes must never be loaded from dedicated-server code paths.
5. Every world mutation and GameMode transition has ownership/provenance metadata.
6. External changes are never blindly overwritten during restoration.
7. Every admin mutation is permission-checked, validated, audited, and confirmed when destructive.
8. Expensive work is bounded and scheduled against a tick budget.

## 2. Runtime layers

### Common/server
Entity lifecycle and global Watcher coordinator; encounter director and target selector; AI state machine and perception; player memory and Fear service; GameMode ownership manager; world mutation journal and restoration; ritual/event orchestration; persistence, audit, and history; configuration snapshots and validation; admin command handlers and public API.

### Client
Entity renderer/model/animation; Fear HUD; hallucination presentation; camera/post-processing effects; sound presentation; Control Panel screens.

### Networking
Use Forge SimpleImpl with explicit protocol versioning. Server validates every client request against sender identity, permission level, current world, target, rate limit, and operation constraints. Clients never send authoritative state values.

## 3. Forge integration

- Register entities and registry objects through DeferredRegister.
- Register entity attributes on the mod event bus.
- Register server configuration with Forge's SERVER config type.
- Use the Forge 47.4.0 mod-constructor-injected FMLJavaModLoadingContext for the mod event bus and config registration; avoid deprecated static context accessors.
- Isolate renderer and GUI registration behind Dist.CLIENT event subscribers.
- Use Forge lifecycle events for startup/shutdown and server lifecycle management.
- Use versioned SavedData for world-scoped state; player records are keyed by UUID.

## 4. Package boundaries

ai, entity, encounter, sensor, memory, fear, gamemode, manipulation, hallucination, ritual, event, admin, networking, config, persistence, history, api, and client.

Dependencies point inward toward domain contracts. Client code depends on common interfaces, never the reverse.

## 5. World-scoped persistence and single-instance lease

A SavedData record is attached to the Overworld's DimensionDataStorage, because the Overworld remains loaded while dimensions are active. It stores a schema version and the canonical Watcher UUID as the native NBT UUID representation.

All Watcher joins on the logical server pass through the same lease:
- The first entity claims the empty lease.
- The canonical UUID may rejoin after chunk unload or dimension transfer.
- Any different Watcher UUID is rejected before insertion.
- Only KILLED and DISCARDED removal reasons release the lease.
- Chunk unload and dimension transfer do not release the lease.

The join handler performs only an Overworld SavedData lookup and does not access chunks or force-load positions. This is important because Forge documents that entity-join events can occur before a chunk reaches FULL status.

## 6. Entity lifecycle and uniqueness

A world-scoped Watcher coordinator owns the canonical entity UUID and lifecycle state. Spawn requests acquire the single-instance lease before entity insertion. The lease is persisted and reconciled against loaded entities after world load. Duplicate candidates are rejected or safely removed. Cross-dimension target changes do not imply automatic dimension transfer.

## 7. Target selection and AI state transitions

The pure target selector applies the approved precedence in one pass over online candidate snapshots:
1. Administrator-pinned UUID, if eligible and in the Watcher's current dimension.
2. Highest adaptive AI score, with Fear and UUID as deterministic tie-breakers.
3. Highest Fear, with UUID as deterministic tie-breaker.

Offline players are absent from the candidate snapshot. Candidates in other dimensions are temporarily excluded; no cross-dimension teleport is initiated by target selection. Eligibility and GameMode policy are supplied by the server-side candidate builder, not trusted from client packets.

The AI state machine uses an explicit transition graph. Each accepted transition records source state, destination state, reason, and server game time. Illegal transitions and backwards game-time values are rejected. The ADMIN_OVERRIDE transition reason bypasses the normal graph; the admin service must enforce OP4/permission checks before it can request this transition.

## 8. AI and performance

AI transitions are represented as explicit state + transition reason + timestamp and persisted in the Watcher entity NBT together with state timers and the next encounter evaluation time. The encounter director consumes bounded server-side player snapshots. Its evaluation interval adapts to candidate count and target Fear, within configured lower and upper bounds. Player perception sensors sample routes, frequent areas, hiding, sleeping, block breaks, and block interactions. Memory timestamps use Overworld game time so retention and adaptive scoring share one clock. Retention pruning is scheduled periodically rather than executed on every observation. No asynchronous access to Level, Entity, or other game-world state.

## 9. Fear and memory persistence

Player Fear is stored in a separate Overworld SavedData file, keyed by player UUID. The persisted value is bounded to the supported storage range, while the active FearLevel uses the configured maximum. Offline players have no update/decay task, so their Fear remains unchanged. Zero-valued entries are removed to bound storage growth. Behavior memory uses a separate versioned SavedData file with per-player retention and observation limits plus a global observation cap. Sensor collection is server-authoritative and can be disabled independently from the overall gameplay enable switch.

## 10. GameMode ownership

The recovery journal stores player UUID, original GameType, applied GameType, conflict state, and an interruption/recovery-pending marker. The journal is synchronously flushed before applying a GameMode change. Recovery restores only when the live mode still equals the mod-applied mode; if it already equals the original mode the entry is cleared, and if it differs from both values the external change is preserved and the entry is marked conflicted. Recovery runs on server start/stop, gameplay disable, and player login for interrupted operations. Conflict resolution requires OP4 authorization.

## 11. World mutation journal

Each reversible block mutation stores dimension, position, serialized before-state, serialized applied-state, conflict state, and an interruption/recovery-pending marker. The journal is flushed before the block change. Restoration never force-loads chunks and occurs only when the current state still equals the recorded applied state; if the current state equals the original state the entry is cleared, otherwise the external state is preserved as a conflict. Pending entries are retried when their chunk loads. Block-entity states are explicitly rejected until the journal supports block-entity/inventory NBT snapshots. OP4 is required to resolve conflicts.

## 12. Configuration model

Resolve values using immutable snapshots: built-in defaults, global TOML, per-world TOML, GUI override layer.

GUI overrides win. Each key has source and revision metadata. TOML reload validates a candidate snapshot before atomic publication. Invalid candidates leave the previous live snapshot intact. Removing a GUI override reveals the underlying TOML value.

## 13. Admin security

Control Panel access requires OP level 4. Operations that affect other OPs require a separate permission. Server validates all requests; item possession alone grants no authority. Dangerous operations require confirmation tokens bound to the actor and operation. Undo is operation-specific and available only when the journal can prove reversibility.

## 14. Persistence and recovery

Persist schema version, world identity, active Watcher identity, Fear/memory, encounter state, ritual progress, GameMode ownership, world mutation journal, admin audit, and history.

Recovery is hybrid and journal-driven:
- Journal intent is synchronously persisted before a GameMode or block mutation is applied.
- On server shutdown, startup, or gameplay disable, active entries are marked as interrupted and safe restorations are attempted.
- Offline GameMode entries are restored when the player next logs in; block entries in unloaded chunks are retried when those chunks load.
- Restoration compares live state against both original and applied values. Conflicts preserve the live external state and remain in the journal for OP4 resolution.
- Ordinary reconnects and chunk reloads do not restore active operations because recovery-pending state is tracked per journal entry.
- Block-entity changes are refused until their full NBT state can be journaled.
- Never infer that a missing entity means every outstanding mutation is safe to reverse.

## 15. Public API

Expose stable interfaces for AI state queries/control, Fear queries/updates, spawn requests, rituals, event registration, and queries. API entry points validate logical side and lifecycle. Breaking API changes require explicit versioning.

## 16. Build and verification

Independent Gradle build; Java 17 toolchain; Forge 47.4.0 dependency; unit tests for persistence, recovery policy, sensor sampling, AI state persistence, adaptive scheduling, and permission policy; dedicated GameTest server execution for world recovery; Checkstyle static analysis; separate GitHub Actions workflow and JAR artifact. Phases 1 and 2 have passing CI on the feature branch. This does not claim a manual multiplayer/live-server smoke test. No changes to the MonsterVillager project or its workflow.

## 17. Failure handling

Expected failures are surfaced with context and correlation IDs. Never swallow exceptions. World mutation, config reload, admin operations, and persistence must either complete atomically or leave a recoverable journal entry.


## 18. Implemented Phase 1–2 details

The current implementation uses:
- `WorldStateData` for the canonical Watcher UUID and administrator-pinned target.
- `PlayerFearData` and `PlayerMemoryData` as separate Overworld SavedData stores, both UUID-keyed and bounded.
- `RecoveryJournalData` + `RecoveryService` for pre-flushed GameMode/block mutation intents and conflict-safe recovery.
- `WatcherAiController` + entity NBT for persisted AI state/timers.
- `AdaptiveEncounterScheduler` for bounded encounter reevaluation intervals.
- `PlayerBehaviorSensors` + `SensorSamplingPolicy` for server-side observation sampling.
- `AdminPermissionPolicy` and `WatcherAdminService` for the OP4 authorization boundary.

The GameTest server currently exercises safe block restoration and preservation of externally modified blocks. GameMode restore decisions and permission thresholds are covered by unit tests. Full Control Panel, command, audit/history, ritual, Fear HUD, hallucination, and client presentation work remains in later phases.
