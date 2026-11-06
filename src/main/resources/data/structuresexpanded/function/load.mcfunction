scoreboard objectives add copperca_hp dummy
scoreboard objectives add copperca_half dummy
scoreboard objectives add copperca_firework_done dummy

# Copperca's boss bars are per Copperca in the mod now (CoppercaBossBar); drop the old shared one from existing worlds
bossbar remove structuresexpanded:copperca_health
schedule function structuresexpanded:tick 5t replace
