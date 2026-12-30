# Phase 3 — Horror Gameplay

**Target runtime:** Minecraft 1.20.1 · Forge 47.4.0 · Java 17

## Fear progression

Fear is stored per player UUID in the existing Overworld SavedData. Online players gain Fear once per second while a Watcher is within the configured proximity radius. Line of sight and Hunting/Attack states add configurable pressure. Fear decays by one point on a per-player deadline only while the Watcher is not nearby. The deadline is reset on login, so offline time does not change Fear.

The Fear HUD is sent only to the affected client and is visible only while the Watcher is nearby, the HUD is enabled, and the configured threshold is met.

## Hallucinations and presentation

Hallucination attempts are evaluated per player using server game time and a player-persistent cooldown. The server chooses an event and sends it only to that player. The client owns presentation: a restrained vignette, optional camera roll/pitch distortion, and a local ambient cue. No client packet can authoritatively mutate world state.

The current audio cue intentionally reuses a vanilla ambient sound as a placeholder. Original OGG assets, final mix, creature animation rig, and final model/texture work remain separate art/audio deliverables.

## Echo Banishment ritual

The first ritual definition is **Echo Banishment**:

1. Place a Lodestone at the center.
2. Place four Crying Obsidian blocks on the four horizontal cardinal sides of the Lodestone.
3. Place a Soul Torch on top of each Crying Obsidian block.
4. While a canonical Watcher is active within 64 blocks, right-click the Lodestone with an Echo Shard in the main hand.

The server consumes one Echo Shard (unless the player is in Creative) and starts a single world-wide ritual session bound to the exact canonical Watcher UUID. The channeler must remain alive, in the same dimension, and within three blocks of the altar. The ritual pauses if the Watcher is unloaded, changes dimension, or withdraws beyond 64 blocks. The Watcher can interrupt while it is within the configured interruption radius and has line of sight to the channeler. An interruption removes the configured percentage of progress and places the Watcher into its Ritual Interrupted AI state, followed by an actual pathfinding retreat away from the channeler. The configurable interruption cooldown defaults to 240 ticks so the retreat can complete before another interruption. Ordinary damage is ignored: only the ritual banishment path can defeat the entity through normal gameplay.

Completing the configured channel time discards the exact Watcher UUID and stores a temporary world-wide banishment deadline against Overworld game time. If the entity is currently unloaded, its canonical lease is released. All Watcher entity joins are rejected until the deadline expires, preventing both the banished UUID and replacement entities from bypassing the temporary banishment. This is a ritual-only defeat path; ordinary combat remains non-permanent. The persisted banishment marker is exposed for encounter/spawn gating. The natural spawn director must consult the global banishment marker when its spawning phase is implemented.

## Configuration

New settings are under fear, hallucinations, and rituals in the_watcher-server.toml, including interruption cooldown, progress penalty, and banishment duration. Values are bounded by ForgeConfigSpec. Network messages use a strict protocol version and are server-to-client only for gameplay presentation.

## Verification limits

The Phase 3 implementation and its unit tests are committed, but the latest known successful GitHub Actions run predates this implementation. Run the The Watcher Build Hub against `feature/the-watcher` and require the complete Gradle command (`clean test check build runGameTestServer`) to pass before treating this phase as verified. A successful automated build and unit test run do not replace manual dedicated-server and multiplayer testing.

The implementation uses vanilla audio as a temporary cue and does not claim final custom sound assets.
