<div align="center">

# ☠️ IUSTIN'S HORROR MODS ☠️

<img src="https://readme-typing-svg.demolab.com?font=Orbitron&weight=800&size=24&duration=2600&pause=700&color=FF2D55&center=true&vCenter=true&width=800&lines=WELCOME+TO+THE+DARK+SIDE+OF+MINECRAFT;NOT+EVERY+VILLAGER+IS+INNOCENT;HORROR.+SURVIVAL.+UNEXPECTED+ENCOUNTERS.;CREATED+BY+IUSTIN" alt="Animated horror project banner" />

![Minecraft](https://img.shields.io/badge/Minecraft-Java%20Edition-2E8B57?style=for-the-badge&logo=minecraft&logoColor=white)
![Forge](https://img.shields.io/badge/Forge-1.20.1%20%7C%2047.4.0-orange?style=for-the-badge)
![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Build](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)
![Creator](https://img.shields.io/badge/Created%20by-Iustin-8A2BE2?style=for-the-badge)

### 🔴 A growing collection of Minecraft horror projects

**A repository created by Iustin — where familiar Minecraft worlds become unsettling.**

![Divider](https://capsule-render.vercel.app/api?type=rect&color=0:140014,50:7A0019,100:16001F&height=3&section=header)

</div>

> [!CAUTION]
> This repository contains horror-themed gameplay concepts, unsettling creature designs, and intense cinematic encounters. Install and play at your own discretion.

## 🧭 Contents

- [Project identity](#-project-identity)
- [Current project](#-current-project-monster-villager)
- [Features](#-feature-highlights)
- [Gameplay systems](#-gameplay-systems)
- [Installation](#-installation)
- [Controls](#-controls)
- [Troubleshooting](#-troubleshooting)
- [Development](#-development)
- [Roadmap](#-roadmap)
- [Credits](#-credits)

---

## PROJECT IDENTITY

This repository is created and maintained by **Iustin**.

It is a home for horror-themed Minecraft mod development and experiments.

The repository's featured project on `main` is **Monster Villager**.

The design goal is to turn familiar Minecraft encounters into unsettling stories.

Gameplay systems, creature behavior, animation, atmosphere, and player interaction are central themes.

New horror concepts may be explored here as the collection grows.

Only features present on the current default branch are described as implemented.

Experimental work on other branches is not automatically part of the `main` release.

Project status and build output should always be checked against the latest commit.

Welcome to the dark side of the village.

---

## CURRENT PROJECT SNAPSHOT

Project: Monster Villager.

Mod ID: `monstervillager`.

Current generated mod version: `4.0.0`.

Minecraft target: `1.20.1`.

Mod loader: Minecraft Forge `47.4.0`.

Java toolchain: Java `17`.

Gradle version configured by CI: `8.8`.

Primary language: Java.

Build automation: GitHub Actions.

Source generation: `.github/workflows/main.yml`.

---

## WHAT IS MONSTER VILLAGER?

Monster Villager begins with a familiar Minecraft silhouette: the villager.

It twists that familiar presence into a hostile, cinematic creature called the Stalker.

The entity is registered as `monstervillager:monster_villager`.

It belongs to the monster category rather than the passive-villager category.

It has a dedicated spawn egg named Monster Villager Spawn Egg.

The creature has custom entity data for phase, victim, owner, facing, and form state.

Its behavior is built around staged encounters rather than a single instant attack.

The creature can become a companion after the taming interaction.

An untamed creature and an owned creature do not follow the same interaction rules.

The result is intended to support both horror encounters and companion gameplay.

---

## HORROR DESIGN PILLARS

Familiarity: use recognizable Minecraft spaces and entities as the starting point.

Contrast: let a seemingly ordinary villager become something deeply unsettling.

Telegraphing: major attacks are represented by animation phases.

Atmosphere: sound, particles, camera work, and timing reinforce the encounter.

Agency: a tamed creature can be commanded instead of treated as a permanent enemy.

Persistence: the entity is configured to remain persistent after spawning.

Multiplayer awareness: ownership and targets are represented with synchronized entity data.

Server authority: gameplay actions are routed through the network channel.

Readability: the command panel separates commands, actions, targets, dialogue, and emotes.

Extensibility: the current implementation provides a foundation for future horror systems.

---

## THE STALKER ENTITY

The Stalker is implemented by `StalkerEntity`.

It extends Minecraft's `PathfinderMob`.

Its registered dimensions are approximately 0.6 blocks wide and 1.95 blocks tall.

The entity is configured with a client tracking range of 10.

The entity update interval is configured as one tick.

The constructor marks the entity as persistent.

Entity state is synchronized through Minecraft entity data accessors.

The synchronized state includes the current phase and victim entity ID.

Ownership is represented with an optional UUID.

Additional synchronized flags represent smiling, guardian, brutal, and multi-target states.

---

## ENTITY STATE AND MODES

The companion modes are FOLLOW, STAY, and GUARD.

FOLLOW is the default follow-style companion mode.

STAY tells the companion to remain in place.

GUARD represents a defensive companion mode.

The current mode is stored by the entity.

Owner identity is stored separately from the visible owner name.

Target tracking uses UUID collections.

Owner-designated targets are tracked independently.

Temporary victim state is distinct from long-term ownership.

State transitions are coordinated with the entity's server-side behavior.

---

## TAMING AND OWNERSHIP

The entity exposes an `isTamed()` state based on its owner UUID.

The owner is checked before owner-only companion interactions are accepted.

An untamed Stalker can follow its hostile encounter behavior.

A tamed Stalker is handled as an owned companion.

Non-owner interactions are not treated as owner commands.

The Cursed Command Block item is described in-game as a key to taming.

The item tooltip instructs the player to right-click the monster villager.

The item has an enchanted foil effect.

The item is fire resistant and has EPIC rarity.

The current item implementation occasionally plays a Warden proximity sound while selected.

---

## CINEMATIC ATTACK CHOREOGRAPHY

The choreography is centralized in the `Choreo` class.

Animation is represented as named phases with explicit tick lengths.

Phases include TRANSFORM, GRAB, SLAM, REGRAB, DRAG, and LIFT.

Additional phases include TRIES, PUNCH1, PUNCH2, and WEAPON_TRANSFORM.

The devour sequence uses DEVOUR_GRAB, DEVOUR, SPIT, AFTER, and COLLECT.

Keyframe values are interpolated to avoid abrupt pose changes.

The interpolation helper uses smoothstep-style easing.

Victim positioning is calculated from distance, height, tilt, and turn values.

Impact moments are represented by explicit tick markers.

Camera and model animation code consume the choreography state.

---

## DEVOUR SEQUENCE

The devour sequence is a staged animation, not a single damage call.

It begins with a dedicated DEVOUR_GRAB phase.

The victim pose is brought toward a horizontal orientation.

The DEVOUR phase maintains a controlled victim pose over time.

The SPIT phase is represented as a separate transition.

The AFTER phase provides a post-attack interval.

The COLLECT phase is used for the follow-up collection behavior.

The animation uses interpolated positions and angles.

The Stalker tracks the devoured head item as entity state.

The sequence is intended to read as a cinematic horror event.

---

## WEAPON INTERACTION

The choreography includes a dedicated WEAPON_TRANSFORM phase.

The phase uses a short recoil-like movement profile.

The pose is designed to remain visually readable.

The animation avoids unnecessary repeated body rotations.

The weapon-related transition is separate from the devour phases.

The entity tracks the devoured head item independently.

Player attack handling distinguishes the main hand from other interactions.

The implementation differentiates an untamed encounter from a tamed companion.

Owner interaction is not intended to trigger the untamed devour sequence.

Use the exact current branch implementation as the source of truth for combat rules.

---

## COMPANION COMMAND PANEL

The client command screen is implemented by `CommandScreen`.

The screen is titled Panoul Blestemat in its internal component title.

The panel opens through the registered G key mapping.

The panel is divided into five tabs.

The tabs are Comenzi, Actiuni, Tinte, Dialog, and Animatii.

The screen does not pause the game.

Commands are sent to the server through the mod network channel.

The panel displays the current companion state and mode.

The interface is designed as a compact control center.

The command panel is client-side UI; gameplay actions are handled through network messages.

---

## COMMAND TAB

The command tab provides a text input.

The input accepts a long command string.

The Execute button sends the entered command.

The Enter key can submit the focused command field.

Command history can be navigated with the up and down arrow keys.

The panel includes quick time-of-day actions.

The panel includes clear-weather and thunder-weather actions.

The panel includes a healing shortcut.

The panel includes Creative and Survival shortcuts.

The panel includes a village-location shortcut.

---

## ACTION TAB

The action tab exposes the companion's behavior modes.

The available modes are Follow Me, Stay Here, and Guard Me.

The current mode is reflected in the panel.

The action tab can toggle the creature's Guardian form.

The action tab includes a Come to Me command.

The action tab includes a request for a rare gift.

The action tab includes a Stop action for cancelling targets.

The action tab includes a release action.

Release requires a second confirmation click.

The two-step confirmation reduces accidental release actions.

---

## TARGET MANAGEMENT

The target tab lists nearby living entities.

Armor stands are excluded from the target list.

The local player is excluded from the target list.

Spectators and dead entities are excluded.

The owned companion and the selected companion are excluded.

Targets are limited to a range of 48 blocks in the client-side list.

Targets are sorted by distance from the player.

The list supports name filtering.

The interface supports selecting multiple targets.

The selection is capped at 30 entity IDs in the client screen.

---

## DIALOGUE AND EMOTES

The dialogue tab offers predefined interaction topics.

Dialogue topics include greeting and jokes.

Other topics include stories and horror-themed dialogue.

Compliments, advice, philosophy, and hunger are also represented.

The emote tab offers multiple expressive actions.

Emotes include dancing, jumping, bowing, refusal, and anger.

Additional emotes include levitation, spinning, and hopping.

Rocking, shaking, flattening, and lying down are also represented.

Dialogue and emote requests are sent as network actions.

The panel keeps these interactions separate from combat commands.

---

## NETWORKING MODEL

The mod uses Forge's SimpleChannel networking API.

The channel resource location is `monstervillager:main`.

The protocol version is currently `4` in the generated source.

Action messages carry an action enum and relevant arguments.

Open messages carry the companion state required by the client panel.

Control messages carry movement control state.

Client-side UI requests are sent to the server.

Gameplay state changes are processed through message handlers.

Client-only classes are isolated from dedicated-server registration paths.

Keep packet validation and server-side authorization in mind when extending this system.

---

## GUARDIAN FORM

The entity has a synchronized Guardian flag.

The action panel can switch between villager form and Guardian form.

The client renderer has dedicated Guardian-related texture resources.

The generated texture set includes `guardian.png`.

The generated texture set includes `guardian_eyes.png`.

The Guardian texture uses a light, gold, and cyan palette.

The texture-generation script creates the assets during the workflow.

The Guardian form is represented as a distinct visual state.

The companion panel reports whether the entity is currently a Guardian.

The Guardian state is part of the existing Monster Villager feature set.

---

## CUSTOM ENTITY TEXTURES

The workflow generates the Monster Villager entity texture.

The generated base texture is `monster_villager.png`.

The workflow also generates `monster_villager_eyes.png`.

The texture generator uses deterministic random seeds.

The image output is written as PNG data.

The entity appearance uses a villager-inspired disguise.

The horror creature appearance uses darker flesh and red accents.

The texture includes a dedicated eye layer.

The Guardian receives a separate texture and eye layer.

Generated assets are reproducible from the workflow source.

---

## CUSTOM MODEL AND RENDERING

The client package contains the custom entity model and renderer.

The client setup registers a model layer definition.

The entity renderer is registered for the Monster Villager entity type.

The model uses animation phases from the choreography system.

The renderer consumes synchronized entity state.

The model updates body-part rotations from phase timing.

The animation system includes victim struggle and impact poses.

Additional client renderers handle cinematic presentation.

Client-only rendering code is annotated for the client distribution.

Keep renderer and model code out of dedicated-server execution paths.

---

## CINEMATIC CAMERA

The client package includes a `Cinematic` camera controller.

The camera controller observes the local player's encounter state.

It detects an active Stalker targeting the local player.

The camera position is calculated relative to the attacker and victim focus.

Camera movement is smoothed between positions.

Camera obstruction is checked with a visual block clip.

The controller can temporarily switch to a first-person camera mode.

The player's previous camera mode is restored when the encounter ends.

Camera shake is driven by choreography impact values.

The HUD overlay adds cinematic letterbox bars during the sequence.

---

## PLAYER CORPSE PRESENTATION

The client package contains a `CorpseRenderer`.

The renderer recognizes a specially named corpse armor stand.

It reads the skull owner profile from the head item.

It uses the profile to resolve a player skin texture.

The renderer builds a player model for the corpse presentation.

The cached model is held in a weak-key map.

The rendering code is client-only.

The presentation is intended to make the aftermath more personal.

Skin availability can depend on the profile and client cache.

This renderer is a visual effect and does not replace the server entity model.

---

## PARTICLES AND VISUAL FEEDBACK

The Stalker implementation defines red dust particles.

It also defines cyan dust particles.

Gold dust particles are available for visual feedback.

Particle colors distinguish different visual states.

Impact timing is connected to the choreography phase.

The cinematic controller can add a red-tinted overlay during intense moments.

The camera can shake during selected impacts.

Visual effects should remain readable in multiplayer.

Future effects should avoid excessive per-tick particle spawning.

Use server-side event timing and client-side rendering for clean separation.

---

## SOUND AND ATMOSPHERE

The Cursed Command Block can emit a Warden proximity sound.

The sound is played rarely while the item is selected.

The choreography uses existing Minecraft sound events for feedback.

Villager sounds are used in selected creature states.

Evoker and Totem sounds are also referenced by the entity behavior.

Ender Dragon and Beacon sounds contribute to major transitions.

Sound volume and pitch are set at the call site.

Sound should reinforce timing rather than overwhelm normal gameplay.

Future custom sound assets can extend the existing atmosphere.

Keep sound playback on the correct logical side.

---

## CURSED COMMAND BLOCK ITEM

The item ID is `monstervillager:cursed_command_block`.

The item is registered through the mod item registry.

It has EPIC rarity.

It cannot stack beyond one item.

It is fire resistant.

It always displays the enchanted foil effect.

The tooltip includes dark, cryptic text.

The tooltip tells the player to right-click the Monster Villager.

The item is added to the Tools and Utilities creative tab.

The current branch includes a shaped crafting recipe for this item.

---

## CRAFTING RECIPE

The recipe ID is `monstervillager:cursed_command_block`.

The recipe type is `minecraft:crafting_shaped`.

The pattern is a cross shape.

The four outer cross positions use Totems of Undying.

The center position uses a vanilla Command Block.

The recipe output is one Cursed Command Block.

The recipe is generated into the mod data resources.

The item is registered as a normal mod item.

The recipe does not imply that a dungeon structure is present on `main`.

Check the generated data resources when changing the recipe.

---

## CREATIVE INVENTORY

The Monster Villager spawn egg is added to the Spawn Eggs tab.

The Cursed Command Block is added to Tools and Utilities.

The spawn egg uses the Forge spawn egg item implementation.

The spawn egg has configured primary and secondary colors.

The Cursed Command Block is a single-stack item.

The item uses EPIC rarity.

The item is fire resistant.

Creative tab insertion is handled during the creative tab contents event.

Keep item registration and tab insertion synchronized.

New items should have matching models, textures, and language keys.

---

## ADVANCEMENTS AND PROGRESSION

The generated resources include a taming advancement.

The taming advancement uses a challenge frame.

The generated resources include a rider advancement.

The rider advancement uses a goal frame.

The taming advancement references the Cursed Command Block icon.

The rider advancement references the Elytra icon.

The advancement text is defined through language keys.

The current generated criteria use the impossible trigger.

These definitions provide presentation entries, not automatic gameplay triggers.

Future progression work should replace placeholder criteria with real triggers.

---

## CUSTOM DAMAGE TYPE

The mod defines a custom damage type resource named `punch`.

The damage type message key is `monstervillager.punch`.

The damage type uses the `never` scaling mode.

The exhaustion value is zero.

The generated tags include bypasses_invulnerability.

The generated tags include bypasses_armor.

The generated tags include bypasses_resistance.

The generated tags include bypasses_enchantments.

The generated tags include bypasses_shield.

Review balance carefully before changing custom damage semantics.

---

## VILLAGE-RELATED LOGIC

The generated Java includes a `VillageData` saved-data class.

Village data is stored using Minecraft SavedData.

The saved data uses the key `monstervillager_villages`.

Village identifiers are stored as long values.

The data is loaded from a long array in NBT.

The data is written back as a long array.

The event logic can inspect village structure membership.

The implementation uses the Minecraft village structure tag.

Village-specific behavior should be tested in newly generated and existing worlds.

Do not assume experimental dungeon-generation work exists on the default branch.

---

## SERVER-SIDE GAMEPLAY

Entity AI and authoritative state belong on the logical server.

Network requests must be validated before changing gameplay state.

Owner checks should be performed server-side.

Target entity IDs should be resolved against the current server level.

Do not trust client-provided entity IDs without validation.

Do not access Bukkit APIs in this Forge mod.

Do not mutate world state from arbitrary asynchronous tasks.

Keep entity ticking bounded and avoid unbounded world scans.

Persist only the state that must survive world reloads.

Test behavior with a dedicated server as well as an integrated server.

---

## CLIENT-SIDE GAMEPLAY

Client-only code lives in the client package.

Client setup registers model layers and renderers.

Key mappings are registered on the mod event bus.

The G key opens the companion panel.

The Z key mapping is used for the downward flight control.

Movement controls are transmitted when their state changes.

Camera and HUD effects run on the client.

Client renderers must not be loaded on a dedicated server.

Keep client-only classes behind Forge distribution boundaries.

Test both keyboard and controller-like input paths when extending controls.

---

## FLIGHT AND RIDING CONTROLS

The generated client input handler reads the companion riding state.

Movement control state includes up, down, and boost flags.

Control messages are sent when the local control state changes.

The Z key mapping is registered for downward movement.

The companion movement implementation includes a flight routine.

The control state is represented by a small immutable record.

Server-side control state is keyed by player UUID.

Empty control states are removed from the server map.

Clear player control state when the player leaves or dismounts.

Validate movement limits to prevent unexpected acceleration or desynchronization.

---

## MULTI-TARGET BEHAVIOR

The entity data includes a MULTI flag.

The implementation maintains waiting and active target collections.

Target UUIDs are used for durable identity.

The owner can designate targets through the command interface.

The target panel supports selecting multiple living entities.

The UI selection limit is 30.

The all-hostiles action is available from the target tab.

The entity behavior includes group-oriented target handling.

Multiplayer target selection should be tested with several connected players.

Future changes should preserve clear ownership and target authorization.

---

## RIVAL AND PROVOCATION BEHAVIOR

The entity tracks a rival UUID.

The entity stores duel timing state.

The entity tracks provocation state.

The entity can remember which UUID provoked it.

The code includes a duel path for another Monster Villager.

Rival logic is separate from the owner relationship.

Do not treat every Monster Villager as a friendly companion.

Target validity should be checked before continuing a duel.

Entity removal and dimension changes should clear stale target references.

Combat balancing should consider multiple Stalkers in the same area.

---

## BUILD PIPELINE

The repository uses GitHub Actions to generate and compile the mod.

The workflow installs a Java 17 toolchain.

The workflow configures Gradle 8.8.

The workflow creates the `mod` project directory.

The workflow generates Gradle settings and build files.

The ForgeGradle plugin is configured in the generated build.

The Minecraft mappings channel is `official` for `1.20.1`.

The dependency is `net.minecraftforge:forge:1.20.1-47.4.0`.

The workflow runs `gradle build --stacktrace`.

The built JAR is uploaded as a workflow artifact.

---

## SOURCE-OF-TRUTH MODEL

The workflow contains the source-generation steps for the mod project.

Generated Java and resource files are created during the workflow.

Changes to generated code must be made in the workflow or its generator inputs.

Editing only an ephemeral generated file is not a durable repository change.

Keep heredoc boundaries intact when modifying generated source.

Keep shell quoting safe for Java, JSON, and resource text.

Run the workflow after changing generator content.

Inspect the generated artifact rather than assuming generation succeeded.

Use the build logs to diagnose compilation and resource errors.

Commit source-generation changes to the intended branch.

---

## INSTALLATION OVERVIEW

Install a compatible Minecraft Java Edition installation.

Use Minecraft `1.20.1`.

Install Minecraft Forge `47.4.0` for that game version.

Use a Java 17 runtime.

Download the mod JAR from a successful GitHub Actions artifact or published release.

Place the JAR in the `mods` directory for the Forge profile.

Launch the Forge profile.

Check the loading screen and latest log for mod-loading errors.

Do not mix JARs built for different Minecraft versions.

Back up important worlds before testing experimental builds.

---

## FIRST-TIME PLAY

Create a test world before using the mod in a long-running survival world.

Use Creative mode for initial entity and item inspection.

Find the Monster Villager Spawn Egg in the Spawn Eggs tab.

Spawn the entity in a safe, open test area.

Observe its untamed behavior before attempting companion interactions.

Inspect the Cursed Command Block item tooltip.

Use the documented right-click interaction on the Monster Villager.

After taming, test the companion panel with the G key.

Try each behavior mode separately.

Record unexpected behavior with the game version and latest log.

---

## KEYBINDINGS

`G` opens the Monster Villager command panel.

`Z` is registered as the downward flight control.

The panel command field supports Enter to execute.

The command history supports the up arrow.

The command history supports the down arrow.

Mouse wheel scrolling is used in the target list.

Buttons are used for mode, target, dialogue, and emote actions.

Key conflicts can be changed through Minecraft Controls.

Controls may be affected by the active keyboard layout.

Check the Controls menu if a key does not respond.

---

## TROUBLESHOOTING: MOD NOT LOADING

Confirm the game version is Minecraft `1.20.1`.

Confirm the installed loader is Forge, not Fabric or NeoForge.

Confirm the Forge version is compatible with `47.4.0`.

Confirm the runtime is Java 17.

Remove duplicate or older Monster Villager JARs from the mods folder.

Check that the JAR is not an incomplete download.

Read the first relevant `Caused by` block in the latest log.

Do not assume the last line of a crash report is the root cause.

Test with only Forge and this mod to isolate dependency conflicts.

Attach the complete latest log when reporting a reproducible failure.

---

## TROUBLESHOOTING: ENTITY OR ITEM MISSING

Confirm the mod appears in the Forge Mods screen.

Confirm the correct JAR is installed.

Search the creative inventory for Monster Villager Spawn Egg.

Search Tools and Utilities for Cursed Command Block.

Check whether another mod changes creative tab contents.

Use the exact registry IDs when testing commands.

The entity registry ID is `monstervillager:monster_villager`.

The spawn egg registry ID is `monstervillager:monster_villager_spawn_egg`.

The item registry ID is `monstervillager:cursed_command_block`.

Check the latest log for registry or resource-loading errors.

---

## TROUBLESHOOTING: PANEL

Press G while the player is in a world.

Check the Controls menu for a key conflict.

Confirm the selected entity is owned by the player.

Check that the entity is still loaded and in the same level.

Look for network-channel errors in the latest log.

Try opening the panel again after reconnecting.

Test in a local singleplayer world to isolate server configuration.

On a dedicated server, verify the server has the same mod build.

Do not assume a client-only installation is sufficient for gameplay features.

Report the exact action and whether the server accepted it.

---

## TROUBLESHOOTING: PERFORMANCE

Test with a small number of active Stalkers first.

Reduce render distance if the device is GPU-limited.

Close unnecessary applications before launching Minecraft.

Watch for thermal throttling on mobile or low-power hardware.

Do not use shaders as a baseline compatibility test.

Keep entity counts and target groups bounded.

Capture a profiler trace before attributing lag to a specific method.

Distinguish client FPS drops from server tick lag.

Check whether the issue occurs only during cinematic camera sequences.

Provide hardware, Java runtime, and mod list when reporting performance issues.

---

## MULTIPLAYER NOTES

Install the same compatible mod build on the client and server.

The network channel currently uses protocol version `4`.

Ownership is represented using UUIDs.

Companion commands are sent to the server.

Entity state is synchronized for tracking clients.

Test owner and non-owner interactions separately.

Test target selection with more than one connected player.

Test chunk unload and reload while a companion is following.

Test player disconnect and reconnect behavior.

Never assume a singleplayer test proves dedicated-server correctness.

---

## SECURITY AND EXPLOIT RESISTANCE

Treat every client packet as untrusted input.

Validate that the sender owns the companion before applying owner commands.

Validate target IDs against the sender's current server level.

Reject stale, removed, or cross-dimension entity references.

Bound list sizes and command payload lengths.

Do not let client-provided coordinates trigger arbitrary world edits.

Keep destructive actions behind explicit server-side checks.

Use server-side permissions for administrative behavior.

Do not expose command execution to unauthorized players.

Review network handlers whenever new actions are added.

---

## ACCESSIBILITY AND READABILITY

Keep important attack phases visually distinguishable.

Do not communicate critical state through color alone.

Keep UI button labels short and descriptive.

Preserve keyboard navigation where practical.

Make confirmation steps explicit for destructive actions.

Use sound as reinforcement rather than the only signal.

Consider reduced camera shake as a future accessibility option.

Consider configurable horror intensity as a future accessibility option.

Keep dialogue readable at common GUI scales.

Test the interface at multiple screen resolutions.

---

## CONFIGURATION AND CUSTOMIZATION

The current workflow generates a fixed set of core mod resources.

Future configuration options should have safe defaults.

Potential options include cinematic camera intensity.

Potential options include companion follow distance.

Potential options include horror sound volume.

Potential options include particle density.

Potential options include target-selection limits.

Potential options include whether camera shake is enabled.

Configuration should be validated on load.

Document defaults and server/client ownership for every setting.

---

## ROADMAP: CREATURE SYSTEMS

Expand creature archetypes while preserving clear gameplay roles.

Explore additional Stalker encounter variants.

Add more readable telegraphs for high-impact attacks.

Introduce optional encounter difficulty settings.

Improve companion personality and context-sensitive dialogue.

Add more distinct companion emotes.

Explore rare encounter events without guaranteeing them.

Keep new AI bounded and server-authoritative.

Measure pathfinding cost with multiple active entities.

Ship only after both singleplayer and dedicated-server tests.

---

## ROADMAP: HORROR ATMOSPHERE

Explore optional ambient sound layers.

Explore environmental storytelling around hostile encounters.

Add configurable camera effects.

Add accessibility controls for intense visual effects.

Introduce more varied particle patterns.

Use authored sound cues for unique creature states.

Keep horror effects deterministic where gameplay clarity matters.

Ensure effects do not obscure combat information.

Test atmosphere changes in both bright and dark environments.

Make every major effect configurable where practical.

---

## ROADMAP: COMPANION SYSTEM

Expand companion command feedback.

Improve command panel navigation.

Add clearer status indicators for follow, stay, and guard modes.

Improve owner recovery when the companion is far away.

Add safeguards for dimension transitions.

Improve target selection feedback.

Add optional per-player companion settings.

Persist only the minimum required companion state.

Test edge cases such as owner death and reconnect.

Keep the companion useful without trivializing survival.

---

## ROADMAP: MULTIPLAYER

Expand dedicated-server regression tests.

Test simultaneous command requests from multiple players.

Improve target ownership and conflict handling.

Test chunk tickets under server load.

Test companion behavior across dimension changes.

Test reconnect recovery and stale entity references.

Add clearer server-side feedback for rejected actions.

Measure packet frequency during flight controls.

Keep server tick work bounded as player counts rise.

Document server installation and update procedures.

---

## ROADMAP: CONTENT COLLECTION

This repository is intended to be a growing horror-mod workspace.

Monster Villager is the current featured mod on `main`.

Future projects can introduce separate creatures and mechanics.

Future projects can explore cursed structures and exploration content.

Future projects can explore survival challenges and boss encounters.

Each future mod should have its own clear version and compatibility notes.

Do not treat roadmap concepts as shipped features.

Separate experimental branches from stable default-branch content.

Give every released project a dedicated overview and installation guide.

Keep the repository's collection identity coherent through shared quality standards.

---

## CONTRIBUTING

Start by checking the current default branch and open pull requests.

Confirm the Minecraft, Forge, and Java versions before changing APIs.

Read the source-generation workflow before editing generated Java.

Keep changes focused and explain the gameplay reason.

Prefer small, reviewable commits.

Do not commit generated build output unless explicitly required.

Do not add dependencies without a clear need.

Keep client-only code isolated from common and server code.

Validate packet inputs and ownership checks.

Run the GitHub Actions build before proposing a merge.

---

## BUG REPORT TEMPLATE

Include the Minecraft version.

Include the Forge version.

Include the mod version and JAR filename.

Include the Java runtime version.

Include whether the issue is singleplayer or multiplayer.

Include the exact steps required to reproduce the issue.

Include expected behavior.

Include actual behavior.

Attach the complete latest log or crash report.

Remove private server addresses and personal information before posting.

---

## DEVELOPMENT CHECKLIST

Confirm the target branch before editing.

Inspect the current source generator.

Check registry names and resource paths.

Check server/client distribution boundaries.

Check network message validation.

Check entity lifecycle and persistence.

Check chunk loading and cleanup.

Check performance under multiple entities.

Run the automated build.

Review the resulting artifact and workflow logs.

---

## RELEASE CHECKLIST

Confirm the intended commit is on the release branch.

Confirm the workflow completed successfully.

Confirm the artifact exists.

Confirm the artifact contains the expected JAR.

Confirm the mod metadata reports the intended version.

Confirm the Minecraft and Forge compatibility range.

Test the JAR in a clean client profile.

Test the JAR on a dedicated server.

Publish known limitations and migration notes.

Keep a backup of the previous release artifact.

---

## PROJECT PRINCIPLES

Do not claim a feature is complete until it exists in the target branch.

Do not claim runtime validation when only compilation was performed.

Prefer reproducible builds over manual, undocumented edits.

Prefer explicit state transitions over hidden side effects.

Prefer server authority for gameplay-critical operations.

Prefer bounded collections and predictable per-tick work.

Prefer readable animation timing over arbitrary transform jumps.

Prefer clear failure messages over silent error handling.

Prefer compatibility notes backed by actual build configuration.

Prefer honest roadmaps over inflated feature lists.

---

## KNOWN SCOPE BOUNDARIES

The current default branch targets Minecraft `1.20.1`.

The current default branch is configured for Forge `47.4.0`.

The generated project uses Java `17`.

The repository workflow is the source-generation entry point.

Some visual behavior requires in-game validation beyond compilation.

Network behavior should be validated on a dedicated server.

Third-party mod compatibility is not guaranteed by the build alone.

Shaders and performance vary by hardware and renderer.

Experimental work on another branch is not automatically in the release.

Read the current workflow and release notes before installing.

---

## CREDITS

Repository creator: **Iustin**.

Project identity: Iustin's Horror Mods.

Featured mod: Monster Villager.

Core platform: Minecraft Java Edition.

Mod loader: Minecraft Forge.

Build automation: GitHub Actions.

Generated project build: Gradle.

Please credit the repository when sharing modified builds.

Respect the licenses and terms of any third-party assets you add.

Do not redistribute assets unless you have the right to do so.

---

## FINAL WORD

Keep your lantern close.

Do not trust every villager.

Do not assume the village is quiet.

Listen before you open the door.

Watch the tree line.

Keep your companion close.

Some encounters are better left undiscovered.

Thank you for exploring this project.

Created by Iustin.

Welcome to Iustin's Horror Mods.

---

## 🧩 Feature map

| System | Current status on `main` |
|---|---|
| Monster Villager entity | Implemented in generated source |
| Spawn egg | Registered |
| Taming / ownership state | Implemented |
| Companion modes | Follow, Stay, Guard |
| Command panel | Implemented |
| Target selection | Implemented in panel |
| Dialogue and emotes | Implemented in panel |
| Guardian form state | Implemented |
| Cinematic choreography | Implemented |
| Devour sequence phases | Implemented |
| Cursed Command Block item | Registered |
| Cursed Command Block recipe | Generated |
| Custom entity textures | Generated by CI |
| Custom damage type | Generated |
| Cursed Dungeon structure | Not included in this `main` snapshot |

## 🛠️ Quick technical reference

```text
Repository: Iustin-dev2014/Iustin-s-Horror-Mods
Mod name: Monster Villager
Mod ID: monstervillager
Version: 4.0.0
Minecraft: 1.20.1
Forge: 47.4.0
Java: 17
Gradle: 8.8
Build workflow: .github/workflows/main.yml
```

## 🕯️ Stay in the loop

- Browse the [source repository](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods).
- Check [GitHub Actions](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/actions) for build status and artifacts.
- Review open [pull requests](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/pulls) for work in progress.
- Review [issues](https://github.com/Iustin-dev2014/Iustin-s-Horror-Mods/issues) for known bugs and proposals.

<div align="center">

![Animated footer](https://readme-typing-svg.demolab.com?font=Share+Tech+Mono&size=18&duration=2200&pause=800&color=E60045&center=true&vCenter=true&width=650&lines=THE+VILLAGE+IS+NOT+SAFE;KEEP+WATCHING;CREATED+BY+IUSTIN)

**☠️ IUSTIN'S HORROR MODS — ENTER IF YOU DARE. ☠️**

![Footer](https://capsule-render.vercel.app/api?type=waving&color=0:16001F,50:7A0019,100:140014&height=120&section=footer)

</div>
