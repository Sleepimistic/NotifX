> [!IMPORTANT]
> **Vibe-coded with AI.** NotifX was made using vibe coding — designed, written, tested and iterated through an ongoing conversation with an AI coding assistant. It is open source under the MIT license so you can inspect it, learn from it, fork it and make it your own.

<p align="center">
  <img src="docs/banner.png" alt="NotifX — pixel-art golden notification bell with an info-blue X, pixel wordmark and the tagline 'Dynamic Island alerts for Minecraft PvP'." width="100%">
</p>

<h1 align="center">NotifX</h1>

<p align="center">
  <strong>Client-side Dynamic Island notifications for Minecraft PvP.</strong><br>
  Never miss a low potion, a breaking chestplate, or a missing totem again.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-Java%20Edition-FFB020?style=flat-square" alt="Minecraft: Java Edition">
  <img src="https://img.shields.io/badge/Loader-Fabric-4FC3F7?style=flat-square" alt="Fabric">
  <img src="https://img.shields.io/badge/Environment-client--side-7CE38B?style=flat-square" alt="Client-side">
  <img src="https://img.shields.io/badge/License-MIT-C8D0DC?style=flat-square" alt="MIT License">
</p>

**NotifX** is an open-source, client-side Fabric mod for **Minecraft: Java Edition**. It plays a sound and shows a customizable **Dynamic Island-style popup** flush with the **top-center of the screen** when armor or gear is about to break, potion effects are running out, totems are low, health or hunger drops, and other combat essentials need attention.

Support is included for **Minecraft 26.2**, **26.3**, **26.4** and **26.4.1** on Fabric, with a matching jar for each version family. More versions can be added later.

Everything runs locally in your client. NotifX has **no server component, sends no packets, never opens containers, never moves items, and never sends chat**. A single client mixin passively observes the vanilla totem-pop entity event (id 35) that the server already sends for the totem animation; it is used only to pick the right follow-up reminder and to silence potion-expiry notices after a pop. Server admins cannot detect it from network traffic, and no server-side mod is needed.

## Hosting note

**I will not upload NotifX to CurseForge or Modrinth.** I believe those platforms should remain a home for creators who dedicate real time and hard work to their mods. GitHub is the official — and only — place where NotifX is published.

## Screenshots

All screenshots below were captured in-game on a real Fabric instance running NotifX. The UI is the same across every supported Minecraft version.

<p align="center">
  <img src="docs/screenshot-top-panel.png" alt="NotifX Top panel style showing three real in-game alerts: Strength expires soon, Helmet not equipped and Chestplate durability low." width="92%">
</p>

<p align="center"><sub><strong>Top panel style</strong> — real triggered alerts, captured in-game. The panel sits flush with the top edge, with a concave neck and light outer edging.</sub></p>

<p align="center">
  <img src="docs/screenshot-capsule.png" alt="NotifX Capsule style showing sample alerts for No totem in offhand, Hungry and Inventory almost full." width="80%">
</p>

<p align="center"><sub><strong>Capsule style</strong> — captured in-game with <em>Show sample alerts</em>, using the rounded floating capsule design.</sub></p>

<table>
  <tr>
    <td width="50%">
      <img src="docs/screenshot-notifications.png" alt="Notifications tuning screen with a live preview, title and detail templates, icon and color overrides.">
      <br><sub><strong>Notifications tuning</strong> — live preview plus per-notification title, detail, icon, color and on/off overrides.</sub>
    </td>
    <td width="50%">
      <img src="docs/screenshot-layout-editor.png" alt="Layout Editor with a live preview, drag handles, tuning buttons and live measurements.">
      <br><sub><strong>Layout Editor</strong> — drag handles, one-click tuning buttons and live layout measurements.</sub>
    </td>
  </tr>
  <tr>
    <td width="50%">
      <img src="docs/screenshot-style-picker.png" alt="Island design style picker with live mini previews of Capsule and Top panel.">
      <br><sub><strong>Island style picker</strong> — compare Capsule and Top panel with live mini previews before choosing.</sub>
    </td>
    <td width="50%">
      <img src="docs/screenshot-setup-wizard.png" alt="First-run setup wizard showing live style previews, sound toggle and volume controls.">
      <br><sub><strong>Setup wizard</strong> — friendly first-run onboarding with live style previews and sound controls.</sub>
    </td>
  </tr>
