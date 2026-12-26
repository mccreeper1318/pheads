# PHeads

PHeads is a lightweight Paper plugin that adds configurable head drops for supported mobs. Mobs with native Minecraft head items keep those real items, while supported mobs without native heads use custom-textured player heads. Optional player head drops are also supported and are disabled by default.

PHeads only rolls its configured head drops when the killed mob or player is credited to a player killer. Environmental deaths, mob kills, and other deaths without a player killer do not trigger PHeads drops.

## Requirements

- Paper 26.4 or newer (Beta 1 targets Paper 26.4.1 build 90-beta; live verification focuses on 26.4.1). Use 0.1.1 for Paper 26.3.
- Java 25

## Installation

1. Download the latest `pheads-<version>.jar` from the GitHub Releases page.
2. Place the JAR in your server's `plugins` folder.
3. Start or restart the server once to generate `plugins/PHeads/config.yml`.
4. Edit the drop chances as needed.
5. Run `/pheads reload` to apply configuration changes, or restart the server.

## Configuration

Drop chances are percentages from `0.0` to `100.0`.

```yaml
heads:
  creeper: 2.5
  zombie: 2.5
  skeleton: 2.5
  wither-skeleton: 2.5
  piglin: 2.5
  ender-dragon: 100.0
  pig: 2.5
  cow: 2.5
  mooshroom: 2.5
  sheep: 2.5
  chicken: 2.5
  rabbit: 2.5
  horse: 2.5
  donkey: 2.5
  mule: 2.5
  goat: 2.5
  llama: 2.5
  camel: 2.5
  cat: 2.5
  wolf: 2.5
  fox: 2.5
  bee: 2.5
  turtle: 2.5
  frog: 2.5
  axolotl: 2.5
  sniffer: 2.5
  allay: 2.5
  armadillo: 2.5
  bat: 2.5
  cod: 2.5
  dolphin: 2.5
  glow-squid: 2.5
  iron-golem: 2.5
  ocelot: 2.5
  panda: 2.5
  parrot: 2.5
  polar-bear: 2.5
  pufferfish: 2.5
  salmon: 2.5
  skeleton-horse: 2.5
  snow-golem: 2.5
  squid: 2.5
  strider: 2.5
  tadpole: 2.5
  trader-llama: 2.5
  tropical-fish: 2.5
  villager: 2.5
  wandering-trader: 2.5
  zombie-horse: 2.5
  blaze: 2.5
  bogged: 2.5
  breeze: 2.5
  cave-spider: 2.5
  drowned: 2.5
  elder-guardian: 2.5
  enderman: 2.5
  endermite: 2.5
  evoker: 2.5
  ghast: 2.5
  guardian: 2.5
  hoglin: 2.5
  husk: 2.5
  illusioner: 2.5
  magma-cube: 2.5
  phantom: 2.5
  piglin-brute: 2.5
  pillager: 2.5
  ravager: 2.5
  shulker: 2.5
  silverfish: 2.5
  slime: 2.5
  spider: 2.5
  stray: 2.5
  vex: 2.5
  vindicator: 2.5
  warden: 2.5
  witch: 2.5
  wither: 2.5
  zoglin: 2.5
  zombie-villager: 2.5
  zombified-piglin: 2.5
  creaking: 2.5
  happy-ghast: 2.5
  copper-golem: 2.5
  nautilus: 2.5
  zombie-nautilus: 2.5
  camel-husk: 2.5
  parched: 2.5
  sulfur-cube: 2.5
  frostbite: 2.5

player-heads:
  enabled: false
  drop-chance-percent: 100.0
```

### Prize Heads

Prize Heads are ultra-rare trophy versions of supported mob heads. Their roll happens before the normal PHeads roll; when a Prize Head succeeds, that kill does not also roll a normal PHeads head.

