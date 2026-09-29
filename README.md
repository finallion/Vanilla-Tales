# VanillaTales

An Architectury multi-mod repository for Minecraft 1.21.1 (Fabric + NeoForge, Java 21, Yarn mappings).
Nine independent mods share one build; each produces its own Fabric jar and its own NeoForge jar.
On Fabric every mod needs Fabric API. Eight mods are server-side only; Wayfarer's Landmarks has an optional
client overlay. Texts are in English and German. License: GPL-3.0-only (see `LICENSE`).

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

## Build commands

```
gradlew build                          # all nine mods, 18 jars
gradlew build -Pmods=<id>[,<id>...]    # only the listed mods, e.g. -Pmods=sherd_stories,bonded_pairs
gradlew :<id>:fabric:runClient         # dev client for one mod on Fabric
gradlew :<id>:neoforge:runClient       # dev client for one mod on NeoForge
```

Jars land in `<id>/fabric/build/libs` and `<id>/neoforge/build/libs`.