</table>

## Contents

- [Screenshots](#screenshots)
- [Features](#features)
- [Dependencies](#dependencies)
- [Installation](#installation)
- [Configuration](#configuration)
- [Building from source](#building-from-source)
- [Project structure](#project-structure)
- [Testing](#testing)
- [Notes and compatibility](#notes-and-compatibility)
- [License](#license)

## Features

### At a glance

- **17 notification types** across 10 togglable groups — armor and gear durability, forgot armor, potion timers, health, hunger, totems, shield, arrows, watched supplies and inventory space.
- **Two island styles** — a floating **Capsule** and a flush **Top panel** with a smooth concave neck, rounded bottom corners and a light outer edging.
- **Fully customizable Dynamic Island HUD** — length, vertical scale, text scale, overall scale, dynamic text sizing, content alignment, anchors, colors, opacity, icons, timing bars, borders, animations and critical pulse.
- **Layout Editor** — drag the island and its edge handles directly, or tune everything with built-in buttons without leaving the editor.
- **Per-notification tuning tab** — live preview plus title/detail templates, icon, accent color and on/off overrides for each notification individually.
- **Friendly first-run setup wizard** — playstyle presets (including a custom picker), plain-language notification switches, live island style previews and sound setup.
- **Potion-source detection** — only potion-sourced effects notify; golden apples, enchanted golden apples and suspicious stew stay silent.
- **Local sounds** — volume, pitch and a separate vanilla sound preset for Warning, Critical and Info alerts.
- **Watched supplies editor** — quick-add pearls, golden apples, crystals, obsidian and more, or type any item id with a minimum count.
- **100% client-side and open source** — no packets, no automation and no server mod.

### Alerts (all individually toggleable and configurable)

| Alert | Default trigger | Severity |
|---|---|---|
| **Armor durability** | Any worn armor piece or elytra at or below **15%** durability (critical at 5% or less) | Amber / Red |
| **Held item durability** | Mainhand or offhand weapon, shield, bow or tool at or below **10%** | Amber / Red |
| **Forgot armor** | An armor piece is in your inventory while its armor slot is empty | Amber |
| **Potion effects expiring** | A potion-sourced beneficial effect has **10 seconds or less** remaining; live countdown, real effect icon (Strength, Speed, Fire Resistance, ...) | Amber |
| **Potion effect ran out** | A tracked potion-sourced beneficial effect expires | Red |
| **Harmful effect wore off** | A tracked harmful or neutral potion effect ends (optional, off by default) | Blue |
| **Low health** | Health at or below **4 hearts** (0.5 heart steps) | Red |
| **Low hunger** | Food level at or below **6** (can't sprint) | Amber |
| **Totem reminders** | At or below **7 hearts**, no totem in your offhand, and at least one totem in your inventory | Red |
| **Totems running low** | **1 totem or fewer** left in your inventory/offhand (0–10 configurable), shown only when the offhand reminder is not active | Amber |
| **Shield disabled** | Your shield is disabled by an axe and is on cooldown | Red |
| **Arrows running low** | **16 arrows or fewer** while carrying a bow/crossbow; "Out of arrows" at 0 | Amber / Red |
| **Watched supplies** | Any item you add to your supplies list drops to its minimum count | Amber / Red |
| **Inventory almost full** | **2 empty slots or fewer** in your main inventory | Blue (Amber when full) |

**Potion-source detection**
- Effects from golden apples, enchanted golden apples and suspicious stew are ignored entirely.
- Drinking, splashing or lingering potions marks the effect as potion-sourced and tracks it normally. Detection uses both inventory count changes **and** the item-use completion state, so it also works in Creative or when a server/plugin does not consume the food item.
- **Absorption** and **Resistance** are never tracked, because no vanilla potion grants them (they come from golden apples, totems or commands).
- **Regeneration II** with the golden-apple durations (5 s / 20 s) is treated as food-sourced unless a potion was actually consumed or thrown.
- Effects applied by commands or another player's splash potion are still tracked after a short grace check, unless they match the food signatures above.

**Early effect removal is silent**
- Every tracked effect remembers when it is expected to finish. If it disappears before its duration has actually elapsed — death, teleport, region change, plugin cleanse, etc. — no "ran out" / "wore off" notification is shown. Only effects that genuinely run their full duration announce expiry.

**Totem rules**
- No "Totem popped" banner. After a totem pop, at most one of **No totem in offhand** or **Totems running low** can show:
  - Popped from the **offhand** → only **No totem in offhand** (if you have a backup totem), never **Totems running low** at the same time.
  - Popped from the **mainhand** → only **Totems running low** (if a backup exists within your low-totem threshold), never **No totem in offhand**; the offhand reminder stays suppressed until you heal a full heart above the threshold or equip a totem in the offhand.
  - Once the offhand reminder is resolved, the low-totem count reminder can appear afterwards.
- **Totem pop clears effects silently**: all tracked potion effects are forgotten and their countdown banners removed, so no "ran out" alerts fire for the wiped effects. The totem's own Regeneration, Absorption and Fire Resistance are treated as non-potion effects and never notify.
- The offhand reminder is silent when you have **zero totems left** anywhere.

**Other alert behaviour**
- **Real effect icons**: potion rows use the game's own 18×18 mob effect sprite, not a potion bottle.
- Harmful/neutral potion effects can optionally notify when they wear off.
- Ambient effects (beacons/conduits) and infinite effects are ignored by default so they don't spam you.
- Alerts are queue-aware: if more alerts fire than fit on screen, the rest wait briefly and then appear.
- Every alert re-arms after the situation recovers (armor repaired/swapped, effect reapplied, health healed a full heart above the threshold).
- Critical alerts pulse (can be turned off).

### Dynamic Island popup

- **Flush with the top edge**: default anchor is top-center with **0 px gap above** (`offsetY = 0`); top anchors sit at y = 0.
- **One morphing near-black pill**: it expands smoothly from a slim capsule into a rounded island of your chosen length and grows/shrinks row heights as alerts come and go.
- Up to 3 alerts by default (configurable 1–6) appear as clean rows inside the same island — no separate stacked cards and no wasted space between notifications.
- Each row has a tinted circular icon badge, title, colored detail text and a pill progress bar.
- Row content is packed towards the top of the row, leaving a dedicated lower band for the timing bar.
- Icons are mathematically centred in their badge: circles and the 16×16 item slot (or 18×18 effect sprite) share the exact same continuous centre.
- When the last alert leaves, the island collapses back into a small pill and fades out.
- **9 screen anchors** plus X/Y pixel offsets if you want it elsewhere.
- **Long ribbon mode**: island length 120–1200 px (capped to fit the screen at your overall scale), vertical scale 0.60×–2.00×, text scale 0.50×–1.25× and overall uniform scale 0.5×–2.0×.
- **Smaller text, longer pill**: text scale is independent of island size, so you can stretch it long and drop text to e.g. 0.75× so full alert lines fit without truncation.
- **Dynamic text sizing** (`Size text dynamically`): when ON, text resizes with the pill: `effective text scale = textScale × (length / 240) × heightScale` (clamped 0.35×–2.00×). When OFF, text stays fixed.
- **Content alignment** (`Left / Center / Right`): positions the icon + title + detail group inside the pill. Use **Center** in a long pill to center the notification around the island.
- **Button picker GUIs**: anchors, island style, alignment and all three sound selectors open a dedicated screen where you click the option you want (the current one is marked with `> ... <`).
- **Live style previews**: the Capsule vs Top panel picker shows a mini live preview above each select button rendered with your current colors, size and settings.
- **Two design styles** (Appearance → Banner Style → Island design style):
  - **Capsule** (default): the classic rounded pill all around.
  - **Top panel**: the dark fill extends all the way to the top edge of the screen, then sweeps inward through a smooth **concave neck transition**, rounds the bottom corners, and wraps a light edging around the outside contour. Curved edges are anti-aliased with sub-pixel coverage.
  - **Top panel top space**: 0–48 px of extra empty space above the info in Top panel style. Default is **0 = no extra gap**; set it to 16 px for extra neck breathing room.
  - In Top panel style the outer edging wraps the sides, concave neck and bottom only — there is **no border line along the top edge** touching the screen top.
- Show/hide item icons, timer/progress bars, rim/outer edging, morph animations and critical pulse/glow.
- Near-black background color + opacity (94% default) and separate accent colors for Warning, Critical and Info.

### Layout Editor

Open **Appearance → Position & Size → Open layout editor...** for a live preview. Everything can be tuned without leaving the editor.

| Button | Action |
|---|---|
| **Text − / Text +** | Base text scale ∓0.05× |
| **Len − / Len +** | Island length ∓10 px |
| **Height − / Height +** | Vertical scale ∓0.05× |
| **Scale − / Scale +** | Overall uniform scale ∓0.05× |
| **Style** | Switch Capsule ↔ Top panel live |
| **Align** | Cycle content alignment Left → Center → Right |
| **Dyn text** | Toggle dynamic text sizing |
| **Icons** | Toggle item/effect icons |
| **Bar** | Toggle timing bars |
| **Reset** | Top-center, 240 px, 1.0× height, 1.0× text, 1.0× scale, dynamic text off |
| **Done / Cancel** | Save the layout / restore everything as it was before opening |

| Input | Action |
|---|---|
| **Drag the island** | Move it anywhere (anchor + offsets update automatically) |
| **Drag the right-edge handle** | Make the island longer / shorter |
| **Drag the bottom-edge handle** | Scale it vertically |
| **Arrow keys** | Nudge position by 1 px |
| **Shift + ← / →** | Length ∓10 px |
| **Shift + ↑ / ↓** | Vertical scale ±0.05× |
| **`[` / `]`** | Text scale ∓0.05× |

The header lines show live length, height scale, effective text scale (marked `(dyn)` when dynamic), overall scale, style, alignment, dynamic-text state, icons and bar state. The island is always clamped to stay on-screen.

### First-run setup wizard

On a fresh install (no existing `config/notifx.json5`), NotifX stays **inactive** until setup is completed, and a local action-bar reminder tells you to press **Right Shift** to configure it. Opening settings (Right Shift or Mod Menu) for the first time starts the friendly **5-step setup wizard** instead of the full config:

1. **Welcome** — a short introduction to what the mod watches and that it is 100% client-side. `Skip for now` leaves setup incomplete.
2. **Playstyle preset** — one click fills sensible defaults: All-round PvP (Recommended), Crystal / Anchor PvP, Sword / Pot PvP, Essentials only, or **Custom...**. Clicking **Custom...** opens the custom preset picker GUI where every notification group has an On/Off switch; press Done there to keep your selection and continue.
3. **Notification groups** — a paged list (5 per page) of all 10 groups with a switch on the right and a plain-language line under each name explaining exactly when it triggers — e.g. *Shield disabled — An axe disables your shield and puts it on cooldown*.
4. **Style & sound** — live mini previews of **Capsule** and **Top panel** above their buttons. Toggle alert sounds, play a test sound and adjust volume.
5. **Done** — `Start using` closes and activates the mod; `Open settings` jumps straight into the full configuration.

Existing configs are migrated silently to "setup completed" so updating users are not forced through onboarding. Configs from the mod's previous name (`pvpsentinel.json5`) are copied once to `config/notifx.json5`, keeping all your settings. Replay the wizard anytime from **Alerts → Run setup wizard again...**.

### Notifications tuning tab

**Settings → Notifications → Open notification tuning...** opens a dedicated tuning studio:

- Left side: pageable list of all 17 notification types.
- Top right: live preview rendered with the real island renderer and your current layout/style.
- Editable fields, saved automatically as you type:
  - **Title** and **Detail** templates — empty uses the built-in text. Supports placeholders shown in each box's hint (for example `{effect}`, `{seconds}`, `{item}`, `{piece}`, `{percent}`, `{count}`, `{totems}`, `{hearts_text}`).
  - **Icon item** — any Minecraft item id (`golden_apple`, `minecraft:diamond_sword`, `totem_of_undying`, ...). Empty keeps the automatic icon, including real effect icons for potion notifications.
  - **Color** — custom accent hex `RRGGBB` (e.g. `FF8800`); empty uses the automatic severity color. The badge, text tint, progress bar and rim all use it.
  - **Notification: On / Off** — disable just this one notification. **Reset to default** clears all overrides for the selected type.
- Invalid icon ids or color values are shown in the status line and fall back to the automatic value until fixed.
- Overrides are stored under `notificationOverrides` in `config/notifx.json5` keyed by notification id.

### Sound

- Master sound toggle, loudness (0–100%) and pitch (0.5×–2.0×).
- Separate vanilla sound preset per severity (Warning / Critical / Info), including silence.
- 10 sound presets: Note Block Pling, Chime, Bell, Harp, Bass, Bit, Anvil Land, Level Up, XP Orb Pickup and UI Click.
- A **Play critical sound** test button in settings.
- Multiple alerts raised in the same tick are merged into one sound; sounds are rate-limited so they can't spam.

### Watched supplies editor

In **Alerts → Arrows, Inventory & Supplies → Watched supplies list**, click **Edit watched supplies...**:

- Quick-add buttons for Golden Apple, Ender Pearl, Arrows, End Crystal and Obsidian.
- Type any item id (`ender_pearl`, `minecraft:ender_pearl`, or `golden_apple=4` to choose the minimum).
- Adjust each minimum with `-` / `+`, remove items, and see your current inventory count.
- Settings save automatically.

### Controls

| Key | Action |
|---|---|
| **K** (rebindable in Controls → NotifX) | Pause / resume all alerts and sounds. Uses a local action-bar message only. |
| **Right Shift** (rebindable) | Open NotifX settings in-game when no other screen is open |
| **Mod Menu** | Settings → NotifX → Configure (Mod Menu is optional) |

The **Show sample alerts** button in settings applies your pending changes, closes settings and plays the full Dynamic Island expand/stack/collapse animation in-game.

## Dependencies

### Runtime

NotifX 2.1.1 ships one jar per Minecraft version family because Minecraft's rendering and input APIs changed between 26.2, 26.3 and 26.4.

| Dependency | Minecraft 26.2 | Minecraft 26.3 | Minecraft 26.4 / 26.4.1 | Required |
|---|---|---|---|---|
| **NotifX jar** | `notifx-2.1.1-mc26.2.jar` | `notifx-2.1.1-mc26.3.jar` | `notifx-2.1.1-mc26.4.jar` | Yes |
| **Minecraft: Java Edition** | 26.2 | 26.3 | 26.4 or 26.4.1 | Yes |
| **Fabric Loader** | 0.20.1 or newer | 0.19.5 or newer | 0.20.1 or newer | Yes |
| **Fabric API** | 0.161.2+26.2 or newer | 0.164.0+26.3 or newer (built with 0.170.0+26.3) | 0.170.0+26.4.1 or newer (built with 0.170.1+26.4.1) | Yes |
| **YetAnotherConfigLib (YACL)** | 3.9.7+26.2-fabric or newer (built with 3.9.12) | 3.9.7+26.3-fabric or newer (built with 3.9.12) | 3.9.12+26.4-fabric | Yes |
| **Mod Menu** | 20.0.5 or newer | 21.x | 22.0.0-rc.3 or newer | Optional |
| **Java** | 25 or newer | 25 or newer | 25 or newer | Yes |

Fabric API provides the HUD, key-mapping and lifecycle events; YACL provides the settings screens and config serialization; Mod Menu adds the Configure button on the Mods screen.

### Building

| Tool | Version |
|---|---|
| **Gradle** | 9.9.4 (via the included wrapper) |
| **Fabric Loom** | 1.20.2 |

## Installation

> Pick the jar matching your Minecraft version. There is no single universal jar across all 26.x versions because the underlying APIs are not binary-compatible.

1. Install **Fabric** for your Minecraft version (Java 25 required for Minecraft 26.x).
2. Download the matching jar from the [Releases page](../../releases/latest) — or [build it yourself](#building-from-source):
   - **Minecraft 26.2:** `notifx-2.1.1-mc26.2.jar`
   - **Minecraft 26.3:** `notifx-2.1.1-mc26.3.jar`
   - **Minecraft 26.4 / 26.4.1:** `notifx-2.1.1-mc26.4.jar`
3. Put these in your `mods` folder:
   - the matching `notifx-2.1.1-mc<version>.jar`
   - **Fabric API** for your Minecraft version (see the table above)
   - **YetAnotherConfigLib (YACL)** for your Minecraft version (see the table above)
   - **Mod Menu** for your Minecraft version (optional)
4. Remove any older `notifx-*.jar` or `pvpsentinel-*.jar` first.

No server installation is needed. It works on vanilla servers, Realms and modded servers.

## Configuration

Settings are saved in `config/notifx.json5` (with comments). You can use the in-game GUI or edit the file while the game is closed.

- **Right Shift** opens settings in-game; **K** pauses/resumes alerts.
- A fresh install starts with the setup wizard and keeps alerts inactive until setup is completed.
- The previous `config/pvpsentinel.json5` is copied once to `config/notifx.json5` automatically.

## Building from source

Requires **JDK 25**. Clone the repository from GitHub, then from the repository root build a target:

```bash
./gradlew clean build -Ptarget=26.4   # Minecraft 26.4 and 26.4.1 (default)
./gradlew clean build -Ptarget=26.3   # Minecraft 26.3
./gradlew clean build -Ptarget=26.2   # Minecraft 26.2
```

The jars are written to `build/libs/`:

- `notifx-2.1.1-mc26.4.jar` — Minecraft 26.4 / 26.4.1
- `notifx-2.1.1-mc26.3.jar` — Minecraft 26.3
- `notifx-2.1.1-mc26.2.jar` — Minecraft 26.2

To build all three targets at once:

```bash
./scripts/build-all.sh
```

The release jars are collected in `build/release/`. Per-target dependency versions live in `versions/<target>.properties`.

To launch the development client for a specific target:

```bash
./gradlew runClient -Ptarget=26.4
```

## Project structure

| Path | Contents |
|---|---|
| `src/client/java/com/notifx/alert/` | Notification types, trigger engine, potion-source tracking and alert queue manager |
| `src/client/java/com/notifx/config/` | YACL config, settings tabs, setup wizard, layout editor, supplies editor, picker GUIs and notification tuning |
| `src/client/java/com/notifx/hud/` | Dynamic Island renderer, concave-neck geometry, layout and preview rendering |
| `src/client/java/com/notifx/mixin/` | Passive client mixin observing the vanilla totem-pop entity event |
| `src/client/java/com/notifx/sound/` | Local sound playback |
| `src/client/java/com/notifx/integration/` | Optional Mod Menu integration |
| `src/compat/26.2/java/` | Screen, mouse-button and sound adapters for Minecraft 26.2 |
| `src/compat/26.3/java/` | Screen, mouse-button and sound adapters for Minecraft 26.3 |
| `src/compat/26.4/java/` | Screen, mouse-button and sound adapters for Minecraft 26.4+ |
| `versions/` | Per-target Minecraft, Fabric API, YACL and Mod Menu versions and mod dependency ranges |
| `scripts/` | Helper scripts such as `build-all.sh` |
| `branding/` | Pixel logo generator, banner generator and logo exports |
| `docs/` | README screenshots, banner and the manual testing guide |

## Testing

See **[docs/TESTING.md](docs/TESTING.md)** for a quick in-game test for every alert: commands, expected notifications, totem-pop behaviour, potion source checks and cleanup commands.

## Notes and compatibility

- Built for **Minecraft: Java Edition** with **Fabric**. NotifX 2.1.1 supports **Minecraft 26.2, 26.3, 26.4 and 26.4.1** with matching per-version jars, using the unobfuscated 26.x codebase, Fabric API's HUD/key-mapping/lifecycle events and YACL config screens. Support for more Minecraft versions can be added in future updates.
- Purely informational: no aim assist, no automation, no auto-eating, no auto-totem, no movement changes and no game-state modification. It reads only your own client-visible player state and draws HUD banners. Check individual server rules, as some servers restrict HUD mods.
- Mod id: `notifx` · Java package: `com.notifx` · Current version: `2.1.1`
- Contributions, bug reports and ideas are welcome via [GitHub Issues](../../issues) and pull requests. This is a small hobby project, so responses may take a while.

## License

Released under the **MIT License** — see [LICENSE](LICENSE).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
