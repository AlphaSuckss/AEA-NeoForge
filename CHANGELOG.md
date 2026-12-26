# Changelog

Every change to AEA for NeoForge 1.21.1, newest first.

## 1.9.0

### Added
- `action_on_hover` and `action_on_right_press` on `apoli:button` in `apoli:gui` menus. The hover action runs once each time the mouse or keyboard focus moves onto the button. The right press action follows the button's `press_condition` and `cooldown`, like a left press.
- `aea:model`, a GUI element that draws Bedrock geo models in a box, like `apoli:entity` draws an entity. Its `layers` take the fields of `apoli:custom_model_render` in geometry mode, animations included. It can follow the mouse, spin, and fit itself to the box.
- `aea:extra_block_ticks` block action: one block entity, such as a furnace or a modded machine, ticks extra times each tick for a while.
- `aea:minecart_speed` entity action: sets one minecart's top speed on rails, up from vanilla's 8 blocks a second, for a while or until set again.
- Recipe viewers such as REI, and the recipe book, no longer show the recipes of `apoli:recipe` powers to players without the power. Packs can hide other crafting recipes the same way with `data/<namespace>/aea/recipe_visibility/*.json`, a list of `recipes` and the `power` that shows them. What can be crafted doesn't change.
- Seven Pehkui scale types that `/scale` accepted but ignored now work, in `apoli:scale` too. As in Pehkui, all but the interaction box ones also follow `base`:
  - `flight`: creative flight speed.
  - `view_bobbing`: how much the camera bobs while walking.
  - `drops`: the size of items the entity drops or throws.
  - `projectiles`: the size of projectiles it shoots. Their speed stays the same.
  - `explosions`: the size of explosions it causes.
  - `interaction_box_width` and `interaction_box_height`: how big it is to aim at, attack and use, without changing its hitbox.

### Changed
- The `motion` scale now works on players: walking, sprinting, swimming, moving in the air and creative flight. It follows `base`, as it already did for mobs, so small origins move slower and big ones faster unless their `motion` is set to make up for it.

### Fixed
- `origins:exhaust` powers from 1.20 packs load again. They were being turned into the exhaust action, which isn't a power.
- 1.20 packs that put a single entry where a list goes (`conditions`, `actions`, `effects`, `stacks`, `modifiers` and more), wrote numbers or true/false in quotes, or wrote names like `"EAT"` in capitals (or as a number, like `"draw_phase": 0`) load again.
- `*:` works in the sprites of a 1.20 power's badges.
- Pehkui's `@s[pehkui.scale_nbt={...}]` works in selectors without Pehkui. 1.20 packs that check it before setting a size, like Medieval Origins, change size again.
- `*` works in the middle of an id in 1.20 powers, like `mypack:*_cooldown`.
- `play_sound` actions from 1.20 packs with a `category` like `"PLAYERS"`, `"blocks"` or a number load again.
- 1.20 modifiers with a list in their own `modifier` load again when the list only adds and multiplies the base.
- Origin icons with enchantments, banner patterns or an armor trim keep them.
- `/w`, `/tell`, `/msg`, `/say` and `/me` with more than 256 characters in 1.20 packs work again.
- 1.20 books with page links written as numbers, and items with a name or lore that isn't valid text, can be given again.
- A 1.20 power using the `c:raw_ores` tag no longer stops its whole file from being upgraded.
- 1.20 predicates with plain numbers or true/false for block states load again.
- `data` commands in 1.20 packs that change one attribute, like `Attributes[{Name:"generic.max_health"}].Base`, did nothing. Attributes kept in storage and copied onto a mob work too.
- Villager trades added by a 1.20 pack's `data` commands keep their prices and item data.
- A 1.20 function with `horse.jump_strength` written without quotes in NBT no longer fails to load.
- One misspelled enchantment on a 1.20 item no longer removes the item's name, lore and everything else.
- A 1.20 `command` written as a list of one loads again.
- When a 1.20 power sets both a damage `source` and a `damage_type`, the `source` is used, as it was on 1.20.
- `/aea validate fields` no longer lists a `key` on inventory conditions that the pack never had, or the damage, burn and attribute fields of 1.20 powers that do work.
- The `attack`, `defense` and `mining_speed` scales did nothing, from both `apoli:scale` and `/scale`. Damage is now multiplied by the attacker's attack and divided by the target's defense, after `modify_damage` and before armor, and break speed is multiplied by `mining_speed`. This stays off when Pehkui is installed, or when the installed Apoli applies these scales itself.
- 1.20.1 packs: item `nbt` conditions on a goat horn's `instrument` never matched.
- 1.20.1 packs: an empty `slots` list in inventory conditions and actions matched no slots. It means every slot again.

