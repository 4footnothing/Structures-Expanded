# Player left the temple (or Copperca died): the mod removes Degradation once this tag is gone.
# Also clears the old no-mining modifier from before Degradation existed.
attribute @s minecraft:block_break_speed modifier remove structuresexpanded:copper_temple_fatigue
tag @s remove copper_fatigue
