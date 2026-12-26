# AEA for Overgrown's Origins (NeoForge 1.21.1)

AEA (Alpha's Everything Addon) runs content made for **Origins 1.10.2 / Apoli 2.9.2 / Sync 1.11.8 on Fabric 1.20.1**
on top of **Overgrown's Apoli 1.150.1+ and Origins 1.49.0+ for NeoForge 1.21.1**. Apoli 1.150.1 has what AEA used to add itself (`mob_ai`, `mob_pathing`, the redstone pulse, the GUI, data pack textures, assets and gamerules, `see_invisible`, `milk_immunity`, `prevent_spawn_point`, `velocity_immunity`, the Spell Engine types and most TaCZ types); an `aea:` id of one of them falls back to Apoli's.

## Build
1. Copy Overgrown's `apoli-1.150.1.jar` and `origins-1.55.0.jar` into `libs/` (they aren't included in this repo).
2. `gradlew build` (JDK 21). TaCZ, Spell Engine and AppleSkin, used only for the optional compat, are fetched from Modrinth's Maven. The jar lands in `build/libs/`.



## Layout
| Package | What it does |
|---|---|
| `legacy/` | Pack layer. `LegacyResources` (+ `mixin/legacy`) serves `functions/`, `tags/items/`, `loot_tables/`… under the 1.21 names and rewrites file contents of packs whose `pack_format` < 48. `CommandUpgrader` (commands), `ApoliJsonUpgrader` (powers/origins/layers), `VanillaJsonUpgrader` (recipes, advancements, loot, predicates, item modifiers), `NbtUpgrader` (Mojang DataFixer for items/entities/particles), `TextFixes`/`TextComponents`, `WorldgenUpgrader`, `LoadConditions` (`fabric:load_conditions`), `ConventionalTags` (Fabric `c:` v1 → v2), `ApoliCommandUpgrader` (`/power`). |
| `compat/` | `AEATypes` registers the sync, legacy and addon types through `SyncTypes` / `LegacyTypes` / `AddonTypes`. Each type is one file, laid out like Overgrown's Apoli: `power/XxxPower`, `action/<context>/XxxAction`, `condition/<context>/XxxCondition`. |
| `compat/sync/` | Sync 1.11.8 forward port. `sync:` falls back to `apoli:` (Overgrown's improved versions); types whose fields differ or that Overgrown lacks are implemented here. |
| `compat/legacy/` | Apoli 2.9 / Origins 1.10 types Overgrown dropped (`set_resource`, `side`, `category`, `material`, `fluid`, `launch`, `modify_lava_speed`, `modify_insomnia_ticks`, `modify_fluid_render`) and the legacy item `nbt` condition. |
| `compat/addon/` | Types used by community packs: `moborigins:walk_on_powder_snow`, `apugli:mobs_ignore` (Apoli's `mobs_ignore` with Apugli's actor order), `apoli:damage_immunity`, `apoli:modify_drops`, damage conditions `damage_type` / `attacker_action` / `command`. |
| `hitbox/` | `aea:hitbox_part`: extra hit boxes that follow an entity's body. `HitboxPart` is a NeoForge `PartEntity`; `HitboxParts` keeps an entity's boxes in step with its powers on the server and syncs them; `hitbox/client` builds the client copies and outlines them with F3 + B. |
| `mindcontrol/` | `aea:mind_control` and its action/conditions. `MindControl` runs sessions on the server (the controller becomes a spectator whose camera is the victim; a `ControlBody` stays behind and forwards damage; mobs are driven server-side with their AI paused by `MobMindControlMixin`, and Apoli's `mob_ai` by `MobAiPowerMixin` and `PlayerAiMixin`). `mindcontrol/client` captures the controller's input and replays it on a controlled player's client. |
| `compat/tacz/` | `aea:modify_gun` and `aea:prevent_gun_use`, registered only when TaCZ is installed (`TaczTypes`). Gun stats are changed in TaCZ's `AttachmentPropertyEvent`. The other gun types are Apoli's. |
| `compat/appleskin/` | AppleSkin hook, registered only when AppleSkin is installed: answers its `FoodValuesEvent` with Apoli's `modify_food` values. |
| `compat/origins/` | Client-only extras for Origins, applied only when it is installed (`aea-origins.mixins.json`, gated by `OriginsMixinPlugin`): the origin grid on the choose-origin screen, ported from Alternate Origin GUI. |
| `transfer/` | `aea:transfer_items`: one store class per kind of place items can be. |
| `backpack/` | Sophisticated Backpacks types, registered only when it is installed (`BackpackCompat`). |
| `jade/` | `aea:modify_jade_tooltip` and `aea:modify_jade_view`, registered only when Jade is installed. |
| `perceive/` | `aea:perceive_as`. All of it happens on the holder's client (`perceive/client`). |
| `dummy/` | The `aeaDummyPowers` gamerules for MmmMmmMmmMmm's target dummy. |
| `compat/AEALoot` | `origins:origin` and `apoli:power` loot conditions (predicates). |
| `command/` | `/aea validate`, `/aea validate fields`, `/aea upgrade <command>`, `/aea redstone pulse` (runs Apoli's `apoli:redstone_pulse`), Pehkui-compatible `/scale` when Pehkui is absent. |
| `gui/` | Additions to Apoli's `apoli:gui` (`aea-gui.mixins.json`): the `aea:model` element, read as an `apoli:tooltip` with the model kept beside it since `GuiElement` is sealed, and drawn by `gui/client/ModelElementRenderer`; `action_on_hover` and `action_on_right_press` on `apoli:button`, sent with `GuiButtonPayload` and run by `GuiMenuMixin`. |
| `boost/` | `aea:extra_block_ticks` (`BlockTickBoosts` runs a boosted block entity's ticker again after each level tick; not saved) and `aea:minecart_speed` (kept in the cart's persistent data, read by `MinecartSpeedMixin` on NeoForge's `getMaxSpeedWithRail`). |
| `scale/` | What `/scale` keeps per entity besides the scale: delay, easing, persistence and modifiers (`ScaleSettings`, held on Apoli's `ScaleState`), Pehkui's easings (`ScaleCurve`), and the scales Apoli leaves out (`ScaleCombat`, `ExtraScales`). |
| `content/` | `origins:temporary_cobweb` (Origins 1.10.2 Arachnid webbing). |
| `client/`, `mixin/client` | `sync:flip_model`, `sync:entity_texture_overlay`. |

## Documentation
The docs are at https://alphasuckss.github.io/AEA-Docs/. Their source is in the [AEA-Docs](https://github.com/AlphaSuckss/AEA-Docs) repository.

## Config
`config/aea-common.toml` → `legacy_datapacks.enabled` (default true), `legacy_datapacks.log_rewrites`. Data pack textures and assets are switched in Apoli's `config/apoli-pack-assets.json`.

## Changes
See `CHANGELOG.md`. Every change goes in there, under the version it ships in.

## License
MIT, see `LICENSE`. Third-party material: see `THIRD_PARTY.md`.
