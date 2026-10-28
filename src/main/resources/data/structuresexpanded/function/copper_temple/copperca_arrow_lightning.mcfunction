# Lightning only in phase 3 (the mod adds the copperca_phase3 tag)
execute if entity @e[type=minecraft:skeleton,tag=copperca,tag=copperca_phase3,distance=..45] run summon minecraft:lightning_bolt ~ ~ ~ {Tags:["copperca_lightning"]}
advancement revoke @s only structuresexpanded:copper_temple/copperca_arrow_hit