## 1.8.2

### Fixed
- Dying with more hearts from `/scale set pehkui:health` and `/scale persist set true` respawned the player with 20 health instead of full health.
- The first trip back from the End removed what `/scale` did to health, reach and attack speed.

## 1.8.1

### Added
- AEA's `/scale` takes every form of Pehkui's command now, except `debug`. One line that doesn't parse stops a whole function from loading, so packs that use these work again:
  - `delay set <ticks> [targets]`, without a scale type. It sets the delay of `pehkui:base`.
  - `randomize`, `compute`, `nbt get` and `modifier get/add/remove/reset`.
  - `delay get/reset` and `easing get/reset` with or without a type and target, and `persist set/get/reset`.
  - `get` with any mix of type, entity and factor.
  - Operations with a namespace, such as `pehkui:set`.
- All of Pehkui's easings work in `/scale easing`.

### Changed
- `/scale get` gives a type's own scale, like Pehkui. `/scale compute` gives the scale with what it takes from other types, which is what `get` used to give.
- `/scale reset` is instant, and also resets the delay, easing and modifiers, like Pehkui.
- `/scale add`, `multiply` and the like count from the scale a running change is heading to, not from where it is.
- Scale delays and easings are saved with the entity. They used to be lost when the server stopped.
- `/scale persist set ... false` makes a scale reset on death. It used to do nothing.
- A scale type or easing that doesn't exist gives an error. It used to do nothing.

### Fixed
- Easings named the way Pehkui names them, such as `quadratic_in` and `exponential_out`, were treated as `linear`.

## 1.8.0

### Before you update
- Needs Overgrown's Apoli 1.150.1 or newer.
- Data pack textures and assets are switched on and off in Apoli's `config/apoli-pack-assets.json` now. AEA's `data_pack_textures` and `data_pack_assets` settings in `aea-common.toml` are gone.

### Added
- `aea:perceive_as` (also `aea:modify_entity_render`): the holder sees the entities that pass `entity_condition` and `bientity_condition` (holder as actor, the entity as target) as `entity_type`, with optional `nbt` on it. Leave `entity_type` out to keep their own look and only change `nbt`, `scale` or `name`. With `sounds` the holder also hears them as what they look like. Everyone else sees them as they are, and their hitboxes stay the same. The stand-in follows the real entity's position, rotation, pose and animations, and keeps its custom name unless `name` is set.
- `aea:modify_durability_loss`: changes or cancels the durability an item loses while the holder uses or wears it. `modifier`/`modifiers` change the loss, and a leftover fraction is the chance of one more point. `item_condition` picks the items, `before_unbreaking` applies it before Unbreaking instead of after, `only_when_breaking` limits it to losses that would break the item, and `min_durability` is durability the item always keeps. `entity_action` and `item_action` run when the loss changed.
- `aea:blocked_by_shield` damage condition: passes when a shield blocked the hit, or compares the damage it blocked with `comparison` and `compare_to`. Works in `action_on_hit` and `action_when_hit`.
- Crafter blocklist: recipes listed in `data/<namespace>/aea/crafter_blocklist/*.json` can't be made by Crafter blocks. Players can still craft them. `*` in an id stands for any text.
- Weather variables for number expressions: `weather_now`, `weather_next` (0 clear, 1 rain, 2 thunderstorm), `weather_time_left`, `weather_clear_time`, `weather_rain_time` and `weather_thunder_time`, in ticks. They are read on the server and are 0 on clients.
- `aea:transfer_items`: moves items within an entity (entity action), or between two entities (bi-entity action, with `mode`: `give` or `steal`). `from` and `to` take `inventory`, `hotbar`, `equipment`, `ender_chest`, `drop`, a slot such as `weapon.mainhand`, `{"power": id}`, `{"backpack": ...}` or a list of these. `item_condition`, `amount`, `stacks` and `order` (`first`, `last`, `random`) pick what moves, `swap` trades places, and `overflow` keeps or drops what doesn't fit. `item_action` runs on what moves, and `success_action` or `fail_action` after.
- `aea:summon_minion`: Apoli's `summon_minion` with a `name`. The name shows in Jade, chat and death messages; `name_visible` also puts a name tag over the minion.
- Sophisticated Backpacks compatibility, active only when the mod is installed:
  - `aea:backpack`: a power that gives a backpack which isn't an item, with `tier`, `main_color`, `accent_color`, starting `upgrades`, `lock_upgrades` and `visible`. Its contents are kept when the power is lost and come back with it.
  - `aea:open_backpack`: opens the player's own backpack (entity action) or the target's (bi-entity action, with `max_distance`). `read_only` stops anything from being moved.
  - `aea:action_on_backpack`: runs `open_action`, `close_action` and `item_action` when the holder opens or closes a backpack.
  - `aea:prevent_backpack`: stops the holder opening or wearing backpacks, with an optional `message`.
  - `aea:modify_backpack_upgrade`: disables upgrades or changes the magnet's reach with `radius_modifier`.
  - Conditions: item `aea:backpack` (`tier`, `upgrade`, `contains`, how full it is) and entity `aea:has_backpack`.
  - `aea:inventory` and `aea:inventory_action`: Apoli's, with `backpack` as an inventory type.
  - Number expression variables `backpack_fill` (0 to 1) and `backpack_count`.
