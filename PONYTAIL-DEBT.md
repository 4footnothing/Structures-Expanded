# Shortcut debt ledger

Every deliberate shortcut in the code carries a `// shortcut: <limit>, <when to revisit>` comment. This lists them all (as of 21.8-0.12.79).
Paths are under `src/main/java/fourfootnothing/structuresexpanded/`. Regenerate with:
`git grep -nE '(#|//|/[*]) ?(shortcut|ponytail):'`

## backport
- `backport/CamelHuskJockey.java:25`: the jockey's husk holds an iron sword instead of vanilla's iron spear. ceiling: 1.21.8 has no spears. upgrade: when the mod moves to a version with spears.

## boss
- `boss/BossSaves.java:73`: a paused fight's minions move again while their boss is still unloaded. ceiling: they move until that boss loads. upgrade: keep them frozen by their boss's UUID if paused minions are seen wandering off.
- `boss/illagossa/IllagossaScouts.java:397`: every entity in the scout airship template becomes a pillager. ceiling: the template's own mob types are ignored. upgrade: read each one's id if the scout template gets other mobs.
- `boss/pupil/PupilArena.java:184`: the roof is taken down and rebuilt without block entity data. ceiling: containers would lose their items, banners come back plain. upgrade: implied, if a roof ever gets a container or banner.
- `boss/slimeking/SwampRegions.java:24`: a swamp is mapped on a capped grid. ceiling: a swamp over ~1400 blocks across splits in two. upgrade: implied, if one that big is ever seen.

## client
- `client/screen/ExplorationBookInfo.java:40`: the book holds hand-made copies of template items. ceiling: they won't follow edits to the templates. upgrade: read them from the NBT if those items start changing.

## command
- `command/DebugOverlay.java:63`: chunk generation timing keyed by chunk alone. ceiling: the same chunk generating in two dimensions at once adds up. upgrade: split by dimension if that ever matters.

## effect
- `effect/HeatedUp.java:113`: the Heated Up light is a real light block. ceiling: a crash leaves it behind. upgrade: a true dynamic light (client lighting changes); no trigger for when.

## enchant
- `enchant/HeavyBlow.java:34`: hit count kept per player in memory. ceiling: lost on restart. upgrade: save it as a player attachment if a lost count gets noticed.

## locator
- `locator/KnownSpots.java:37`: remembered structure spots. ceiling: chunks generated before this was added aren't known. upgrade: read their saved starts.

## scout
- `scout/RevengeRaids.java:102`: raids live in memory only. ceiling: a restart ends them. upgrade: persist them if that matters.
- `scout/ScoutEvoker.java:57`: each evoker's cast record stays after it dies. ceiling: a few bytes per evoker, never freed. upgrade: remove them on its death if a long-running server's memory climbs.

## world
- `world/CalciteCliffs.java:81`: the coast cache is cleared all at once when full. ceiling: the blobs in use get worked out again. upgrade: make it an LRU if profiling shows the refill costing.
- `world/Creeks.java:155`: the creek network cache is cleared all at once when full. ceiling: a few hundred cells get traced again. upgrade: make it an LRU if profiling shows the retracing costing.
- `world/Mountains.java:306`: the mountain cell cache is cleared all at once when full. ceiling: the cells in use get made again. upgrade: make it an LRU if profiling shows the refill costing.
- `world/StructureClearance.java:246`: piece boxes kept until the server stops. ceiling: memory grows with structures made; starts from before a restart aren't known. upgrade: drop a structure's boxes once its chunks are done if a long-running server's memory climbs.
- `world/TemplateTrees.java:26`: each folder's template list is read once per game. ceiling: new .nbt files need a restart. upgrade: clear it on /reload if tree templates get edited during play.

17 markers, 0 with no trigger (2 with an implied trigger: PupilArena, SwampRegions; HeatedUp names an upgrade but no trigger).
