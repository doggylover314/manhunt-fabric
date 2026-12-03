# Manhunt (Fabric, server-side) - SPEC

## 1. Target and constraints
- Minecraft Java **26.3**, Fabric Loader + Fabric API. Must be easy to port to 26.4 later (keep version-specific code small and isolated).
- **Server-side only.** Vanilla clients (with no mods) must be able to join and use everything. No client mod, no resource pack.
- **Do not change vanilla mechanics** (no gameplay mixins beyond what the features below need). Light on CPU/RAM: no per-tick work that scales badly; compass/HUD updates at most once per second (20 ticks).
- Runs behind a Velocity proxy (FabricProxy-Lite on the server); the mod must not depend on online-mode UUIDs. Some players are offline-mode (cracked).
- Only add libraries that are necessary and server-side-safe (e.g. `fabric-permissions-api` for permission checks; a Fantasy-style runtime-world library is allowed if it supports 26.3, otherwise do world handling yourself). Verify every library version actually exists for 26.3 before using it. **Never invent APIs or version numbers**; check fabricmc.net/develop, Maven metadata or library sources.
- Java version: whatever Minecraft 26.3 requires (check). JDK 25 is installed on the build machine (`javac` available).
- Mod id `manhunt`, package `net.reysen.manhunt`. License MIT. No em-dashes in any player-facing text or docs.

## 2. Roles and phases
Roles: **Runner**, **Hunter**, **Spectator** (default role for new players: Hunter).
Phases: `LOBBY` -> `STARTING` (world generation) -> `HEADSTART` -> `RUNNING` -> `ENDED` -> back to `LOBBY` (only when host clicks "Back to lobby").

## 3. Lobby
- A small void "lobby" world (dimension) with a floating platform built by the mod (e.g. 11x11 of a nice block plus a few decorative blocks). Players spawn there in Adventure mode, no hunger/damage.
- On join during LOBBY: give a hotbar item. Host and admins: Nether Star "Manhunt Settings" (opens the settings GUI). Others: a "Pick role" item (opens a role-picker menu). Items cannot be dropped or moved out of the slot.
- `/manhunt` opens the settings GUI (host/admin) or role picker (others). Subcommands: `/manhunt start`, `/manhunt stop`, `/manhunt lobby` (host/admin only), `/manhunt host <player>` (host/admin).

## 4. Permissions and host
- Admin = permission `manhunt.admin` via fabric-permissions-api, falling back to op level 2.
- The first player to join the server becomes **host**. If the host leaves, host passes to the longest-online remaining player. Host can be handed over in the GUI (player heads page) or `/manhunt host`.
- Host and admins can change settings and start/stop games. Others can only pick their own role (if role mode allows).

## 5. Settings (all set in the GUI, persisted to `config/manhunt.json` between restarts)
| Setting | Values | Default |
|---|---|---|
| Role assignment mode | Host assigns / Players pick (host can override and lock) / Random with runner count | Host assigns |
| Random runner count | 1..(players-1) | 1 |
| Runner goal | Kill Ender Dragon / Enter the End / Survive time limit / Obtain item | Kill Ender Dragon |
| Time limit (for Survive goal) | 5..240 min, step 5 | 60 |
| Goal item (for Obtain item goal) | any item id, typed in a dialog, validated | minecraft:blaze_rod |
| Tracking compass | on/off | on |
| Compass holders | All hunters, or N (1..hunter count) | All |
| Compass holder selection | Random each game, host can override by hand-picking in GUI | Random |
| Runner lives | 1..10 | 1 |
| Runner keep inventory | on/off | on |
| Hunter respawn timer | 0..120 s, step 5 | 10 |
| Head start (hunters frozen) | 0..300 s, step 5 | 30 |
| Runner glow pulse | off, or every N min (1..30) for M s (3..30) | off |
| Difficulty | Peaceful/Easy/Normal/Hard | Normal |
| Seed | Random, or typed in a dialog (number or text, like vanilla), plus "reuse last seed" button | Random |

## 6. GUI
- **Chest menus** (vanilla generic container screens, 6 rows) for everything, plus **vanilla dialogs** (the data-driven dialog feature, check its 26.3 API) only for text input: seed and goal item. If dialogs prove unreliable, fall back to an anvil rename screen and note it in the README.
- Polished and simple: gray stained glass pane filler, consistent icons, item names in color, lore lines explaining each option and its current value, click sounds (UI button click), no italic lore. Left click = increase / next, right click = decrease / previous, shift-click = bigger step. Show the current value in the item name.
- Pages: **Main** (icons: Roles, Goal, Compass, Lives and Respawn, Timers, World, Extras, plus a big green "Start game" and red "Stop game"/"Back to lobby" depending on phase), and one sub-page per icon with a "Back" button. Roles page shows player heads; click cycles Runner/Hunter/Spectator; also used to hand-pick compass holders and to transfer host.
- Players must never be able to take items out of any menu (handle shift-click, number keys, drag, double-click collect, offhand swap).
- Role picker (non-host): three items Runner/Hunter/Spectator; disabled with an explanation when role mode is not "Players pick" or roles are locked.