- Jade compatibility, active only when Jade is installed:
  - `aea:modify_jade_tooltip` (also `sync:modify_jade_tooltip`): changes the tooltip others see when they look at the holder.
  - `aea:modify_jade_view`: changes the tooltips the holder sees, on entities, blocks and fluids (`targets`).
  - Both can hide the tooltip, health, armor, potion effects or mod name, set `display_name` and `icon`, and add `lines`. The highest `priority` applies.
- Target dummy (MmmMmmMmmMmm) compatibility, active only when the mod is installed: the gamerule `aeaDummyPowers` names the power behind each damage number (1), adds what each damage power added (2), and sends a summary of the fight in chat (3). `aeaDummyOwnPowers` only names the attacker's own powers.

### Changed
- `aea:mob_ai` and `aea:mob_pathing` are Apoli's now. Old packs keep working, goals written as `aea:...` included, and players driven by `mob_ai` get Apoli's smoother movement and new goals. `mob_ai` still pauses while its mob or player is mind controlled.
- These are Apoli's now, and AEA uses Apoli's: data pack textures, data pack assets, data pack gamerules, `see_invisible`, `milk_immunity`, `prevent_spawn_point`, `velocity_immunity`, `sync:velocity`, `sync:mobs_ignore`, the Spell Engine types and the TaCZ gun conditions, `refill_ammo` and `action_on_gun_*` powers. Their `aea:` ids keep working.
- `aea:grant_spell` is `apoli:spells`, `aea:knows_spell` is `apoli:has_spell`, `aea:spell_damage` is `apoli:spell`, `aea:aiming_gun` is `apoli:aiming` and `aea:action_on_bullet_hit_block` is `apoli:action_on_gun_block_hit`. Old packs are read as before.
- `apugli:mobs_ignore` uses Apoli's `mobs_ignore`, with Apugli's order kept (the mob is the actor of `bientity_condition`). A provoked mob now calms down again once it forgets who hit it.
- Data pack gamerule values a world saved through AEA are moved to Apoli's save the first time the world loads.
- `aea:modify_gun` and `aea:prevent_gun_use` stay in AEA: Apoli has no `damage`, `fire_rate`, `recoil` or `headshot_multiplier` on `modify_gun`, and splits `prevent_gun_use` into four powers.

### Fixed
- `aea:hitbox_part` boxes stay in sync after the holder leaves the End or respawns. They could be missing for other players, or stay behind after the power was gone.

## 1.7.0

### Added
- `aea:mob_ai` works on players. While it is active its goals take the player over, the way mind control does: walking, looking, jumping, sprinting, swimming and attacking. Chat and commands stay the player's. Melee hits are the player's own, with the held item and their reach. `attack_damage` sets the player's attack damage, goal conditions and actions run on the player, and `aea:mob_pathing` changes the player's routes. `remove` does nothing on players, and a mind control session on the same player wins while it lasts.
- Identity's and Walkers' shape commands for older packs, when neither mod is installed: `walkers switchShape <players> <entity> [nbt]`, `walkers switchShape <players> normal`, `identity equip <players> <entity> [nbt]` and `identity unequip <players>`. The player is disguised as the shape, takes its hitbox and eye height, and can fly as shapes in `#aea:flying_shapes` (bats, bees, parrots, phantoms and other flyers; packs can add to it). The shape stays through relogs and deaths.

