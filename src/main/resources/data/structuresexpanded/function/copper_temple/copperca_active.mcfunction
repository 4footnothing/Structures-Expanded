# New Copperca: tag, temple zone, gear
execute as @e[type=minecraft:skeleton, name=Copperca, tag=!copperca] run tag @s add copperca
execute as @e[type=minecraft:skeleton, tag=copperca, tag=copperca_new] at @s run summon minecraft:area_effect_cloud ~ ~ ~ {Tags:["copper_temple_zone"],Duration:-1,WaitTime:-1,Radius:0f,RadiusOnUse:0f,RadiusPerTick:0f}
execute as @e[type=minecraft:skeleton, tag=copperca, tag=copperca_new] run function structuresexpanded:copper_temple/copperca_equip
execute as @e[type=minecraft:skeleton, tag=copperca, tag=copperca_new] run tag @s remove copperca_new

# No mining near him (fire resistance is handled by the mod)
execute as @e[type=minecraft:area_effect_cloud, tag=copper_temple_zone] at @s as @a[distance=..45, gamemode=!spectator, tag=!copper_fatigue] run function structuresexpanded:copper_temple/fatigue_add

# Boss bar: the mod (one per Copperca)

# 75% firework (once, at 75% of his max health; player scaling raises the max)
execute as @e[type=minecraft:skeleton, tag=copperca] store result score @s copperca_hp run data get entity @s Health
execute as @e[type=minecraft:skeleton, tag=copperca] store result score @s copperca_half run attribute @s minecraft:max_health get 0.75
execute as @e[type=minecraft:skeleton, tag=copperca] if score @s copperca_hp <= @s copperca_half unless score @s copperca_firework_done matches 1 at @s run function structuresexpanded:copper_temple/copperca_firework
execute as @e[type=minecraft:skeleton, tag=copperca] if score @s copperca_hp <= @s copperca_half run scoreboard players set @s copperca_firework_done 1