## 7. Game start
1. Validate: at least 1 runner and 1 hunter; otherwise show a clear message.
2. Generate a **fresh overworld, Nether and End** for this game with the chosen seed (random if unset). The previous game's worlds are deleted when the next game starts or on server stop (never delete the lobby). Portals must link inside the game's dimension set (game overworld <-> game Nether, game End). Dragon fight must work in the game End.
3. Show progress to players during generation (action bar or boss bar "Generating world...").
4. Teleport everyone with a role (not spectators) to the game world spawn; same spot for everyone. Clear inventories, reset health/food/XP/effects/advancements recipes not needed. Spectators go there in Spectator mode.
5. Set difficulty. Apply team colors. Give compasses.
6. HEADSTART: hunters frozen in place (cannot move, but not blinded, can look around), invulnerable, cannot interact; countdown shown in title/action bar to everyone. Runners free. Then RUNNING.

## 8. During the game
- **Teams**: vanilla scoreboard teams: Runners (green), Hunters (red), Spectators (gray). Names colored in tab list and above heads. Friendly fire: vanilla default (on).
- **Sidebar** (vanilla scoreboard objective): game time, goal, runner lives per runner, players left. Update once per second.
- **Boss bar**: time limit countdown, only when goal is Survive time limit.
- **Locator bar**: runners must not appear on hunters' (or spectators') locator bar; runners still see their runner teammates; hunters see each other normally. Find the correct 26.3 mechanism (waypoint transmit/receive attributes, gamerule, or the waypoint packet path) and verify.
- **Compass**: holders get a lodestone-style tracking compass (unbreakable, cannot be dropped, moved into containers, or lost on death; restored on respawn). It points at the target runner, updated every second. Right-click cycles target through online runners (message in action bar "Tracking: <name>"). If the target is in a different dimension from the hunter, the compass **spins randomly** (vanilla behavior of a compass with no valid target in that dimension; verify how to achieve it on 26.3, e.g. removing the lodestone target component). If compass holders are fewer than all hunters, pick randomly at start unless host hand-picked; if a holder disconnects, give a compass to another online hunter without one.
- **Runner death**: lose one life. With lives left: respawn normally (bed/anchor or world spawn of the game world), keep inventory if setting on (only runners), lives shown in sidebar, announce in chat. **When any runner loses their last life, the game ends and hunters win.**
- **Hunter death**: drops items normally (vanilla). Hunter goes into a waiting state for the respawn timer: Spectator mode, **locked at the death spot (cannot move), screen blinded (Blindness or Darkness effect), big countdown on screen (title)**. Then respawn normally (bed or game spawn) in Survival, compass returned. Timer 0 = instant normal respawn.
- **Glow pulse**: if enabled, every N minutes all runners glow for M seconds; announce "Runners revealed!".
- **Disconnects**: game keeps running; rejoining players keep role, lives and position. If all runners are offline for 5 continuous minutes, hunters win. Players joining mid-game who had no role become spectators.
- **Win checks**: Dragon killed (game End dragon) / any runner enters the game End / time limit reached with runners still alive / any runner obtains the goal item (inventory pickup, crafting, or any way it enters their inventory) -> runners win.

## 9. Game end
- Title to everyone ("Runners win!" / "Hunters win!") with a sound, and a chat summary: duration, goal, runner deaths, hunter deaths, who scored the winning event.
- Everyone stays in the finished world and keeps playing freely in their current game mode; compass, lives and timers stop. Host gets the settings item; GUI main page shows "Back to lobby". Clicking it teleports everyone to the lobby, phase LOBBY, clears inventories, and marks game worlds for deletion.

## 10. Robustness
- Server restart during a game: game is cancelled cleanly, players land in the lobby on next join, stale game worlds are deleted.
- No console errors or stack traces in normal play. No per-tick allocations in hot paths.
- All player-facing text in one place (a `Messages` class or lang file) for easy edits.

## 11. Build, test and deliverables
- Gradle project with the Fabric Loom template for 26.3. `./gradlew build` produces `build/libs/manhunt-<version>.jar`.
- **Local test**: set up a Fabric 26.3 dedicated server in `run/` or a separate test folder (not committed), install the jar plus Fabric API, start it headless, confirm it boots with the mod loaded and no errors, lobby world created, `/manhunt` command registered. Use the server console (stdin) to exercise what you can (e.g. start a game with fake config, stop it). Anything that needs a real client must be listed in README "Manual test checklist".
- Unit tests for pure logic (settings clamping, role assignment, compass holder selection, win/lose rules) where practical.
- README.md: what it does, install (server-side, Fabric API required), commands, permissions, settings table, manual test checklist, how to port to 26.4.
- Commit to the repo's default branch `main` with clear messages. Never create or push a branch starting with `claude/`. No pull requests.