### Fixed
- Older packs: `exhaust` drains hunger again when a `modify_exhaustion` power stops ordinary exhaustion. Apoli 2.9 took hunger straight off the bar; Overgrown's version went through `modify_exhaustion` and was cancelled.
- Older packs: flags written as `0` or `1` (`"replace": 0` in an origin layer) are read the way Origins 1.10.2 read them, so the file loads instead of being skipped.
- Older packs: dust particles bigger than 4 in commands are capped at 4, as 1.20.4 and older did, instead of the command failing.
- Older `damage_over_time` powers with `protection_enchantment` keep working on newer Overgrown Apoli versions, which drop the storage they used.
- Mind control: leaving a world while controlled no longer leaves the next world's controls taken over.
- Mind control: a controller can't flood the server with input; clicks are capped per tick.
- `aea:mob_ai` pauses while its mob is mind controlled, and `attack_damage` holds when the mob or player swaps weapons.
- Stolen powers, `/scale` values and deferred mob AI changes are cleared when the server stops, so they don't carry into the next singleplayer world.
- Stealing a power the thief lost in the meantime no longer gives it.
- Older packs: dye colours (`orange`, `lime`, `cyan` and the rest) in banner patterns and loot functions are left alone; only text colours are fixed.
- Hit box parts of entities that left view are forgotten on the client instead of piling up.

### Changed
- Needs Overgrown's Apoli 1.139.0 or newer.
- Less work per tick: follow and flee goals look for targets less often, hit box syncing skips players that track nothing, and shape flight is checked every 5 ticks.

### Removed
These are in Overgrown's Apoli 1.139.0, so AEA uses Apoli's now.
- `aea:redstone_pulse`. The `aea:` id still works and falls back to Apoli's, and `/aea redstone pulse` stays and runs Apoli's.
- The GUI (`aea:gui` and its actions and conditions). Apoli's GUI has its own format, so packs using `aea:gui` need rewriting for it.

## 1.6.0

### Added
- `aea:redstone_pulse` (block action): sends a short redstone signal into a block (`receive`) or out of a position (`emit`), with `strength`, `duration`, `strong` and `sides`. Nothing is placed: blocks see the power the way they see a lever's, so pistons, wire, doors and modded machines react.
- `/aea redstone pulse <pos> [receive|emit] [strength] [duration] [strong]`, the same pulse from commands and functions.
- AppleSkin compatibility, active only when AppleSkin is installed: its tooltips and hunger bar preview show the values `apoli:modify_food` gives.

## 1.5.0

### Added
- TaCZ compatibility, active only when TaCZ is installed:
  - `aea:modify_gun`: changes gun stats with Apoli modifiers: `damage`, `fire_rate`, `recoil`, `inaccuracy`, `aim_inaccuracy`, `aim_time`, `bullet_speed`, `armor_ignore`, `headshot_multiplier`, `knockback`, `pierce`, `effective_range`, `weight`, plus `ammo_save_chance`. Stacks with attachments, and updates the held gun when the power turns on or off.
  - `aea:prevent_gun_use`: blocks `shoot`, `aim`, `reload` and `melee`, each switchable, with an optional `message`.
  - Gun event powers: `aea:action_on_gun_fire`, `aea:action_on_gun_hit` and `aea:action_on_gun_kill` (with `headshot`), `aea:action_on_bullet_hit_block`, `aea:action_on_gun_reload` (`when`: start or finish) and `aea:action_on_gun_melee`.
  - Conditions: item `aea:gun` (gun, type, fire mode, magazine ammo, attachments) and `aea:gun_ammo`; entity `aea:aiming_gun` and `aea:reloading_gun`; damage `aea:gun` (gun, type, `headshot`).
  - Entity and item action `aea:refill_ammo`.
  - Every gun type takes `gun` and `gun_type` to limit it to some guns.
- Spell Engine compatibility, active only when Spell Engine is installed:
  - `aea:grant_spell`: gives spells as if from equipment, on Spell Engine's own spell hotbar. Active spells work whatever the player holds, unless `always` is false.
  - `aea:modify_spell`: changes `cast_time`, `cooldown` and `range` with Apoli modifiers.
  - `aea:prevent_spell_cast`: blocks casting, with an optional `message`.
  - `aea:action_on_spell_cast`: runs an entity action on the caster and a bi-entity action on each target.
  - Entity and bi-entity action `aea:cast_spell`: casts any spell at once, with or without its cost (`use_cost`).
  - Conditions: entity `aea:casting_spell`, `aea:spell_on_cooldown` and `aea:knows_spell`; item `aea:has_spell`; damage `aea:spell_damage` (by school).
  - Every spell type takes `spell` (ids or `#`tags) and `school` to limit it to some spells.

