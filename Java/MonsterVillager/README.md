# Monster Villager

Standalone source project for Minecraft 1.20.1, Minecraft Forge 47.4.0, Java 17 and Gradle 8.8.

## Build

Run from this directory:

```bash
gradle build
```

Regenerate resource textures and Field Manual artwork with:

```bash
python3 tools/generate_textures.py
python3 -m pip install -r tools/requirements.txt
python3 tools/generate_field_manual.py
gradle build
```

The Python generators are reproducible and safe to rerun. The Field Manual generator also updates item registration and writes the manual's client classes/resources.

## Layout

- `src/main/java/` — common and client Java implementation.
- `src/main/resources/` — Forge metadata, models, language files, recipes, advancements, damage types and textures.
- `tools/` — resource generators.
- `build.gradle`, `settings.gradle`, `gradle.properties` — Gradle project configuration.

## Compatibility

- Minecraft 1.20.1
- Forge 47.4.0
- Java 17
- Gradle 8.8

The removed Cursed Structure/world-generation feature is not included.
