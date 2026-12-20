# MannequinMaster 2.1 - complete setup guide (Paper 26.3)

This plugin gives you armies, pro PvP hunters, recordings and "fake players" for scripted videos.
Everything is made of **vanilla mannequins**, controlled by the plugin. You build one `.jar` file, drop it into your
server's `plugins` folder, restart, and type `/mm gui`.

Read the "What it can and can't fake" part (section 9) before you plan shots.

---------------------------------------------------------------------------------------------------

## 1. What you need

| Thing | Why |
|---|---|
| A **Paper 26.3** server you control | the plugin only works on Paper (and forks), not on Fabric/Forge |
| **Java 25 on the server** | Minecraft 26.x needs Java 25. On a hosting panel pick "Java 25" in the startup settings |
| **Operator (op)** on the server | commands need op or the permission `mannequinmaster.use` |
| A way to upload a file to `plugins/` | panel file manager, FTP/SFTP (FileZilla) or SSH |
| A free **GitHub** account (Method A) | builds the jar for you with nothing to install |

Check your server first: type `version` in the server console. It should say Paper and 26.3.

---------------------------------------------------------------------------------------------------

## 2. Build the .jar

You only need ONE of these methods. Method A is easiest.

### Method A - GitHub builds it for you (no installs)

This version has **no folders inside it**, so it uploads in one go. (The old layout failed to upload because GitHub's
web uploader often refuses folders such as `src` and `.github`.)

