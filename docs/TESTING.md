# Testing NotifX

After changing settings, click **Show sample alerts** to see the Dynamic Island expand from the top edge, fill with sample rows and collapse again. For a quick feel for the controls, open **Open layout editor...**, drag the right handle (~300 px), set text scale to `0.75×` with `[`, drag the island down a little, and press **Done**.

For real triggers in a single-player test world with cheats on:

| What to test | Command(s) | Expected |
|---|---|---|
| **Potion warning + expiry** | `/effect give @s minecraft:strength 12 0` | Wait ~2 s → "Strength expires soon" with live countdown, then at 12 s → "Strength ran out" |
| **Held item durability** | `/item replace entity @s weapon.mainhand with minecraft:diamond_sword[minecraft:damage=1500]` | "Diamond Sword durability low" (red) |
| **Armor durability** | `/item replace entity @s armor.chest with minecraft:diamond_chestplate[minecraft:damage=460]` | "Chestplate durability low" (amber at ~13%; use `damage=505` for red at ~4%) |
| **Forgot armor** | `/give @s minecraft:diamond_helmet` with helmet slot empty | "Helmet not equipped" |
| **Low health with no totems** | `/attribute @s minecraft:max_health base set 8` | "Low health" only — no offhand totem warning when you have none |
| **Totem in inventory, none in offhand** | With the same low health, `/give @s minecraft:totem_of_undying 1` | Only "No totem in offhand — 1 totem left - equip it now". Equip it into the offhand → the offhand reminder disappears and "Totems running low" appears |
| **Offhand totem pop** | With 1 backup totem in inventory, put a totem in your offhand and take lethal damage (`/damage @s 100 minecraft:generic`) | Only "No totem in offhand" (if a backup exists); never "Totems running low" at the same time |
| **Mainhand totem pop** | With 1 backup totem in inventory, put a totem in your mainhand (offhand empty) and `/damage @s 100 minecraft:generic` | Only "Totems running low"; no "No totem in offhand" reminder during that low-health episode |
| **Pop clears effects silently** | Drink any potion, then pop a totem while the effect is active | No "ran out" messages for the wiped effects, and no expiry warnings for the totem's own Regeneration / Absorption / Fire Resistance |
| **Golden apple effects ignored** | `/give @s minecraft:golden_apple` and eat it | No effect notifications for the golden apple's Regeneration/Absorption |
| **Potion effect tracked** | `/give @s minecraft:potion[minecraft:potion_contents={potion:"minecraft:regeneration"}]`, drink it (or grab a potion from the creative inventory) | "Regeneration expires soon" with the real Regeneration heart icon, then "Regeneration ran out" |
| **Low hunger** | `/effect give @s minecraft:hunger 30 255` and wait a few seconds | "Hungry — Can't sprint" |
| **Arrows low / out** | `/give @s minecraft:bow`, then `/give @s minecraft:arrow 10`, then remove arrows until 0 | "Arrows running low" then "Out of arrows" |
| **Watched supplies** | Add Ender Pearl in the supplies editor, then `/clear @s minecraft:ender_pearl` | "Out of Ender Pearl" |
| **Inventory full** | Fill all 36 main inventory slots, or lower your empty-slot threshold first | "Inventory almost full" / "Inventory full" |
| **Shield disabled** | Get hit by an axe while holding a shield on a survival server / second player | "Shield disabled" while the cooldown is active |
| **Pause / resume + queue** | Press `K` while several alerts are active, wait, press `K` again | Alerts clear while paused; on resume current low states re-alert and extra alerts cycle through the queue |

To reset the test world after attribute changes: `/attribute @s minecraft:max_health base set 20` and `/effect give @s minecraft:instant_health 5 10`.

> Some tests depend on state changes: for example, if a chestplate was already low before the mod saw it, nothing repeats until it is repaired/swapped or you pause and resume alerts/relog.
