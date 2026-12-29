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
- Isolate renderer and GUI registration behind Dist.CLIENT event subscribers.
- Use Forge lifecycle events for startup/shutdown and server lifecycle management.
- Use SavedData (or an equivalently versioned server-owned persistence layer) for world-scoped state; player records are keyed by UUID.

## 4. Package boundaries

`ai`, `entity`, `encounter`, `sensor`, `memory`, `fear`, `gamemode`, `manipulation`, `hallucination`, `ritual`, `event`, `admin`, `networking`, `config`, `persistence`, `history`, `api`, and `client`.

Dependencies point inward toward domain contracts. Client code depends on common interfaces, never the reverse.

## 5. World-scoped persistence and single-instance lease

A `SavedData` record is attached to the Overworld's `DimensionDataStorage`, because the Overworld remains loaded while dimensions are active. It stores a schema version and the canonical Watcher UUID.

All Watcher joins on the logical server pass through the same lease:
- The first entity claims the empty lease.
- The canonical UUID may rejoin after chunk unload or dimension transfer.
- Any different Watcher UUID is rejected before insertion.
- Destructive removal releases the lease only when the removed UUID is canonical.
- Chunk unload and dimension transfer do not release the lease.

The join handler performs only an Overworld SavedData lookup and does not access chunks or force-load positions. This is important because Forge documents that entity-join events can occur before a chunk reaches FULL status.

## 6. Entity lifecycle and uniqueness

A world-scoped Watcher coordinator owns the canonical entity UUID and lifecycle state. Spawn requests acquire the single-instance lease before entity insertion. The lease is persisted and reconciled against loaded entities after world load. Duplicate candidates are rejected or safely removed. Cross-dimension target changes do not imply automatic dimension transfer.

## 7. AI and performance

AI transitions are represented as explicit state + transition reason + timestamp. Sensors publish bounded observations; the director consumes snapshots rather than repeatedly scanning all entities. Adaptive intervals and budgets are configurable. No asynchronous access to Level, Entity, or other game-world state.

## 8. Fear and memory persistence

Player records use UUID keys and schema versions. Fear is bounded to the configured range and does not change while the player is offline. Memory retention is independent of audit and history retention. Invalid records are rejected/quarantined with diagnostics rather than silently trusted.

## 9. GameMode ownership

A manipulation record contains player UUID, original GameType, applied GameType, operation ID, timestamp, and ownership/version marker. Before restoration, compare the live GameType and ownership marker. If an external actor changed the mode, mark a conflict and route it to recovery/admin UI rather than overwriting it.

## 10. World mutation journal

Each reversible mutation stores dimension, position, before-state, after-state, actor/event ID, timestamp, and restoration status. Restore only if current block state equals the recorded after-state and the target chunk is safely available. Block entities and inventories require type-specific snapshots; unsupported modded states are not automatically mutated.

## 11. Configuration model

Resolve values using immutable snapshots: built-in defaults, global TOML, per-world TOML, GUI override layer.

GUI overrides win. Each key has source and revision metadata. TOML reload validates a candidate snapshot before atomic publication. Invalid candidates leave the previous live snapshot intact. Removing a GUI override reveals the underlying TOML value.

## 12. Admin security

Control Panel access requires OP level 4. Operations that affect other OPs require a separate permission. Server validates all requests; item possession alone grants no authority. Dangerous operations require confirmation tokens bound to the actor and operation. Undo is operation-specific and available only when the journal can prove reversibility.

## 13. Persistence and recovery

Persist schema version, world identity, active Watcher identity, Fear/memory, encounter state, ritual progress, GameMode ownership, world mutation journal, admin audit, and history.

Recovery is hybrid:
- Automatically restore only operations proven safe.
- Surface conflicts in the Control Panel.
- Preserve unresolved journal entries.
- Use atomic/transactional writes and backups.
- Never infer that a missing entity means every outstanding mutation is safe to reverse.

## 14. Public API

Expose stable interfaces for AI state queries/control, Fear queries/updates, spawn requests, rituals, event registration, and queries. API entry points validate logical side and lifecycle. Breaking API changes require explicit versioning.

## 15. Build and verification

Independent Gradle build; Java 17 toolchain; Forge 47.4.0 dependency; unit and integration tests; dedicated-server smoke/GameTest execution; Checkstyle static analysis; separate GitHub Actions workflow and JAR artifact. No changes to the MonsterVillager workflow.

## 16. Failure handling

Expected failures are surfaced with context and correlation IDs. Never swallow exceptions. World mutation, config reload, admin operations, and persistence must either complete atomically or leave a recoverable journal entry.
