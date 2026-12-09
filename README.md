# VanillaTales

An Architectury multi-mod repository for Minecraft 26.1.2 (Fabric + NeoForge, Java 25, Mojang names, no mappings layer).
Fifteen independent mods share one build; each produces its own Fabric jar and its own NeoForge jar.
On Fabric every mod needs Fabric API. All mods are server-side only except Wayfarer's Landmarks, which has an
optional client overlay. Texts are in English and German. License: GPL-3.0-only (see `LICENSE`).

| Mod ID | Name | Description |
| --- | --- | --- |
| `zombie_sieges` | Zombie Sieges | Turns the vanilla zombie siege into a visible village event. |
| `sherd_stories` | Sherd Stories | Decorated pots tell a story from their sherds and where they were found. |
| `ghost_crews` | Ghost Crews | Every shipwreck has a name and a drowned crew that guards it. |
| `illager_scouts` | Illager Scouts | A lone scout watches the village before a pillager patrol arrives. |
| `occupied_villages` | Occupied Villages | Some villages are held by an illager garrison until you free them. |
| `bonded_pairs` | Bonded Pairs | Some mobs spawn as a bonded pair that fights and falls together. |
| `golem_patrol` | Golem Patrol | Iron golems walk rounds, keep night watch and answer the village bell. |
| `raid_aftermath` | Raid Aftermath | Villagers repair the damage a raid left behind. |
| `wayfarers_landmarks` | Wayfarer's Landmarks | Shows a title with hint icons when a player enters a structure. |
| `tomb_curses` | Tomb Curses | Loot the hidden chests of a desert temple and a mummy rises to hunt you. |
| `pacified_outposts` | Pacified Outposts | Raise your banner on a pillager outpost and beat its defenders, then it stays quiet until the illagers take it back. |
| `hermit_huts` | Hermit Huts | Small huts far from any village, each home to a master villager with a name. |
| `villager_pockets` | Villager Pockets | Sneak and right-click a villager to see what it carries. |
| `creature_catalogue` | Creature Catalogue | Advancements for catching, taming and bucketing every animal variant. |
| `new_tenants` | New Tenants | Vanilla structures get named tenants with a small story, hostile or friendly. |

## Versions

| Branch | Minecraft | Loaders | Java |
| --- | --- | --- | --- |
| `1.20.1` | 1.20.1 | Fabric, Forge | 17 |
| `1.21.1` | 1.21.1 | Fabric, NeoForge | 21 |
| `1.21.8` | 1.21.8 | Fabric, NeoForge | 21 |
| `1.21.11` | 1.21.11 | Fabric, NeoForge | 21 |
| `26.1` | 26.1.2 | Fabric, NeoForge | 25 |
| `26.2` | 26.2 | Fabric, NeoForge | 25 |
| `26.3` | 26.3 | Fabric, NeoForge | 25 |

## Build commands

```
gradlew build                          # all mods, 30 jars
gradlew build -Pmods=<id>[,<id>...]    # only the listed mods, e.g. -Pmods=sherd_stories,bonded_pairs
gradlew :<id>:fabric:runClient         # dev client for one mod on Fabric
gradlew :<id>:neoforge:runClient       # dev client for one mod on NeoForge
```

Jars land in `<id>/fabric/build/libs` and `<id>/neoforge/build/libs`.