1. Go to https://github.com and create a free account (skip if you have one).
2. Top right: **+ -> New repository**. Name it `MannequinMaster`, keep it **Private**, tick nothing else,
   click **Create repository**. (If you already tried before, make a NEW repository so old files don't get in the way.)
3. On your PC, unzip `MannequinMaster-flat.zip`. You get a folder full of files, with no subfolders.
4. On the new repo page click **uploading an existing file**.
5. Open the unzipped folder, press **Ctrl+A** (select all files) and **drag them into the browser window**
   (or click **choose your files** and select them all). You should see about 25 files listed, including
   `build.gradle.kts`, `settings.gradle.kts`, `plugin.yml`, `config.yml` and many `.java` files.
6. Scroll down and click **Commit changes**.
7. **Add the build recipe (one file, made in the browser):** click **Add file -> Create new file**.
   In the name box type exactly `.github/workflows/build.yml` (typing the slashes makes the folders for you).
   Open `workflow-build.yml.txt` from the unzipped folder, copy everything in it, paste it into the big text box,
   and click **Commit changes**.
8. Click the **Actions** tab. A run called "Build plugin" starts by itself (if GitHub asks, click
   **I understand my workflows, go ahead and enable them**). It takes about 3-6 minutes.
9. When it shows a **green check**, click the run, scroll to **Artifacts**, download **MannequinMaster-plugin**.
10. Unzip that download. Inside is **`MannequinMaster-2.1.0.jar`**. That is your plugin.

**If the run turns red:** click the run, click the red step, copy the last ~40 lines (the ones containing `error:`) and
send them to me.

**If the browser still refuses to upload:** install GitHub Desktop (https://desktop.github.com), choose
**File -> Add local repository**, point it at the unzipped folder (accept "create a repository"), then
**Publish repository**. Add the workflow file the same way as step 7.

### Method B - build on your own PC

1. Install **JDK 25** (Eclipse Temurin: https://adoptium.net). Open a terminal and run `java -version`; it must say 25.
2. Install **Gradle 9.1 or newer** (https://gradle.org/install). Check with `gradle -v`; it must run on Java 25.
3. Open a terminal **inside the unzipped project folder** (the one with `build.gradle.kts`).
4. Run `gradle build --no-daemon` (or double-click `build.bat` on Windows, run `./build.sh` on Mac/Linux).
5. Your jar is in `build/libs/MannequinMaster-2.1.0.jar`.

If Gradle complains about the Java version, set `JAVA_HOME` to your JDK 25 folder and reopen the terminal.

---------------------------------------------------------------------------------------------------

## 3. Install it on your Paper 26.3 server

1. **Stop the server** (type `stop` in the console).
2. Upload `MannequinMaster-2.1.0.jar` into the **`plugins`** folder (the folder that sits next to your Paper jar).
   - Panel: open **File Manager -> plugins -> Upload**.
   - FTP/SFTP: drag the file into `plugins/`.
3. **Start the server.** Do not use `/reload`; always do a full restart.
4. Look at the startup log for: `[MannequinMaster] MannequinMaster ready. Use /mm help or /mm gui.`
   Type `plugins` in the console: MannequinMaster should be green.
5. Make yourself operator: in the console type `op YourMinecraftName`.
   (Using a permissions plugin instead? Give yourself `mannequinmaster.use`.)
6. A folder `plugins/MannequinMaster/` appears with `config.yml` and a `scripts` folder with two example scenes.

---------------------------------------------------------------------------------------------------

## 4. First 10-minute test (do this before filming)

Run these in order. Each line says what you should see.

| Command | You should see |
|---|---|
| `/mm help` | a list of commands |
| `/mm army 5 line 2 netherite netherite_sword -` | 5 mannequins in netherite beside you, holding swords |
| `/mm follow on` | they walk to you, jump up blocks, sprint when you sprint, crouch when you crouch, swing when you swing; you hear footsteps |
| `/mm stay`, `/mm stare on`, `/mm crowd on 8` | they stand still / look at you / wander around like idle players |
| `/mm form ring` | they snap into a ring around you |
| `/mm join Alex` | chat shows **"Alex joined the game"** and an Alex mannequin appears with Alex's real skin |
| `/mm say Alex hello` | chat shows `<Alex> hello` like a real chat line |
| `/mm leave Alex` | "Alex left the game", Alex disappears |
| `/mm rec start` ... walk, jump, swing ... `/mm rec stop`, then `/mm play` | the army repeats your movements |
| `/mm hunters YourName sword:good` | a hunter runs at you, circles, swings and hits you with knockback |
| `/mm hunters stop` then `/mm clear` | everything stops / disappears |

Then try the GUI: `/mm gui`.

---------------------------------------------------------------------------------------------------

## 5. Command cheat sheet

Targets: an actor's name, `army`, `hunters`, or `all`.

**Army**
- `/mm army <count> [line|column|wedge|circle|grid|ring] [spacing] [kit] [weapon|-] [skins]`
  Example: `/mm army 30 wedge 2 netherite diamond_sword @random`
- `/mm follow on|off`, `/mm stay`, `/mm stare on|off`, `/mm crowd on [radius]|off`, `/mm form [formation]`, `/mm dismiss`
- `/mm path add` (stand at each corner), `/mm path go [loop]`
- `/mm attack <player> [skill]` (the whole army fights one player), `/mm attack off`

**Record and replay**
- `/mm rec start`, `/mm rec stop`, `/mm play [loop]`, `/mm rec save <name>`, `/mm rec load <name>`

**Pro hunters** (skills: noob, average, good, pro, god)
- `/mm hunters <player>` -> mace pro + cart pro + sword pro
- `/mm hunters <player> mace:pro elymace:god cart:pro sword:3:good axe:pro crystal:pro bow:pro`
  (`kind:skill` or `kind:count:skill`)
- `/mm hunters stop`, `/mm hunters clear`, `/mm hunters trim on|off`, `/mm hunters skins @random`

**Fake players (actors)** - one named mannequin that acts like a person
- `/mm join <name> [skin|-]` / `/mm leave <name>` (real join/leave messages)
- `/mm say <name> <text>`, `/mm randsay <name> a | b | c`
- `/mm advancement <name> <task|goal|challenge> <title>`
- `/mm death <victim> <slain|arrow|fell|void|fire|explode|lava|drown> [killer]`
- `/mm kit <t> <leather|chainmail|iron|gold|diamond|netherite|none> [trim]`, `/mm item <t> <slot> <item>`
- `/mm color <t> <colour>`, `/mm rank <t> <colour> <prefix>`, `/mm pose`, `/mm glow`, `/mm jump`, `/mm hurt`, `/mm die`
- `/mm tp <t> here`, `/mm look <t>`, `/mm effect`, `/mm sound`, `/mm skin`, `/mm name`, `/mm scale`

**Scripts**: `/mm scripts`, `/mm run <name>`. **Cleanup**: `/mm clear` removes all your mannequins.

**Skins:** use a real Minecraft username, a list like `Notch,jeb_`, or `@random`, `@online`, `@seen` (everyone who ever
joined your server), `@file` (names in `plugins/MannequinMaster/usernames.txt`, one per line).

---------------------------------------------------------------------------------------------------

## 6. Using it for scripted videos

**Scripts.** A script is a text file in `plugins/MannequinMaster/scripts/`, one `/mm` command per line (no slash):

```
join Alex
wait 2s
say Alex did you hear that
rwait 20 60          # random wait between 1 and 3 seconds
repeat 3
jump Alex
wait 10
end
hunters Steve mace:pro cart:pro sword:pro
```
Run with `/mm run <name>`. Two examples are included: `example-smp` and `hunter-ambush` (edit the names inside first).

**Tips for filming**
- Rehearse first. Run the whole scene once with `/mm hunters ...` on yourself so you know timing.
- **Safe fights:** set `hunters.damage-multiplier: 0` in `config.yml` (then `/mm reload`). Hunters still chase, swing and
  knock you back but do no damage, so nobody dies mid-take. Raise it back to `1.0` for real fights.
- **Immune cast members:** give a player `mannequinmaster.immune` so hunters and the army ignore them.
- Bots only move in **loaded chunks**. Stay inside render distance, or keep a spot loaded with `/forceload add <x> <z>`.
- Mannequins are removed when their owner logs out or the server stops, so build scenes in one session.
- Hide the tab list in shots (see section 9), use `/mm color` and `/mm rank` for clean name tags.
- Keep armies reasonable (the default limit is 60 per player; 30 is plenty on screen).
- For a cinematic crowd: `/mm army 40 ring 3 none - @random` then `/mm crowd on 10`.

---------------------------------------------------------------------------------------------------

## 7. config.yml

`plugins/MannequinMaster/config.yml` (change, then `/mm reload`):

| Setting | Default | What it does |
|---|---|---|
| `limits.max-bots-per-player` | 60 | most mannequins one player can own |
| `bots.show-army-names` | true | name tags on army members |
| `bots.broadcast-deaths` | true | "X was slain by Y" in chat when a bot dies |
| `bots.drop-items` | false | whether dying bots drop their gear |
| `bots.remove-on-owner-quit` | true | remove a player's bots when they log out |
| `follow.teleport-distance` | 48 | the army teleports to you past this distance |
| `follow.mimic-pose` / `mimic-swing` | true | army crouches/swims/glides and swings arms with you |
| `hunters.silence-trim` | true | full netherite + silence trim |
| `hunters.damage-multiplier` | 1.0 | scale ALL bot damage (0 = harmless) |
| `fx.footsteps` | true | footstep and landing sounds that match the block |
| `fx.sprint-particles` | true | dust while running |
| `fx.knockback` | true | bots are knocked back when hit |

---------------------------------------------------------------------------------------------------

## 8. Troubleshooting

| Problem | Fix |
|---|---|
| GitHub build is red | send me the `error:` lines from the failed step |
| Server log says `UnsupportedClassVersionError` / "class file version 69" | the server is not on Java 25. Change the Java version in your panel/startup |
| Plugin shows red / "api-version" error | your server is not Paper 26.3. Run `version`; I can rebuild for another version |
| `Unknown command` for `/mm` | plugin did not load. Read the startup log; make sure the jar is directly inside `plugins/` and you restarted |
| "I don't have permission" | `op YourName` in the console, or give `mannequinmaster.use` |
| Mannequins have the Steve/Alex skin | skins need the server to reach Mojang's skin servers; the username must be a real account. Offline-mode servers can't fetch skins |
| Bots stand still or vanish | they only move in loaded chunks; stay close or `/forceload add` |
| Hunters don't attack | the target must be online, in the same world, not in spectator, and not have `mannequinmaster.immune` |
| Hunters do no damage | check `hunters.damage-multiplier` is not 0 |
| Footsteps are quiet or missing | `fx.footsteps` is false, or you are far away (they are low volume on purpose) |
| Lag with a big army | lower the count; each bot costs a little every tick. 30-40 is comfortable |
| Everything is broken after an update | stop the server, delete `plugins/MannequinMaster/`, start again to regenerate the defaults |

**Updating:** stop the server, replace the old jar with the new one, start again.
**Uninstalling:** run `/mm clear`, stop the server, delete the jar and the `plugins/MannequinMaster` folder.

---------------------------------------------------------------------------------------------------

## 9. What it can and can't fake (honest list)

Mannequins use the real player model, skin layers, name tag, armor with trims, held items, poses (crouch, swim,
elytra gliding), arm swings, hurt flashes, knockback, shield raising, footsteps and real damage/death messages.

Things a mannequin is **not**:
- **Not in the tab list** and not in `/list` or the player count. Avoid showing the tab list in shots, or use a tab-list plugin.
- **Not a real `Player`**: plugins that only look at players (anti-cheat, some chat/economy plugins) ignore them.
- Their movement is a simulation (gravity, jumping, step-ups, strafing), so it is realistic but not pixel-identical to a
  real client, and they do not path around walls; they only hop one block.
- They cannot eat, place real blocks or open chests. Cart/crystal blasts are fake effects (no block damage).

If you truly need real player entities (tab list included), the usual Paper route is an NPC plugin such as Citizens.
I have not checked that it has a build for 26.3. MannequinMaster does not need it.

---------------------------------------------------------------------------------------------------

## 10. If something doesn't work

Send me: (1) what you typed, (2) what happened, (3) the relevant part of `logs/latest.log`
(search for `MannequinMaster` or `Exception`). I haven't been able to run this on a live server, so your first test is how
we find the last bugs.