Each mob has its own Prize Head chance under `prize-heads.chances`. New 0.1.1 configs default to `0.10%` per mob. Existing configs without a `prize-heads` section remain valid and keep Prize Heads disabled until the section is added.

```yaml
prize-heads:
  chances:
    creeper: 0.10
    pig: 0.10
    # The generated config includes every supported mob.
  particles:
    enabled: true
    type: END_ROD
    count: 20
```

Prize Heads use a gold trophy name, rarity lore, an item glint override, and persistent `pheads:special_head`, `pheads:mob`, and `pheads:tier` metadata. Minecraft's skull renderer may not display the enchantment glint even with the correct item metadata ([MC-69683](https://bugs.mojang.com/browse/MC-69683)). Dropped Prize Head items have a glowing outline as a visual fallback. Eligible natural Prize Head drops produce a one-time configured particle burst after their item spawn succeeds, with forced delivery to improve visibility. Cancelled deaths, cancelled or removed item spawns, and items replaced before confirmation do not trigger it. Giving or tossing a trophy does not trigger the death burst, and placed heads do not continuously emit particles. Prize Heads do not grant gameplay powers.

When a Prize Head is placed in 0.1.2 or later, its original item data is stored on the final skull block entity after Paper commits the placement. A same-tick eligible break can use the pending placement data without creating an extra drop. Breaking the skull normally restores its name, lore, glint override, original texture, and trophy identity into the existing drop. The saved data lives with the block across chunk unloading and server restarts. Heads that already lost their identity before this update cannot be recovered automatically. Explosion drops and other removal paths without an identifiable per-block drop may still lose trophy metadata; the plugin does not create extra items or override vanilla drop rules.

PHeads adds configured drops without removing or replacing vanilla drops.

Existing configuration files from 0.1.1 and earlier remain valid in 0.1.2. If a newly added mob key is absent from an older configuration, PHeads uses a `2.5%` drop chance for that mob until the key is added to `config.yml`.

## Commands

`/ph` is the short alias for `/pheads`.

| Command | Description | Permission |
| --- | --- | --- |
| `/pheads reload` | Reloads `config.yml` without restarting the server. | `pheads.reload` |
| `/ph give <mob-head>` | Gives the executing player one normal supported mob head. | `pheads.give` |
| `/ph give trophy <mob-head>` | Gives the executing player one Prize/Trophy Head. | `pheads.give` |

Both command permissions default to server operators. Supported mob-head names are available through tab completion, including after `/ph give trophy`.

## Supported heads

### Native Minecraft heads

| Entity | Dropped item |
| --- | --- |
| Creeper | Creeper Head |
| Zombie | Zombie Head |
| Skeleton | Skeleton Skull |
| Wither Skeleton | Wither Skeleton Skull |
| Piglin | Piglin Head |
| Ender Dragon | Dragon Head |
| Player | Player Head, when enabled |

### Custom-textured mob heads

The following 84 mobs drop a `PLAYER_HEAD` with a fixed Minecraft texture reference and a mob-specific display name:

- Pig
- Cow
- Mooshroom
- Sheep
- Chicken
- Rabbit
- Horse
- Donkey
- Mule
- Goat
- Llama
- Camel
- Cat
- Wolf
- Fox
- Bee
- Turtle
- Frog
- Axolotl
- Sniffer
- Allay
- Armadillo
- Bat
- Cod
- Dolphin
- Glow Squid
- Iron Golem
- Ocelot
- Panda
- Parrot
- Polar Bear
- Pufferfish
- Salmon
- Skeleton Horse
- Snow Golem
- Squid
- Strider
- Tadpole
- Trader Llama
- Tropical Fish
- Villager
- Wandering Trader
- Zombie Horse
- Blaze
- Bogged
- Breeze
- Cave Spider
- Drowned
- Elder Guardian
- Enderman
- Endermite
- Evoker
- Ghast
- Guardian
- Hoglin
- Husk
- Illusioner
- Magma Cube
- Phantom
- Piglin Brute
- Pillager
- Ravager
- Shulker
- Silverfish
- Slime
- Spider
- Stray
- Vex
- Vindicator
- Warden
- Witch
- Wither
- Zoglin
- Zombie Villager
- Zombified Piglin
- Creaking
- Happy Ghast
- Copper Golem
- Nautilus
- Zombie Nautilus
- Camel Husk
- Parched
- Sulfur Cube
- Frostbite

