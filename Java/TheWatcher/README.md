# The Watcher

> Part of **Iustin's Minecraft Nexus** — an independent hub for Minecraft Java mods, Bedrock add-ons, and original projects across many genres.

The Watcher is an independent Minecraft Java Edition horror mod project. It is one project within the wider Nexus ecosystem; its genre does not define the scope of the repository.

## Platform

| Component | Version |
|---|---|
| Minecraft | Java Edition 1.20.1 |
| Forge | 47.4.0 |
| Java | 17 |
| ForgeGradle | 6.0.16 (bounded by [6.0.16, 6.2)) |
| Gradle | 8.8 |

## Build

Install a 64-bit JDK 17 and Gradle 8.8, then run from this directory:

~~~bash
gradle --no-daemon --console=plain clean test check build runGameTestServer --stacktrace
~~~

The distributable JAR is written to `build/libs/`.

## OP4 Recovery Review

On a server with The Watcher installed, an operator with permission level 4 can run:

```text
/watcher recovery
```

This opens the paginated, clickable in-game recovery review. It lists mod-owned block mutations and temporary GameMode records. Depending on the record state, the operator can safely undo an active mutation, restore an original value after an explicit conflict decision, or preserve an external change. Actions are revalidated server-side; opening the review never changes the world or a player's GameMode.

See [Phase 4 — World and GameMode Ownership](docs/PHASE_4_WORLD_OWNERSHIP.md) for the full action matrix and safety rules.

## Project status

This branch contains the independent Forge workspace and the staged implementation currently documented in the roadmap. The implementation status and verified checks are tracked in the project documentation. Do not treat a successful automated build as proof of manual multiplayer or live-server validation.

## Design documents

- [Game Design Document](docs/GDD.md)
- [Technical Design](docs/TECHNICAL_DESIGN.md)
- [Implementation roadmap](docs/IMPLEMENTATION_ROADMAP.md)
