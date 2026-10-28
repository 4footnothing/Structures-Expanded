item replace entity @s weapon.mainhand with minecraft:bow[custom_name=["",{"text":"The Bow Of","italic":false,"color":"gold"},{"text":" ","italic":false},{"text":"Copperca","italic":false,"color":"dark_aqua"}],lore=[[{"text":"Crafted by the coppersmiths to protect the temple.","italic":false}],[{"text":"Knocks away the uninvited.","italic":false}]],rarity="epic",enchantments={infinity:1,power:10,punch:5,vanishing_curse:1},item_model="structuresexpanded:copperca_bow"]
item replace entity @s armor.feet with minecraft:leather_boots[dyed_color=2651988,enchantments={unbreaking:10,thorns:5}]
item replace entity @s armor.legs with minecraft:leather_leggings[dyed_color=2651988,enchantments={unbreaking:10,thorns:5}]
item replace entity @s armor.chest with minecraft:leather_chestplate[dyed_color=2651988,enchantments={unbreaking:10,thorns:5}]
item replace entity @s armor.head with minecraft:player_head[minecraft:profile={properties:[{name:"textures",value:"eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZmE5ZWZhZjdjNjQ1ZWUwMmEyOWJiNTBjOGY2OTdhYzc2OWYwNmRkOWNiMmVkYTAzYzNhMjA5ZTBlOGY1YjI4MyJ9fX0="}]},enchantments={thorns:10}]
data merge entity @s {DeathLootTable:"structuresexpanded:copperca"}

# 800 HP
attribute @s minecraft:max_health base set 800
data merge entity @s {Health:800f}
