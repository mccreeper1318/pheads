# Changelog

## 0.1.2

### Added

- Added configurable normal and Prize Heads for Frostbite with pinned texture provenance.

### Changed

- Updated Gradle wrapper from 9.8.2 to 9.9.4.
- Updated MockBukkit for Paper 26.3 from 4.118.0 to 4.130.0.
- Updated the Paper API target to 26.4.1 build 90-beta; retained the 26.4 minimum API declaration.
- Updated the pinned upstream MockBukkit 26.4 source build and aligned production/test compilation on the exact beta API.
- Adopted typed Prize Head metadata keys without changing saved item or block data.
- Hardened registry-backed mob variant matching against custom namespaces.
- Audited the Cold Sulfur Cube archetype and retained the canonical Sulfur Cube head for all absorbed-block states.

### Fixed

- Improved Prize Head drop particle visibility and skipped effects for cancelled or removed drops.
- Added a glowing dropped-item outline for Prize Heads where vanilla skull glint is not rendered.
- Preserved Prize Head name, lore, glint, texture and identity across normal placement and breaking, including Paper’s deferred skull block-entity commit and same-tick legitimate drops.
- Waited for successful natural Prize Head item spawns before emitting particles, skipping cancelled, removed or replaced spawns.

## 0.1.1

### Added

- Added configurable Prize Heads with prize-first rolls, glint, lore, metadata, and particle bursts.
- Added `/ph give trophy <mob-head>` for Prize Heads.
- Added heads for eight newer Paper 26.3 mobs.
- Added Copper Golem weathering and Zombie Nautilus variant heads.
- Added cold, temperate, and warm Cow, Pig, and Chicken heads.

### Changed

- Updated Gradle wrapper to 9.8.2.
- Added pinned Teak's Tweaks texture provenance.
- Documented unsupported persistent variants where no distinct sourced heads are available.

## 0.1.0

### Added

- Added Paper 26.3 API compatibility regression coverage for skull/player profiles, damage-source attribution, and keyed mob variants.

### Changed

- Advanced the development line from 0.0.3 to 0.1.0 for the Paper 26.3 update and upcoming feature work.
- Updated the Paper API target from 26.2 stable to 26.3 beta and declared Paper API version 26.3.
- Updated the pinned Paper 26.3 beta API from build 135 to build 159.
- Updated the pinned Paper 26.3 API from beta build 159 to stable build 178.
- Audited Paper 26.3 mob and persistent-variant coverage; deferred new head and variant support to 0.1.1 pending pinned texture provenance.
- Release workflow now explicitly marks `alpha`, `beta`, and `rc` tags such as `0.1.0-beta.1` as GitHub prereleases and prevents them from becoming the latest stable release.

## 0.0.3

### Added

- Added configurable custom-textured heads for 55 additional mobs across passive, aquatic, utility, neutral, and hostile mob types.
- Added pinned Vanilla Tweaks texture provenance for every new 0.0.3 mob head.
- Added variant-aware head textures for supported persistent mob variants, including colors, breeds/types, professions, panda genes, and screaming goats.

### Changed

- Existing configurations remain valid; newly added 0.0.3 head chances default to 2.5% when omitted.
- Natural mob-head drops now match the killed mob's supported persistent variant while `/ph give <mob-head>` continues giving the canonical head.

## 0.0.2

### Added

- Added configurable custom-textured heads for pigs, cows, mooshrooms, sheep, chickens, rabbits, horses, donkeys, mules, goats, llamas, camels, cats, wolves, foxes, bees, turtles, frogs, axolotls, and sniffers.
- Added per-head texture provenance documentation and required Vanilla Tweaks attribution.
- Added the `/ph` command alias and `/ph give <mob-head>` for operators to give themselves any supported mob head.

### Changed

- Existing 0.0.1 configurations remain valid; newly added mob head chances default to 2.5% when omitted.
- Custom mob-head profile references are sourced from Vanilla Tweaks More Mob Heads with each source file pinned to an exact snapshot blob.
- Release builds now embed the full stable or prerelease tag in `plugin.yml`, so Paper reports alpha, beta, RC, and stable versions correctly.

### Fixed

- Head-drop handling now ignores already-cancelled death events to avoid modifying drops another plugin has cancelled.
- Explicit null or blank values for newly added 0.0.2 head chances are rejected instead of silently using the 2.5% compatibility default.
- `/ph give <mob-head>` now reports a failure when a full-inventory fallback item spawn is blocked instead of claiming the head was given.

## 0.0.1

### Added

- Initial Paper 26.2 and Java 25 plugin foundation.
- Configurable drop chances for supported vanilla mob heads.
- Optional player-head drops, disabled by default.
- `/pheads reload` for reloading configuration without restarting the server.
- Gradle 9.7.1 wrapper for consistent local and CI builds.
- Dependabot updates for Gradle and GitHub Actions, excluding the Paper API.
- Push and pull-request test/build CI for all branches.
- Release automation for JAR and SHA-256 artifacts.
- Initial configuration and forward-facing README documentation.

### Changed

- Head-drop rolls now only occur when the killed mob or player is credited to a player killer.
- CI and release builds now use the checked-in Gradle wrapper.
- Updated JUnit to 6.1.3 and `actions/checkout` to v7 through Dependabot.

### Fixed

- Prerelease tags now validate against the base project version and attach correctly named JAR and SHA-256 artifacts.
- Invalid configuration reloads now fail validation without replacing the last-known-good active settings.
- Player-caused bed and respawn-anchor explosion deaths now qualify for configured head drops when Paper does not expose a player killer directly.
- Release lineage is now enforced: stable tags must be reachable from `main`, while alpha, beta, and release-candidate tags must be reachable from `dev`.
