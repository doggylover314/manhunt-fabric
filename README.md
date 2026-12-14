# Manhunt (Fabric, server-side)

A Manhunt minigame for Minecraft Java 26.4. Runners try to beat the game (or reach another goal) while hunters chase them with a tracking compass. Everything runs on the server: players join with a plain vanilla client, no client mod and no resource pack. Settings live in a chest-menu GUI, and the two text inputs (seed and goal item) use vanilla dialogs.

Each game gets a fresh overworld, Nether and End generated at runtime (optionally from a chosen seed). Between games everyone waits on a small floating platform in a void lobby dimension. Vanilla mechanics are left alone apart from the few hooks the features need (listed under [Mixins](#mixins)).

## Versions

| Component | Version | Source |
|---|---|---|
| Minecraft | 26.4 | meta.fabricmc.net game versions |
| Java | 25 | required by 26.x (fabricmc.net template) |
| Fabric Loader | 0.20.1 | meta.fabricmc.net, latest stable |
| Fabric API | 0.169.4+26.4 | maven.fabricmc.net, the 26.4 release build (not `+26.4.1`) |
| Fabric Loom | 1.19.7 (`net.fabricmc.fabric-loom`, non-remapping) | maven.fabricmc.net, latest 1.19 release; Fabric's 26.4 example mod is also on 1.19 |
| Gradle | 9.8.2 (wrapper) | fabricmc.net template |
| Fantasy | 0.8.5+26.4 (bundled) | maven.nucleoid.xyz, runtime dimensions |
| fabric-permissions-api | 0.7.2 (bundled) | Maven Central, latest; declares `minecraft >=26.1`. `manhunt.admin` permission |
| JUnit | 6.1.3 (tests only) | Maven Central |

## Install

1. Run a Fabric 26.4 dedicated server (Fabric Loader 0.20.1 or newer).
2. Put `manhunt-<version>.jar` and Fabric API into `mods/`. Fantasy and fabric-permissions-api are bundled inside the jar, so nothing else is needed.
3. Start the server. The lobby dimension (`manhunt:lobby`) is created on first start and the world spawn is moved onto its platform, so new players appear there.

The mod is marked `"environment": "server"` and does nothing on a client.

Behind Velocity with FabricProxy-Lite it works the same way. Players are tracked by whatever UUID the server gives them, so offline-mode (cracked) players are fine.

Build from source with `./gradlew build`; the jar ends up in `build/libs/manhunt-<version>.jar`.

## How a game works

- **Roles:** Runner, Hunter, Spectator. New players default to Hunter.
- **Phases:** `LOBBY` -> `STARTING` (world generation) -> `HEADSTART` -> `RUNNING` -> `ENDED` -> back to `LOBBY` when the host clicks "Back to lobby".
- **Lobby:** adventure mode, no damage, no hunger (the lobby is Peaceful), falling off the platform puts you back on it. The host and admins hold a Nether Star "Manhunt Settings", everyone else a "Pick role" name tag. Neither item can be dropped or moved.
- **Start:** needs at least one runner and one hunter. A fresh overworld, Nether and End are created with the chosen seed (random if empty). A boss bar shows "Generating world..." while the spawn area loads, then everyone with a role is teleported to the same spawn point with a cleared inventory, ender chest, XP, effects and advancements. Spectators arrive in spectator mode.
- **Head start:** hunters are frozen (movement and jump attributes set to zero, adventure mode, invulnerable, all interaction blocked) while a countdown runs in the action bar and title. Runners move freely.
- **During the game:** team colors (runners green, hunters red, spectators gray), a sidebar with time, goal, lives per runner and players left, a boss bar countdown for the Survive goal, the tracking compass, runner lives, hunter respawn timer and the optional glow pulse.
- **End:** a title and sound for everyone plus a chat summary (result, winning event, duration, goal, runner deaths, hunter deaths, seed). Players stay in the finished world and keep playing; compasses are taken away, timers stop, and the host gets the settings item to go back to the lobby.

### Win rules

| Event | Result |
|---|---|
| Ender Dragon killed in the game End (goal: Kill Ender Dragon) | Runners win |
| A runner enters the game End (goal: Enter the End) | Runners win |
| Time limit reached while runners are alive (goal: Survive) | Runners win |
| A runner gets the goal item into their inventory by any route, including the cursor while crafting (goal: Obtain item) | Runners win |
| Any runner loses their last life | Hunters win |
| All runners offline for 5 minutes in a row | Hunters win |

## Commands

| Command | Who | What |
|---|---|---|
| `/manhunt` | everyone | Opens the settings GUI (host, admins) or the role picker (everyone else) |
| `/manhunt start` | host, admin | Starts a game |
| `/manhunt start force` | admin, console | Starts without the runner/hunter check. Meant for testing a server from the console |
| `/manhunt stop` | host, admin | Stops the running game with no winner (phase `ENDED`); cancels world generation if it is still running |
| `/manhunt lobby` | host, admin | Everyone back to the lobby. Stops a running game first |
| `/manhunt host <player>` | host, admin | Hands the host role to another online player |

The console counts as an admin.

## Permissions and host

- Admin means the permission `manhunt.admin` through fabric-permissions-api (LuckPerms and similar), falling back to op level 2 (`gamemasters`) when no permission mod answers.
- The first player to join is the host. When the host leaves, the player who has been online the longest takes over. The host can be handed over on the Roles page (shift + right click a head) or with `/manhunt host`.
- Host and admins can change settings and start or stop games. Everyone else can only pick their own role, and only when the role mode allows it.
- Settings can only be changed while in the lobby. During a game the pages still show the values but say they are locked.

## Settings

All of them are set in the GUI and saved to `config/manhunt.json`.

| Setting | GUI page | Values | Default | `manhunt.json` key |
|---|---|---|---|---|
| Role assignment mode | Roles | Host assigns / Players pick / Random | Host assigns | `roleMode` |
| Roles locked (Players pick) | Roles | yes / no | no | `rolesLocked` |
| Random runner count | Roles | 1..(players - 1) | 1 | `randomRunnerCount` |
| Runner goal | Goal | Kill Ender Dragon / Enter the End / Survive time limit / Obtain item | Kill Ender Dragon | `goal` |
| Time limit (Survive) | Goal, Timers | 5..240 min, step 5 | 60 | `timeLimitMinutes` |
| Goal item (Obtain item) | Goal | any item id, typed in a dialog and checked against the item registry | `minecraft:blaze_rod` | `goalItem` |
| Tracking compass | Compass | on / off | on | `compassEnabled` |
| Compass holders | Compass | All hunters, or 1..hunter count | All | `compassHolders` (0 = all) |
| Compass holder selection | Compass | Random each game / hand-picked first | Random | `compassHandPicked` |
| Runner lives | Lives and Respawn | 1..10 | 1 | `runnerLives` |
| Runner keep inventory | Lives and Respawn | on / off | on | `runnerKeepInventory` |
| Hunter respawn timer | Lives and Respawn | 0..120 s, step 5 | 10 | `hunterRespawnSeconds` |
| Head start | Timers | 0..300 s, step 5 | 30 | `headStartSeconds` |
| Runner glow pulse | Extras | off, or every 1..30 min for 3..30 s | off (5 min, 10 s) | `glowEnabled`, `glowIntervalMinutes`, `glowDurationSeconds` |
| Difficulty | World | Peaceful / Easy / Normal / Hard | Normal | `difficulty` |
| Seed | World | random, or typed in a dialog (number or text, like vanilla), plus "Reuse last seed" | random | `seed` (empty = random), `lastSeed` |

Values out of range in a hand-edited file are clamped when the server starts.

### GUI controls

Left click increases or picks the next value, right click decreases or picks the previous one, and shift-click takes a bigger step (30 for timers, 5 for counts). The current value is part of every item's name and the lore explains what it does. Nothing can be taken out of a menu: shift-click, number keys, drag, double-click and the offhand key are all swallowed.

On the Roles page, left and right click cycle a player's role (in Random mode a click toggles Spectator on and off, everyone else is in the draw). Shift + left click hand-picks a hunter for the compass, and shift + right click makes that player the host.

## Manual test checklist

These need real clients; everything else was checked on a headless server (see below). Two or three vanilla 26.4 clients are enough. On a LAN, set `online-mode=false` so the same account can join under different names.

**Lobby and GUI**

- [ ] First player to join becomes host and gets the Nether Star in the middle hotbar slot; the second gets the "Pick role" name tag.
- [ ] Neither item can be dropped (Q, ctrl+Q, dragging out of the inventory), moved to another slot, swapped with number keys or put in the offhand (F).
- [ ] Falling off the platform puts you back on it. No damage, hunger stays full.
- [ ] Right-clicking the Nether Star (in the air and on the platform) opens "Manhunt Settings" once. `/manhunt` does the same.
- [ ] Every page: values change with left, right and shift-click, a click sound plays, names and lore update, lore is not italic.
- [ ] Try to take items out of every page with shift-click, number keys, drag, double-click and F. Nothing moves, nothing ends up in your inventory.
- [ ] Roles page: heads show the right skins (or default skins for offline accounts); role cycling, hand-picking (shift + left) and host transfer (shift + right) work. Tab list colors follow roles.
- [ ] Role picker for a non-host: disabled with the right explanation in Host assigns, Random and locked Players pick; works in unlocked Players pick.
- [ ] World page: left click on Seed opens the vanilla dialog; Save stores the text, Cancel and Esc go back to the page. "Reuse last seed" works after one game.
- [ ] Goal page: the item dialog rejects `notanitem` with a chat message and accepts `diamond` (stored as `minecraft:diamond`).
- [ ] Settings survive a restart (`config/manhunt.json`).
- [ ] Host leaves: the longest-online player becomes host and their name tag turns into the Nether Star.

**Game**

- [ ] Start with no runner: clear chat message, nothing happens.
- [ ] Start with a runner and a hunter: boss bar "Generating world..." with progress, then everyone lands on the same spot with empty inventories and reset advancements; spectators are in spectator mode.
- [ ] Head start: hunters cannot walk, jump, break, place, attack or open anything, but can look around; they take no damage. Countdown shows in the action bar and the last five seconds as titles. Then "Go!".
- [ ] Sidebar shows time, goal, each runner's lives and players left, and updates once per second.
- [ ] Locator bar: hunters and spectators never see runners; runners see other runners; hunters see each other.
- [ ] Compass: points at the runner; right-click switches target with "Tracking: <name>"; spins when the runner is in another dimension; cannot be dropped, put in a chest, bundle, item frame or decorated pot, or bound to a lodestone; is not dropped on death and comes back after respawn.
- [ ] Compass holders set to 1 with two hunters: only one gets it; if that hunter disconnects the other one gets it.
- [ ] Nether portal in the game overworld leads to the game Nether and back. End portal leads to the game End; the dragon fight starts; the exit portal brings you back to your bed or the game spawn.
- [ ] Runner death with 2 lives: chat message, respawn at bed or game spawn, inventory kept (setting on), sidebar shows 1 life. Last life: "Hunters win!".
- [ ] Hunter death with a 10 s timer: items drop, after clicking Respawn the hunter is a blind spectator stuck at the death spot with a countdown title, then respawns in survival with the compass.
- [ ] Hunter respawn timer 0: normal instant respawn.
- [ ] Glow pulse (1 min, 5 s): runners glow and chat says "Runners revealed!".
- [ ] Each goal ends the game: dragon kill, runner entering the End, Survive timer (boss bar counts down), goal item picked up and goal item crafted.
- [ ] A runner disconnects and rejoins: same role, lives and position. All runners offline for 5 minutes: "Hunters win!".
- [ ] A new player joining mid-game becomes a spectator at the game spawn.
- [ ] Game end: title and sound for everyone, chat summary, players keep playing, host gets the Nether Star, "Back to lobby" teleports everyone back with cleared inventories.
- [ ] Next game uses a fresh world and the previous game's folders under `world/dimensions/manhunt/` are deleted.
- [ ] Stop the server during a game, start it again: players land in the lobby and no `game*` folders remain.

## What was tested headlessly

A Fabric 26.4 dedicated server (Fabric server launcher from meta.fabricmc.net, Loader 0.20.1, Fabric API 0.169.4+26.4, Java 25, `-Xmx2G`, `online-mode=false`, `pause-when-empty-seconds=0`) was started with mod version 1.1.0 and driven through the console. The same list was checked for 1.0.0 on 26.3 (Fabric API 0.168.0+26.3).

- the mod and its bundled libraries load, and with `-Dmanhunt.mixinAudit=true` every mixin target is force-loaded without an error;
- `manhunt:lobby` is created, and the platform blocks are where they should be (checked with `execute in manhunt:lobby if block ...` after `forceload add 0 0`, since the lobby chunk is not loaded without players);
- `/manhunt` is registered with all subcommands; without players `/manhunt start` refuses with "at least 1 runner is needed";
- `/manhunt start force` generates a game set (`game1_overworld`, `game1_nether`, `game1_end`), finds a spawn, runs the head start and releases the hunters; with no runners online the 5 minute offline rule ends the game with "Hunters win!" and a summary;
- `/manhunt stop` and `/manhunt lobby` work; the previous game's folders are deleted when the next game starts, and on a clean stop;
- after killing the server with `kill -9` during a game, the next start deletes the stale `game*` folders;
- no errors or stack traces in any of the logs.

Unit tests (`./gradlew test`) cover settings clamping and stepping, role assignment, compass holder selection and rebalancing, compass update rules, win and lose rules, the locator rule, host hand-over, seed parsing (also compared with Minecraft's own `WorldOptions.parseSeed`) and time formatting.

## Implementation notes and deviations

- **Dialogs** are vanilla data-driven dialogs sent inline (nothing is registered). Answers come back as custom click actions, which vanilla only logs, so a small mixin on the packet handler routes them to the mod. Only answers to a dialog the server actually opened for that player are accepted. The anvil fallback was not needed.
- **Locator bar.** 26.3 has no per-viewer attribute or gamerule for this (`waypoint_transmit_range` and `waypoint_receive_range` apply to everyone, and `locator_bar` is global). Hiding works by wrapping `WaypointTransmitter.doesSourceIgnoreReceiver`, which vanilla checks before creating and while updating every waypoint connection.
- **Compass spinning.** The compass carries a `lodestone_tracker` with `tracked = false`, so vanilla never clears it. When the target is in another dimension the target is removed; the 26.3 client (`CompassAngleState`) then spins the needle exactly like a lodestone compass without a lodestone. Changing that component makes the client replay the hand swap animation, so the target is only resent when the needle would visibly move (about 1.5 degrees), when it changes dimension, or when the target changes.
- **Hunter respawn timer** starts at death. Time spent on the vanilla death screen counts, and a hunter who waits there longer than the timer respawns normally.
- **"Stop game"** ends a running game with no winner and moves to `ENDED`, so the button then turns into "Back to lobby". `/manhunt lobby` does both in one step. `/manhunt start force` is an extra, admin-only test aid.
- **Game dimensions are copies.** Vanilla checks a few things by dimension id (`minecraft:the_nether` and friends). The features need four of them patched: lighting Nether portals, Nether portal routing, End portal routing, End gateway exits. Some cosmetic id checks are left alone, so in game worlds: advancements that test for the vanilla Nether or End do not fire, and leaving the game End does not play the end poem.
- **Structures and dragon** use the game seed: vanilla gives the structure checker (eyes of ender, `/locate`, explorer maps) and the dragon fight the server seed, so a mixin hands runtime levels their own seed.
- **Weather** is one shared state in 26.3. While game worlds exist, the game overworld drives it and the empty vanilla overworld stops advancing it, so it does not move at double speed. The lobby uses the `the_void` biome, which has no rain.
- **Runner keep inventory** is done by answering `true` to the `keep_inventory` gamerule read for runners only, at the moment their drops are decided, and copying the inventory on respawn. The global gamerule is untouched.
- **Respawning** without a bed or anchor sends game participants to the game overworld spawn instead of the server spawn (the lobby).
- **World spawn.** The server's world spawn is moved to the lobby platform so new players spawn there. The vanilla overworld, Nether and End still exist but nobody uses them.
- **Empty server.** Vanilla 26.3 pauses an empty server after `pause-when-empty-seconds` (60 by default), which also pauses game timers. For console-only testing set it to 0.
- **Dragon kill** is detected when the dragon dies to damage. Removing it with `/kill` does not count as a win.
- **Duration** in the summary includes the head start; the sidebar "Time" counts from the moment hunters are released.

## Known gaps

- Nothing here has been played with real clients yet; the checklist above is the plan for that.
- Dimension-specific advancements and the end poem in game worlds, as described above.
- Settings cannot be changed during a game.
- If a player's inventory is completely full, a locked item that something tries to drop is lost rather than dropped (the compass is handed out again within a second once there is room).

## Porting notes

### 26.3 to 26.4 (mod version 1.1.0)

Dependencies:

- Minecraft 26.3 -> 26.4, and the `minecraft` dependency in `fabric.mod.json` from `~26.3` to `~26.4`.
- Fabric API 0.168.0+26.3 -> 0.169.4+26.4 (the 26.4 release build; a separate `+26.4.1` build also exists and is not used).
- Fantasy 0.8.4+26.3 -> 0.8.5+26.4.
- Fabric Loader stays at 0.20.1 (still the latest).
- Fabric Loom stays at 1.19.7. Fabric's own 26.4 example mod is on the 1.19 line, and the build works with it.
- fabric-permissions-api stays at 0.7.2. It is the latest release and its `fabric.mod.json` accepts `minecraft >=26.1`.

API changes that touched the code:

- `SoundEvents.UI_TOAST_CHALLENGE_COMPLETE` is now a `Holder<SoundEvent>` (it was a plain `SoundEvent` in 26.3). `GameManager` now calls `.value()` on it, like it already did for the other holder sounds. This was the only compile error.
- The `ServerLevel` constructor dropped its `boolean` (debug world) and `long` (biome zoom seed) parameters. 26.4 now computes the biome zoom seed inside the constructor from the same `WorldOptions.seed()` call that `ServerLevelMixin` wraps. For game worlds the wrapped call returns the game seed, which gives the same biome zoom seed Fantasy 0.8.4 passed in on 26.3 (`BiomeManager.obfuscateSeed` of the level's seed). No code change was needed.

Checked without changes:

- Every mixin target method and shadowed member has the same signature in 26.4, and every `INVOKE`/`FIELD` injection point (`handleCustomClickAction`, `handlePlayerAction`, `handleContainerClick`, `makeWaypointConnectionWith`, the three `isBroken` methods, `dropEquipment`, `getBaseExperienceReward`, `restoreFrom`, `getPortalPosition`, `ServerLevel#<init>`) is present with the same number of matches as in 26.3. This was checked by comparing the 26.3 and 26.4 bytecode with `javap`.
- `./gradlew clean build` passes and all 38 unit tests pass.
- A 26.4 dedicated server started with `-Dmanhunt.mixinAudit=true` logs "Mixin audit finished" with no errors, so every injection applies. The rest of the headless console test (see [What was tested headlessly](#what-was-tested-headlessly)) also passes on 26.4.

Not verified for 26.4:

- Nothing has been tested with real 26.4 clients (the manual checklist is still open). That includes the one changed line: the "Runners win" sound only plays to connected players, and no runner win happened in the headless test.
- The implementation notes above were written for 26.3. What they name still exists in 26.4 (the `CompassAngleState` class, the `locator_bar` and `keep_inventory` gamerules, the `waypoint_transmit_range` and `waypoint_receive_range` attributes, the `the_void` biome and the `pause-when-empty-seconds` server property), but the client and server behaviour they describe has not been re-tested.

### Porting to the next version

Version-specific code is kept in a few places:

- `logic/` has no Minecraft imports and should not need changes.
- `mixin/` holds every injection into vanilla code, one small class per target. These are the first thing to check.
- `world/GameWorlds.java` is the only class that talks to Fantasy.
- `game/`, `gui/`, `Messages.java` and `ManhuntCommands.java` use the regular Minecraft API.

Steps:

1. Look up the new versions on https://fabricmc.net/develop and the Maven metadata (Loader, Fabric API, Loom, Fantasy on maven.nucleoid.xyz, fabric-permissions-api on Maven Central) and update `gradle.properties` and the `minecraft` dependency in `fabric.mod.json`.
2. Run `./gradlew genSources` and fix compile errors. 26.x has been renaming things (for example colored items moved to `Items.CONCRETE.pick(DyeColor.LIME)`), so search the decompiled sources rather than guessing.
3. Re-check the mixin targets against the new sources: `NetherPortalBlock#getPortalDestination`, `EndPortalBlock#getPortalDestination`, `BaseFireBlock#inPortalDimension`, `TheEndGatewayBlockEntity#getPortalPosition`, `TeleportTransition#createDefault/missingRespawnBlock`, `ServerPlayer#findRespawnPositionAndUseSpawnBlock/restoreFrom/drop`, `Player#dropEquipment/getBaseExperienceReward`, `WaypointTransmitter#doesSourceIgnoreReceiver` call sites, `ServerLevel#<init>/advanceWeatherCycle`, `ServerCommonPacketListenerImpl#handleCustomClickAction`, `ServerGamePacketListenerImpl#handlePlayerAction/handleContainerClick`, `Slot#mayPlace`, `BundleContents#canItemBeInBundle`, `AbstractContainerMenu#clicked`.
4. Start a test server with `-Dmanhunt.mixinAudit=true`. That loads every mixin target at startup, so a broken injection fails immediately instead of the first time a player triggers it.
5. Run `./gradlew test`, then go through the manual checklist.

## Mixins

| Mixin | Why |
|---|---|
| `AbstractContainerMenuMixin` | Lobby inventory clicks are ignored so the lobby item stays in its slot |
| `BaseFireBlockMixin` | Nether portals can be lit in the game overworld and Nether |
| `BundleContentsMixin` | Mod items cannot go into bundles |
| `EndPortalBlockMixin` | End portals route inside the game set |
| `LivingEntityWaypointMixin`, `WaypointConnectionMixin` | Locator bar hiding |
| `NetherPortalBlockMixin` | Nether portals route inside the game set |
| `PlayerMixin` | Mod items are never dropped on death; keep inventory for runners |
| `ServerCommonPacketListenerImplMixin` | Dialog answers reach the mod with the sending player |
| `ServerGamePacketListenerImplMixin` | No offhand swap in the lobby; a spectating host can still click the menus |
| `ServerLevelMixin` | Game seed for structure checks and the dragon fight; single weather driver |
| `ServerPlayerMixin` | Mod items cannot be dropped; respawn at the death spot while waiting; restore a kept inventory |
| `SlotMixin` | Mod items cannot be placed in any container slot |
| `TeleportTransitionMixin` | Default respawn goes to the game spawn for game participants |
| `TheEndGatewayBlockEntityMixin` | End gateways in the game End find their exit |

## License

MIT, see `LICENSE`.
