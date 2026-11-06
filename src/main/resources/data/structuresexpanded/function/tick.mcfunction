# Runs every 5 ticks: it schedules itself again at the end, started by load (schedule ... replace keeps one chain, also after /reload).
# Every tick it cost about 5% of an idle server tick (entity selectors and a structure predicate per player).
execute if entity @e[type=minecraft:skeleton, tag=copperca] run function structuresexpanded:copper_temple/copperca_active
# Each temple zone goes once its own Copperca is gone (temples are far apart; another temple's Copperca doesn't keep it)
execute as @e[type=minecraft:area_effect_cloud, tag=copper_temple_zone] at @s unless entity @e[type=minecraft:skeleton, tag=copperca, distance=..128] run function structuresexpanded:copper_temple/copperca_died
# Remove the no-mining penalty from players who left Copperca's area (or after he dies)
execute as @a[tag=copper_fatigue] at @s unless entity @e[type=minecraft:area_effect_cloud,tag=copper_temple_zone,distance=..45] run function structuresexpanded:copper_temple/fatigue_remove

# Marks players inside a cleared Copper Temple (the mod plays and fades the music)
tag @a remove in_cleared_temple
execute as @a at @s if predicate structuresexpanded:in_copper_temple if entity @e[type=minecraft:marker,tag=copper_temple_cleared,distance=..96] run tag @s add in_cleared_temple
schedule function structuresexpanded:tick 5t replace
