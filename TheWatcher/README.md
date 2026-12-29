# The Watcher

Standalone Minecraft horror mod project.

| Component | Version |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| Java | 17 |
| ForgeGradle | 6.0.16 (bounded by `[6.0.16,6.2)`) |
| Gradle | 8.8 |

## Build

Install a 64-bit JDK 17 and Gradle 8.8, then run from this directory:

```bash
gradle clean test check build
```

The distributable JAR is written to `build/libs/`.

## Project status

This branch establishes the independent Forge workspace, mod entrypoint, initial entity registration/rendering, server configuration, foundational domain types, and test/CI infrastructure. The complete gameplay systems are being implemented in staged vertical slices; this scaffold is not a feature-complete release.

## Design documents

- [Game Design Document](docs/GDD.md)
- [Technical Design](docs/TECHNICAL_DESIGN.md)
- [Implementation roadmap](docs/IMPLEMENTATION_ROADMAP.md)