The plugin does not call an external head API to create these items. It stores fixed profile/texture references that Minecraft resolves through `textures.minecraft.net`.

The original custom mob-head profile data is adapted from Vanilla Tweaks' **More Mob Heads** data pack under the Vanilla Tweaks project terms. Newer Paper 26.3 mob texture references are sourced from the MIT-licensed Teak's Tweaks More Mob Heads implementation. The Paper 26.4 Frostbite texture reference is sourced from MC-datapack/Timo (BSD 3-Clause). Attribution is in [`credits.txt`](credits.txt), and the exact texture hash, source path, and pinned source blob for every custom head are documented in [`docs/HEAD_TEXTURE_SOURCES.md`](docs/HEAD_TEXTURE_SOURCES.md).

Natural drops use the killed mob's matching persistent variant when the pinned texture source provides one. Variant-aware mobs currently include sheep, cats, wolves, frogs, axolotls, rabbits, horses, llamas and trader llamas, parrots, pandas, foxes, mooshrooms, cows, pigs, chickens, villagers, zombie villagers, goats, Copper Golems, and Zombie Nautiluses.

Only known vanilla registry variants select sourced appearances; custom or unknown registry variants fall back to the canonical head. Variant selection intentionally ignores temporary states such as wolf anger, bee nectar/anger, strider cold state, and Vex charging. Cow, pig, and chicken natural drops distinguish cold, temperate, and warm appearances. Copper Golems distinguish visible weathering but not behavioral state. Salmon size, Snow Golem derp state, Bogged shearing, goat horn presence, Shulker colors, Tropical Fish combinations, villager biome types, and horse markings remain intentionally unsupported because the pinned source does not provide complete distinct head sets for them. Sulfur Cube archetypes, including Cold (Blue Ice absorbed), intentionally share one canonical sourced head: absorbed blocks are reversible equipment states, not separate mob appearances with pinned head textures. Name-driven Easter eggs such as `jeb_` sheep and Toast rabbits are not treated as normal entity variants.

The operator command `/ph give <mob-head>` continues to give the canonical/default appearance for that mob.

Player heads use the killed player's profile so the dropped head keeps that player's skin.

## Building from source

The project uses Java 25 and the included Gradle 9.9.4 wrapper.

Until MockBukkit publishes a compatible 26.4 artifact, builds use its upstream 26.4 source at a pinned revision targeting 26.4.1. Pass the exact beta API version as a Gradle project property so both pHeads and the included MockBukkit build compile against the same API. Before the first build, run these commands from the project root (Git and Java 25 required):

```bash
git clone https://github.com/MockBukkit/MockBukkit.git test-dependencies/mockbukkit
git -C test-dependencies/mockbukkit checkout --detach cb6613273063bbcde78e5773d5d897b03bf79031
```

CI checks out the same revision automatically. MockBukkit is test-only and is not bundled in the plugin JAR. The source checkout will be replaced with the published 26.4 dependency once available; the stable release will pin a stable Paper API build.

Linux/macOS:

```bash
./gradlew clean build -Ppaper.api.full-version=26.4.1.build.90-beta
```

Windows:

```bat
gradlew.bat clean build -Ppaper.api.full-version=26.4.1.build.90-beta
```

The plugin JAR is created in `build/libs/`.

## Development workflow

- `dev` is the working branch and the repository default branch.
- `main` is reserved for stable releases.
- Stable merges into `main` are performed manually by the repository owner.
