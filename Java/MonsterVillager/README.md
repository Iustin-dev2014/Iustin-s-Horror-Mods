# Monster Villager

Standalone source project for Minecraft 1.20.1, Minecraft Forge 47.4.0, Java 17 and Gradle 8.8.

## Prerequisites

- JDK 17
- Gradle 8.8
- Python 3
- Pillow (for the Field Manual artwork generator)

## Build

Run from this directory:

```bash
python3 tools/generate_textures.py
python3 -m pip install -r tools/requirements.txt
python3 tools/generate_field_manual.py
gradle build
```

The texture generator uses only the Python standard library. The Field Manual generator uses Pillow and is idempotent: it writes the manual item classes and generated PNG artwork and safely preserves the existing Monster Villager registrations.

## Layout

- `src/main/java/` — common and client Java implementation.
- `src/main/resources/` — Forge metadata, models, language files, recipes, advancements, damage types and generated textures.
- `tools/` — reproducible resource and Field Manual generators.
- `build.gradle`, `settings.gradle`, `gradle.properties` — Gradle project configuration.

## Compatibility

- Minecraft 1.20.1
- Forge 47.4.0
- Java 17
- Gradle 8.8

The removed Cursed Structure/world-generation feature is not included.
