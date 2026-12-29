# THE WATCHER — Game Design Document

**Status:** Approved design baseline  
**Target:** Minecraft 1.20.1 · Forge 47.4.0 · Java 17  
**Project:** Independent mod in `TheWatcher/`

## 1. High concept

The Watcher is a shared, adaptive horror entity. Its presence escalates psychological pressure through observation, stalking, hallucinations, environmental interference, and rare direct attacks. The experience combines psychological, supernatural, cosmic, and survival horror.

## 2. Entity identity

An extremely tall humanoid silhouette with glowing white eyes, elongated neck and arms, sharp fingers, optional additional limbs, and organic surface treatment. Movement alternates between unnatural stillness, slow motion, and sudden repositioning. Dedicated horror animations include head-only tracking and unnatural head tilts. All presentation systems are configurable.

The initial development renderer is intentionally a placeholder. Final model, textures, animation rig, and sound assets are separate production deliverables.

## 3. World presence and spawning

- At most one active Watcher exists in the entire server world, across dimensions.
- Natural spawning is configurable by dimension and encounter conditions.
- Creative natural spawning is disabled by default and may be enabled through TOML.
- Spawn eligibility is separate from GameMode manipulation eligibility.
- Spawn frequency, weather, abandoned-village proximity, and other conditions are configurable.
- Administrators may spawn at their position or specified coordinates.
- Administrative spawning does not bypass the global single-instance invariant.

## 4. Target selection

Priority:
1. Explicit administrator target.
2. Adaptive AI selection.
3. Highest-Fear eligible player.

When the target disconnects, select another eligible player. When the target is in another dimension, temporarily release that target instead of automatically dimension-hopping. The director may select an eligible player in the Watcher's current dimension.

## 5. AI state model

Dormant, Observation, Suspicion, Stalking, Hunting, Attack, Retreat, Disappearing, Cooldown, RitualInterrupted.

Transitions must be explicit, validated, observable in debug mode, and covered by tests. AI decisions use bounded, tick-budgeted work.

## 6. Perception and memory

Perception inputs include distance, line of sight, light, movement, footsteps and other sounds, and player behavior.

Persistent player memory may include home/base and frequently visited locations, sleeping/hiding locations, routes, movement patterns, previous encounters, and player actions. Memory is keyed by UUID. Retention is independently configurable. Offline Fear is frozen.

## 7. Fear system

Each player has an independent Fear value. Fear influences hallucination intensity, audio/visual effects, encounter escalation, AI aggression, and eligible GameMode events. HUD appears only while the Watcher is nearby; its threshold is configurable. Fear persists across disconnects.

## 8. Hallucinations and sensory effects

Mixed architecture:
- Individual client-side effects for private visual/audio experiences.
- Server-authoritative world events for effects that mutate shared state.

Each hallucination category is independently configurable. Concepts include distant silhouettes, false footsteps, fake encounters, peripheral movement, voices, whispers, moving shadows, glitch, vignette, and camera shake.

## 9. World manipulation

The Watcher may influence particles/fog, weather, redstone, doors/windows, lights, selected blocks, and ambient sounds.

Safety requirements:
- Block allowlists/denylists and per-event mutation budgets.
- Journal every reversible mutation.
- Restore only when current state still matches the state applied by this mod.
- Never overwrite a later player or third-party-mod change during automatic restoration.
- Unknown modded content is guarded; compatibility adapters require explicit safe handling.

## 10. GameMode manipulation

Survival, Adventure, Spectator, and Creative may be destinations, subject to configuration. Only the current target is eligible. Triggers include Fear thresholds, hallucination windows, and configured random conditions.

Record original GameMode and an ownership/version marker. Restore according to a separate policy for disappearance, kill/despawn, disable, shutdown, and recovery. Never overwrite an external GameMode change that superseded the mod-owned transition.

## 11. Rituals and defeat

Only rituals can defeat the Watcher. Ordinary combat cannot provide permanent defeat. Rituals may use special recipes/items and player-built structures. The Watcher can interrupt a ritual; interruption reduces progress. Successful rituals can produce temporary banishment or other configured effects. Ritual types, progress, interruption, and outcomes are configurable.

## 12. Audio

Configurable footsteps, breathing, whispers, distorted sounds, distant laughter, low-frequency ambience, and event-specific cues.

## 13. Multiplayer

One shared Watcher per server; Fear and memory are per-player. Shared world events are server-authoritative; private hallucinations and presentation effects are sent only to relevant clients.

## 14. Administration

OP level 4 can access the Control Panel by command and authorized admin item. Sections: Player Manager, Entity Control, AI Controller, Fear Manager, World Manipulation, Configuration, Event Trigger, Debug Console, Ritual Controller, Sound Controller, Animation Controller, and World History.

Entity controls include spawn, teleport, despawn, kill, freeze, force state, change target, reset AI, and temporary invulnerability. A kill command removes the entity administratively; it is not a gameplay defeat method.

A stop command opens individual subsystem toggles and Resume All. Core integrity/recovery safeguards cannot be disabled by these toggles.

## 15. Configuration and retention

TOML and GUI changes apply live. GUI overrides take precedence over global and per-world TOML values. Removing a GUI override returns a value to its underlying TOML source. Memory, audit, and history retention are independently configurable.

## 16. Performance and compatibility

Use configurable tick budgets, adaptive intervals, bounded scans, and per-event mutation caps. Support external modded content through guarded adapters; unknown content must fail safely rather than corrupt the world.

## 17. Acceptance criteria

A release must demonstrate single-instance enforcement, deterministic targeting, persistent per-player Fear, server-authoritative world changes, safe GameMode ownership/restoration, ritual-only defeat, permission validation, recovery, config precedence, and dedicated-server compatibility.