## 1.4.0

### Added
- `aea:hitbox_part`: a power that gives an entity an extra hit box. The box follows the entity's body, and a hit on it counts as a hit on the entity. With hit boxes shown (F3 + B) it is outlined in green.
- Data pack textures: PNG files under `data/<namespace>/textures/` in a data pack are sent to players and registered under `<namespace>:textures/...`, so powers can use them without a resource pack. No resource reload is needed.
- Data pack assets: the `assets/` folder of a data pack in the world's `datapacks` folder is sent to players and loaded on their game as a resource pack. This covers block and item textures, models, sounds, fonts, language files, animated textures, and the Blockbench models and animations of `apoli:custom_model_render`. The player's resources reload only when the files are new or have changed: the pack stays loaded after leaving and is loaded with the rest of the game at the next start.
- `aea:see_invisible`: a power that lets the holder see invisible entities at a chosen opacity. It can be limited to invisibility from the effect, from certain powers, or from powers with a tag (Apoli's own power `tags`), and by a bi-entity condition. Sources can also be written as objects, as in AEA for Fabric. Only what the holder sees changes; `apoli:invisible` still passes.
- `aea:milk_immunity`: a power that stops milk from removing some or all status effects, with `effect`, `effects`, `effect_type` and `inverted`.
- Mind control: the bi-entity action `aea:mind_control` lets a player take over a mob or another player, at any distance and in any dimension. The player sees through the target's eyes and their keys move it, while their body stays behind and takes their damage. Packs choose what is taken over (`controls`: movement, look, jump, sneak, sprint, attack, use, hotbar, drop, swap hands, chat, commands), and can set a `duration`, a `release_condition`, a `struggle` count to break free, `kill_credit`, `close_screens`, whether the controller's body can be hurt (`body_damage`), how much of the target's damage also hits the controller (`share_damage`), and `on_start`/`on_release` actions. Also adds the entity action `aea:release_mind_control` and the conditions `aea:mind_controlled`, `aea:mind_controlling` and `aea:mind_controls`. A player who disconnects or a server that stops mid-control puts the controller back in their body on their next login.
- Origin grid: with Origins installed, the choose-origin screen shows every origin of the layer as icons in a grid (35 per page), with the origin's window beside it. Ported from Alternate Origin GUI 1.1.5 by UltrusBot (MIT). Players can switch it off with `origin_screen.grid` in `aea-client.toml`; on screens too small for it, Origins' arrows stay.
- `aea:prevent_spawn_point`: a power that stops the player's spawn point from being set or moved by beds, respawn anchors, `/spawnpoint` or anything else, chosen with `source`, with an optional `message`. Sleeping and clearing a spawn point still work.
- `effect_type` (`beneficial`, `harmful` or `neutral`) for `apoli:effect_immunity` and `apoli:status_effect`.
- Data pack gamerules: `data/<namespace>/gamerules/<name>.json` adds the gamerule `<namespace>:<name>`, set with `/gamerule` and saved with the world. Packs read it with the `aea:gamerule` condition (which also reads vanilla gamerules, and works in every condition context including static) or the `gamerule(...)` expression function.
- Settings `data_pack_textures.enabled` and `data_pack_assets.enabled` in `config/aea-common.toml`, both on by default.
- This changelog.

### Changed
- The documentation moved to its own repository, [AEA-Docs](https://github.com/AlphaSuckss/AEA-Docs).
- Origins is now an optional dependency. AEA never used Origins classes, so it runs on Apoli alone; with Origins installed nothing changes.

## 1.2.2

### Fixed
- Powers from 1.20.1 packs that set no `key` now use Origins' primary ability key. Before, they used a key that is unbound by default, so abilities such as a keyless `active_self` could not be triggered.

## 1.2.0

The first version in this repository. It includes:

- Conversion of every part of a 1.20.1 data pack, not only powers: functions, recipes, advancements, loot tables, predicates, item modifiers, tags and worldgen, including old item NBT and commands.
- Fabric load conditions and Fabric's old common tags are converted for NeoForge.
- AEA 1.5.4's own types: `aea:gui`, `aea:mob_ai`, `aea:mob_pathing` and `aea:velocity_immunity`, and function macros.
- A Pehkui-compatible `/scale` command when Pehkui is not installed.
