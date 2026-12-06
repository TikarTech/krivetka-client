# KRIVETKA CLIENT

Visual client mod for **Minecraft Java 1.21.11**, built on **Fabric** (Loader 0.20.1, Fabric API 0.141.6+1.21.11, Yarn 1.21.11+build.6, Loom 1.14.10, Java 21).

Visual / QoL only: no auto-attack, no anti-cheat bypass. The two inventory helpers (AutoSwap, Totem Slot Selector) work in singleplayer by default and only on servers if you explicitly enable "Allow on servers". Accounts are offline-only (no Microsoft login).

## Installation (player)
1. Install Fabric Loader for 1.21.11 (https://fabricmc.net/use/installer/).
2. Put `krivetka-client-2.2.0.jar` and **Fabric API** (0.141.x for 1.21.11) into `.minecraft/mods`.
3. Launch the "fabric-loader-1.21.11" profile.

Default keys: **Right Shift** – ClickGUI, **Right Ctrl** – HUD editor, **C** (hold) – zoom (mouse wheel adjusts), **Esc** – KRIVETKA pause menu. All keys can be rebound in the ClickGUI (click the key chip; Esc cancels, Delete/Backspace clears; right-click clears).

## Build from source
Requirements: JDK 21 (Gradle 9.2.1 is fetched by the wrapper).

```bash
./gradlew build                     # -> build/libs/krivetka-client-2.2.0.jar
./gradlew runClient                 # dev client
./gradlew runClientGameTest         # automated in-game tests (clean dir every time)
./gradlew runClientGameTestPersist  # same tests in a persistent dir; run twice = restart/persistence check
```
On Linux without a GPU: `Xvfb :99 &` + Mesa, then `DISPLAY=:99 ./gradlew runClientGameTest`.

## Files on disk
`config/krivetka/client.json` (active state), `config/krivetka/profiles/<name>.json` (configs), `config/krivetka/accounts.json` (offline profiles), `config/krivetka/fonts/` (your own .ttf/.otf fonts for Custom Font). 1.1.0 configs load unchanged; new settings get defaults.
Writes are atomic (temp file + move). A corrupted file is renamed to `*.corrupt-<timestamp>` and defaults are used; the client never crashes because of a config.

## New in 2.2.0
- **Interface:** Interface Fonts (10 bundled OFL fonts with Cyrillic + your own TTF/OTF, weight, size, live preview), HUD blur, text colour editor, client palettes (KRIVETKA ORIGINAL / DARK / LIGHT, "Change client colour", saved schemes, revert), ClickGUI shrimp opening animation, **▶ Preview 10 s** button for every module (Modern ClickGUI), full **Russian interface** (≈3300 strings, Interface → ClickGUI → Client language, Auto follows Minecraft).
- **Client control:** "Disable all functions" (with confirmation, one click to bring everything back) and **Self-Destruct** (hides the whole client, shows a local recovery code KRV-XXX-XXX; typing it in chat restores all settings; nothing is sent to the server).
- **Main menu & loading:** 14 animated GLSL backgrounds, MP4/MKV/MOV/AVI/WEBM video backgrounds (FFmpeg), background gallery, WEBP images, MP3 music, "Shrimp Space" loading screen with an FPS limit while loading (default 30) so the CPU loads the world faster.
- **HUD:** Dynamic Island (Windows media: Spotify, Yandex Music, browser — title, artist, cover, progress, play/pause/next), custom hotbar (6 styles), Food Info (AppleSkin-like saturation/exhaustion/food preview).
- **World & visuals:** Weather FX (better rain, blizzard, snow piling up on blocks and melting), fireflies/fairies/motes, glowing sky particles, 8 shader skyboxes, block highlight Glow/Neon/Corners/Gradient + inventory item highlight, Block Waves/Shockwave jump circles, held item visuals (Glow, Metallic, Cosmic, Semi-transparent hands and items), extended hurt camera, **Impact FX** (death spirits Ghost/Angel/Shrimp soul, explosions by distance with flash, shockwave, debris and smoke, landing smoke, shrimp particles).
- **Sound Studio:** 12 events (interface, menu open, module on/off, info, warning, alert, hit, crit, totem, pickup, join) × 30 sounds or your own MP3/OGG/WAV, per-event volume/pitch/preview/reset, category volumes, import folder.
- **Cosmetics:** +70 KRIVETKA-exclusive shrimp cosmetics (catalog ≈ 284).
- **Fake Player:** a client-only training bot (your skin and gear, stand/look/spin/circle/strafe/mirror, infinite HP, damage/crit/knockback statistics). Attacks on it are never sent to the server.
- **Integrations (own implementations, no code from those mods):** Dynamic Lights (LambDynamicLights-like: held/dropped light sources and burning entities light the terrain), Entity Culling (entities hidden behind blocks are not rendered, far decorations limit), Better Animations (NotEnoughAnimations-like eating/drinking/torch/map poses), Item Browser (JEI/REI-like list of every item with search, @mod filter, details, recipe counts, creative give). Sodium, Iris, Continuity, FerriteCore and similar mods are installed separately with one click in the Mod Manager.

## New in 2.1.0 — Ultimate Cosmetic System
214 cosmetics in 17 categories, all drawn by KRIVETKA's own renderer with original textures (generated for this project; nothing copied from other clients):
wings, auras, rings & spheres, ambient particles, trails, movement effects, jump & landing, spawn & despawn, hit effects, weapon & item effects, head accessories, masks & decor, capes (incl. 3 animated and your own PNG), halos & symbols, magic & energy, animated companions and the KRIVETKA showcase category. 28 items are KRIVETKA exclusives (Krevetych the shrimp pet, Ember / Shrimp-fin / Coral wings, Krill Galaxy, Golden Shrimp Idol, Red Tide, Plasma Crown, ...).

- **Parameters per cosmetic:** colour variants, 2 colours + palette (solid, gradient, pulse, rainbow, theme, astolfo), size, speed, intensity, opacity, distance/radius, frequency, X/Y/Z offset, rotation (CW / CCW / swing / off), glow, toggles for individual parts, reset.
- **Combining:** any number of cosmetics (up to 32) at once; items with the same slot (two pairs of wings, two hats, two capes, two pets ...) replace each other, items in the same area (e.g. two auras) are allowed with an overlap warning; render order and visibility can be changed; looks can be saved as sets; 17 ready-made kits (12 themed + 5 KRIVETKA kits), apply or merge.
- **Cosmetic Studio** (Tools → Cosmetic Studio): catalog with categories, search, favourites, live animated thumbnails, rotatable/zoomable preview with your real character (or a mannequin in the menu), quick wear/remove (double-click / right-click), "My look" combination editor with the parameter editor, kits & saved sets, settings and statistics. Fits a 427×240 GUI.
- **Performance:** lite mode, particle limit, render distance, far players use lite automatically, hide your own cosmetics, effects in first person on/off. Cosmetics never change hitboxes, movement or combat.
- 2.0 cosmetic settings (wings/halo/aura/orbit/rings/cape) are migrated to the new catalog automatically.

## New in 2.0.0
All features are real, saved in the config and work without fake data. 1.2.0 configs load unchanged (new settings get defaults).

**Interface:** ClickGUI 2.0 (new style; the classic one is still available: ClickGUI → Style), favourites ★, search and "recent"; Tools hub (ClickGUI/pause menu) with Theme Studio (accent colours, panels, effects, backgrounds, interface scale, saved themes), Config Manager (profiles, import/export, automatic backups, folder sync), Keybind Manager (all binds, conflicts), Notification Center, Quick Settings, Profile card, Crosshair Editor, HUD Editor, Widget Studio, Cosmetic Studio, Screenshot Manager, World Markers, Fonts (TTF/OTF import with Cyrillic check), Replay Camera, Radial Menu editor, Crafting Assistant, Chat History, Mod Manager. Main menu with background music, custom loading screens, vanilla GUI restyle (buttons/sliders), Tab 2.0, Boss bar editor, custom scoreboard, performance mode, module profiles/presets, HUD presets, custom notifications and sounds.

**HUD:** row groups with separators (line, |, /, •, space, custom), shared background, split; elements still at their default spot are packed automatically so they do not overlap (moved elements are never touched). New elements: Keystrokes, CPS, Item Preview, Cooldowns, Clock & Weather, Scoreboard, MiniMap, Network diagnostics, Block Inspector, Combo, Enemy Armor, Stopwatch, Loot Tracker, Death info, Audio Visualizer, Potion HUD with icons, Armor status, Server info, 8 Widget Studio widgets.

**World / effects:** Block highlight, block break effects, environment particles, item effects, item physics, skybox, portal effects, world border, underwater vision, Full Bright (custom/max, per dimension, auto on join, hotkey), chat bubbles, totem pop, damage numbers, crit effects, low-health warning, damage direction, projectile warning, kill sounds, target tracker, TNT timer, trajectories, death recovery marker, camera controller, photo mode, cosmetics.

**Utility:** Chat 2.0 (tabs, filters, highlights, timestamps, stacking, searchable history), command assistant, trade assistant, container & shulker preview, advanced tooltips, item overlay editor (durability bar / count / cooldown), inventory organizer (Sort / Stack), durability alerts, fishing assistant, radial menu (modules, commands, chat, items).

**Mod Manager:** catalog search (Modrinth), opens the download page, waits for the file ("Ожидание файла..."; after 5 s "Указать файл мода"), validates the jar (Fabric, Minecraft version, dependencies, duplicates) and installs it: `Мод "{name}" успешно установлен!`. Mods are loaded after a game restart.

## New in 1.2.0
- **HUD Editor 2.0**: element & group list panel at the top-left (drag its header to move it, arrow collapses it; checkbox = on/off, click = select, Ctrl/Shift+click = multi-select), inspector next to it: 9-point **anchor** grid + Free, Size, background opacity, element opacity, corner radius, Background / Blur / Shadow / Border / Accent labels, font per element (Theme / Client / Client Bold / Minecraft), text & panel colour presets (full pickers via "Settings"), Reset, Hide. Canvas: drag (anchored elements keep their offset from the anchor), corner-drag / wheel resize, arrows nudge (Shift = 5 px), Delete hides, Ctrl+G groups.
- **HUD Groups**: merge selected elements into one panel (Group selected), reorder members (▲▼), remove a member, separators on/off, Split group. Group style = first member. Groups are saved in the config.
- **HUD per-element style**: size, text colour, panel colour, opacity, frosted **blur** behind the panel (one shared downscaled capture per frame, radius/quality in HUD Editor module), font, shadow, border.
- **New HUD elements**: Target Info (name, head or 3D model, animated health bar, armour, distance, held items; source: attacked / looked-at), Last Damage Distance (distance & name of what hit you, live or frozen, fade), Client Name (title/subtitle text, version, styles, animated gradient), Logo (shrimp icon + word-mark, animations), Nickname (head, label, alias, ping).
- **Custom Font** (Interface): replaces the Minecraft font everywhere (chat, menus, tooltips, signs, nametags) with Inter, Noto Sans, Liberation Sans / Serif / Mono or any .ttf/.otf from `config/krivetka/fonts`; weight, size, antialiasing (Off/Auto/High), baseline offset. Cyrillic supported; missing glyphs fall back to the vanilla font. Disabling restores vanilla instantly.
- **Swing Animation** rewritten: Smooth / Slash / Stab / Chop / Spin / Wave / Vanilla keyframe styles with Intensity, Speed, Smoothness and "only weapons" (visual only).
- **Zoom**: factor, smooth animation with speed and smoothness, mouse-wheel zoom while held, lower sensitivity while zoomed.
- **Hitboxes**, **Attack Range** (reach ring + highlight of entities in reach), **Motion Blur** (intensity, duration, quality, only while turning).
- **AutoSwap** (totem to off-hand always / at low health with restore, replace almost broken tools) and **Totem Slot Selector** (select a hotbar totem at low health or on a dangerous fall, switch back).
- **UI Animations**: inventory/container open (Scale / Slide / Pop) and close animation, chat input slide, tab list slide/fade; speed and on/off per part.
- **Pause menu**: themed KRIVETKA menu instead of the vanilla Game Menu (Back to game, Advancements, Statistics, Options, Client settings, Open to LAN, Player Reporting, Save & Quit / Disconnect, Quit game) with a session card. F3+Esc still pauses without a menu.
- **Inventory watermark**: logo + text on inventory screens (text, position, scale, opacity, version, gradient).
- **UI fixes**: notifications no longer cover the Accounts/profile panels (bottom-right in game, compact one-liners in menus, below the profile card on the main menu; position setting), text fields draw with the client font (caret and selection match), HUD elements move out of the way of vanilla advancement/recipe toasts.

## Features (1.0–1.1)
- **Main menu**: Singleplayer / Multiplayer / Accounts / Settings / Mods / Quit, logo, active profile card with skin, version line, layout (Left/Center/Right), background (Gradient/Panorama/Solid, colours), floating particles, intro animation, "Vanilla menu" switch (a "KRIVETKA menu" button on the vanilla title screen switches back).
- **Accounts (offline)**: add (name validation 3–16 chars `[A-Za-z0-9_]`, duplicates rejected), label, rename, delete with confirmation, select, last profile remembered across restarts, "Launcher account" entry to go back to the original session. A clear message is shown when a server rejects an offline profile (online-mode server).
- **ClickGUI**: categories Combat Visuals / Player / World / HUD / Animations / Particles / Interface / Misc, search, toggles, sliders (drag, scroll, right-click reset), dropdowns, colour pickers (saturation/value square, hue and alpha bars), keybinds with conflict warnings, expandable module cards, movable and resizable window (persisted), theme accent.
- **HUD editor**: drag, snap to grid / centre (Shift = free), corner-drag or scroll to resize, right-click inspector, enable/disable list, reset layout. Elements: FPS, coordinates (+Nether), direction, speed, biome, server info, nickname, clock, armour, held items, status effects, health & hunger.
- **Visual modules**: ESP outlines (glow outline, colour per type: players / hostile / passive / items, range; servers only if "Allow on servers" is enabled), nametags (name, distance, health as number / bar / hearts), hit effects, no hurt-cam, fullbright, fog, atmosphere tint, time changer, weather (client side), clouds, particles (amount 0–3x, size, tint/rainbow), trails, hand view (position/scale/rotation), swing speed, camera bob, zoom, enchantment glint (hide, or force on all items), notifications.
- **World effects (1.1)** – own renderer and particle engine (glow sprites, additive blending, gradients), not vanilla particles:
  - *Jump Circle*: Glow / Ring / Double / Pulse / Soft, radius, thickness, duration, flowing gradient, on landing, other players.
  - *Trails*: gradient Ribbon with glowing edge / glowing Line / Particles; length, height, width, opacity; first person and other players.
  - *Hit Effects*: bursts of Orbs / Stars / Hearts / Sparks / Snow / Bloom / Mixed with physics (gravity, drag, bounce off blocks), glow, hit flash; old vanilla particles kept as the "Vanilla" style.
  - *Target ESP*: Ghosts (three orbiting comets), Circle (sliding ring with a glowing wall), Marker (spinning glyph) on the entity you attack; timeout.
  - *China Hat*: gradient cone with glowing rim. *Ambient Particles*: Fireflies / Snowfall / Stars / Hearts / Aura.
  - Colour schemes for every effect: Theme gradient, Rainbow, Astolfo, Custom.
- **Swing Animation**: Vanilla, Smooth, Slide, Spin, Push, Exhibition, Swank, Down; strength, duration, "only weapons".
- **Design (1.1)**: SDF-rendered rounded panels (smooth anti-aliased corners at any GUI scale), soft shadows and accent glow, gradient toggles and round slider knobs, Inter font (OFL) with a Minecraft-font fallback option, background blur behind client menus. Theme settings: accent colours, panel colour/transparency, corner radius (0–14), font, blur on/off + strength, background dim, glow, shadows, animation speed.
- **Configs**: multiple named configs, save/load/delete/reset, corruption check.
- **i18n**: English UI; `ru_ru.json` has categories and all module names.

## Not implemented / limitations
- 2.1: cosmetics are visual and client-side only. Other players see them only if they run a compatible cosmetics component; KRIVETKA 2.1 does not include a cosmetics server or network sync, so on normal servers nobody else sees your look. "Mirror mine (local)" only draws your look on other players on your own screen.
- 2.1: capes use the vanilla cape model; all other cosmetics are drawn by KRIVETKA's effect renderer (the companions, hats and masks are simple block models, not imported 3D models). The custom image cape is shown to you only.
- 2.1: the studio preview simulates walking/jumping/hits for event effects; in the world they react to your real movement. Remote players' hits are detected from their arm swing.
- 2.2: Dynamic Island media controls use Windows media controls (SMTC) and work only on Windows; video backgrounds need FFmpeg installed (path can be set in settings); animated WEBP shows the first frame only.
- 2.2: held item / hand visuals use a screen-space mask of the first-person layer, so edges are an approximation; the exhaustion bar uses client-side values that the server does not sync exactly.
- 2.2: shader skyboxes blend into vanilla fog with a horizon fade, not a full sky replacement for every dimension/mod.
- 2.2: Fake Player exists only on your client (the server and other players never see it); explosions are detected from the explosion packet.
- 2.2: Dynamic Lights works with the vanilla/Fabric (Indigo) chunk renderer; with Sodium installed use LambDynamicLights instead. Entity Culling uses cached raycasts (a fast-moving mob may pop in a few ticks late). Better Animations only changes third-person arm poses.
- 2.2: the Module Preview button is available in the Modern ClickGUI only.
- 2.0: cosmetics are client-side only (other players do not see them). Settings sync works through a folder you choose (e.g. a cloud-drive folder), not through a KRIVETKA server.
- 2.0: server TPS is estimated from world-time packets; packet loss cannot be measured by a client. Replay Camera records and plays camera paths, not full world replays.
- 2.0: the mod catalog needs internet (an offline list of popular mods is shown otherwise); installed mods load after restart.
- 2.0: Crafting Assistant lists only recipes unlocked in your recipe book; the Ender chest preview shows the contents from the last time you opened it.
- 2.0: Fishing assistant alerts you but never reels in automatically; radial-menu item use and the inventory organizer use normal key presses/clicks.
- 2.0: on a very small GUI (high GUI scale) with every HUD element enabled there is not enough room; the remaining elements are placed where they overlap least.
- Health bars are drawn as text-style bars in nametags, not as separate 3D world objects.
- Glint can be hidden or forced on, but not recoloured.
- Sky colour is changed only through fog/atmosphere tint.
- 2.2: the Russian translation covers the client UI strings; a few texts built from several parts (counters, units) may stay partly English.
- Motion blur is a frame-accumulation effect of the 3D scene (the hand is included, the HUD is not); it costs one full-screen copy per frame.
- Close animations are drawn as a scaled snapshot of the container without a fade of the item icons (Minecraft item rendering has no alpha).
- HUD blur samples the world behind the element (not other HUD elements or chat).
- AutoSwap / Totem selector use normal inventory clicks; on servers they are off unless "Allow on servers" is enabled and may be against a server's rules.
- Custom fonts: only TrueType/OpenType outlines; colour emoji fonts are not supported.
- Blur uses the vanilla blur pass (strength 1–10); it is one pass per frame, so nested client screens share it.
- World effects use their own render pipelines; they were tested with software OpenGL (Mesa llvmpipe), not on every GPU/driver or together with Sodium/Iris.
