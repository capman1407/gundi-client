<p align="center">
<img src="src/main/resources/assets/gundi-client/icon.png" alt="Gundi Client logo" width="96"/>
</p>


<h1 align="center">Gundi Client</h1>
<p align="center">A utility mod for Minecraft 1.21.11 (Fabric), with a glass-style GUI, a live HUD editor and over 170 modules.</p>
<p align="center"><b>Beta:</b> this is the first public version. Expect rough edges, and please report bugs.</p>

![Gundi Client's title screen](docs/images/title-screen.png)

## Highlights

- **A new GUI.** Glass windows per category, smooth animations, and a search (Ctrl+F) that finds modules, their settings and aliases. Module settings open in a side panel, with pickers that show item and block icons.
- **Themes.** Built-in presets, or change every color, the text sizes, blur, background effects, animation speed and the size of the GUI in the Themes tab, and save your own.
- **HUD editor.** Drag HUD elements around the screen while you see the game. There are 12 of them (watermark, module list, info, armor, potions, radar, target, notifications and more), and each one mirrors itself on the right side of the screen.
- **Configs.** Save your whole setup as a profile, switch between profiles, and import or export them.
- **More tools.** Macros, friends, accounts (Microsoft, cracked, session and The Altening), proxies with a checker, and 41 chat commands (`.commands` lists them).
- **Its own title and loading screens**, which you can turn off in Client settings.
- **Update notice.** The title screen tells you when a new version is out. It can be turned off.

![The GUI with the module windows](docs/images/clickgui.webp)

![Searching for a module](docs/images/search.png)

<p>
<img src="docs/images/module-settings.png" alt="A module's settings panel" width="40%"/>
<img src="docs/images/themes.png" alt="The Themes tab" width="56%"/>
</p>

![The HUD editor](docs/images/hud-editor.webp)

## Install

You need **Minecraft Java Edition 1.21.11** and **Fabric Loader 0.18.2 or newer**. Fabric API is not needed.

1. Install Fabric: download the [Fabric installer](https://fabricmc.net/use/installer/), run it, pick Minecraft 1.21.11 and click Install.
2. Download `gundi-client-<version>.jar` from the [Releases](../../releases) page.
3. Put the jar in your `mods` folder. In the Minecraft launcher it's at `.minecraft/mods`; create the folder if it isn't there.
4. Start the game with the **fabric-loader-1.21.11** profile.

Don't double-click the jar: it's a mod, not a program.

## Using it

- Press **Right Shift** to open the GUI (or the **Gundi GUI** button on the title screen).
- **Left-click** a module to turn it on or off, and **right-click** it for its settings. Settings change as you go; there's no Save button.
- To give a module a key, open its settings and click its **Keybind** field, then press a key.
- The tabs along the top switch between **Modules**, **HUD**, **Themes** and **Configs**. The **More** menu has Client settings, Friends, Macros and the Path Manager.
- In chat, commands start with **`.`**. Try `.commands`, `.toggle <module>`, `.bind <module>` or `.settings <module>`.
- On the HUD tab, drag elements to move them and click one for its settings. Turn the whole HUD on or off there too.

## Modules

All 175 modules, by category. Click a category to open it. Excavator and Infinity Miner only appear when Baritone is installed.

<details>
<summary><b>Combat</b> (29)</summary>

- **Anchor Aura**: Automatically places and breaks Respawn Anchors to harm entities.
- **Anti Anvil**: Automatically prevents Auto Anvil by placing between you and the anvil.
- **Anti Bed**: Places string to prevent beds being placed on you.
- **Arrow Dodge**: Tries to dodge arrows coming at you.
- **Attribute Swap**: Swaps to a target slot when you attack.
- **Auto Anvil**: Automatically places anvils above players to destroy helmets.
- **Auto Armor**: Automatically equips armor.
- **Auto City**: Automatically mine blocks next to someone's feet.
- **Auto Exp**: Automatically repairs your armor and tools in pvp.
- **Auto Log**: Automatically disconnects you when certain requirements are met.
- **Auto Totem**: Automatically equips a totem in your offhand.
- **Auto Trap**: Traps people in a box to prevent them from moving.
- **Auto Weapon**: Finds the best weapon to use in your hotbar.
- **Auto Web**: Automatically places webs on other players.
- **Bed Aura**: Automatically places and explodes beds in the Nether and End.
- **Bow Aimbot**: Automatically aims your bow for you.
- **Bow Spam**: Spams bows and crossbows.
- **Burrow**: Attempts to clip you into a block.
- **Criticals**: Performs critical attacks when you hit your target.
- **Crystal Aura**: Automatically places and attacks crystals.
- **Hitboxes**: Expands an entity's hitboxes.
- **Hole Filler**: Fills holes with specified blocks.
- **Kill Aura**: Attacks specified entities around you.
- **Offhand**: Allows you to hold specified items in your offhand.
- **Quiver**: Shoots arrows at yourself.
- **Self Anvil**: Automatically places an anvil on you to prevent other players from going into your hole.
- **Self Trap**: Places blocks above your head.
- **Self Web**: Automatically places webs on you.
- **Surround**: Surrounds you in blocks to prevent massive crystal damage.

</details>

<details>
<summary><b>Player</b> (31)</summary>

- **Air Place**: Places a block where your crosshair is pointing at.
- **Anti Afk**: Performs different actions to prevent getting kicked while AFK.
- **Anti Hunger**: Reduces (does NOT remove) hunger consumption.
- **Auto Clicker**: Automatically clicks.
- **Auto Eat**: Automatically eats food.
- **Auto Fish**: Automatically fishes for you.
- **Auto Gap**: Automatically eats Gaps or E-Gaps.
- **Auto Mend**: Automatically replaces items in your offhand with mending when fully repaired.
- **Auto Replenish**: Automatically refills items in your hotbar, main hand, or offhand.
- **Auto Respawn**: Automatically respawns after death.
- **Auto Tool**: Automatically switches to the most effective tool when performing an action.
- **Break Delay**: Changes the delay between breaking blocks.
- **Chest Swap**: Automatically swaps between a chestplate and an elytra.
- **Exp Thrower**: Automatically throws XP bottles from your hotbar.
- **Fake Player**: Spawns a client-side fake player for testing usages. No need to be active.
- **Fast Use**: Allows you to use items at very high speeds.
- **Ghost Hand**: Opens containers through walls.
- **Instant Rebreak**: Instantly re-breaks blocks in the same position.
- **Liquid Interact**: Allows you to interact with liquids.
- **Middle Click Extra**: Perform various actions when you middle click.
- **Multitask**: Lets you use items and attack at the same time.
- **Name Protect**: Hide player names and skins.
- **No Interact**: Blocks interactions with certain types of inputs.
- **No Mining Trace**: Allows you to mine blocks through entities.
- **No Rotate**: Attempts to block rotations sent from server to client.
- **No Status Effects**: Blocks specified status effects.
- **Portals**: Allows you to use GUIs normally while in a Nether Portal.
- **Potion Saver**: Stops potion effects ticking when you stand still.
- **Reach**: Gives you super long arms.
- **Rotation**: Changes/locks your yaw and pitch.
- **Speed Mine**: Allows you to quickly mine blocks.

</details>

<details>
<summary><b>Movement</b> (31)</summary>

- **Air Jump**: Lets you jump in the air.
- **Anchor**: Helps you get into holes by stopping your movement completely over a hole.
- **Anti Void**: Attempts to prevent you from falling into the void.
- **Auto Jump**: Automatically jumps.
- **Auto Walk**: Automatically walks forward.
- **Auto Wasp**: Wasps for you. Unable to traverse around blocks, assumes a clear straight line to the target.
- **Blink**: Allows you to essentially teleport while suspending motion updates.
- **Click Tp**: Teleports you to the block you click on.
- **Elytra Boost**: Boosts your elytra as if you used a firework.
- **Elytra Fly**: Gives you more control over your elytra.
- **Entity Control**: Lets you control rideable entities without a saddle.
- **Fast Climb**: Allows you to climb faster.
- **Flight**: FLYYYY! No Fall is recommended with this module.
- **Gui Move**: Allows you to perform various actions while in GUIs.
- **High Jump**: Makes you jump higher than normal.
- **Jesus**: Walk on liquids and powder snow like Jesus.
- **Long Jump**: Allows you to jump further than normal.
- **No Fall**: Attempts to prevent you from taking fall damage.
- **No Slow**: Allows you to move normally when using objects that will slow you.
- **Parkour**: Automatically jumps at the edges of blocks.
- **Reverse Step**: Allows you to fall down blocks at a greater speed.
- **Safe Walk**: Prevents you from walking off blocks.
- **Scaffold**: Automatically places blocks under you.
- **Slippy**: Changes the base friction level of blocks.
- **Sneak**: Sneaks for you.
- **Speed**: Modifies your movement speed when moving on the ground.
- **Spider**: Allows you to climb walls like a spider.
- **Sprint**: Automatically sprints.
- **Step**: Allows you to walk up full blocks instantly.
- **Trident Boost**: Boosts you when using riptide with a trident.
- **Velocity**: Prevents you from being moved by external forces.

</details>

<details>
<summary><b>Render</b> (37)</summary>

- **Better Tab**: Various improvements to the tab list.
- **Better Tooltips**: Displays more useful tooltips for certain items.
- **Block Esp**: Renders specified blocks through walls.
- **Block Selection**: Modifies how your block selection is rendered.
- **Blur**: Blurs background when in GUI screens.
- **Boss Stack**: Stacks boss bars to make your HUD less cluttered.
- **Breadcrumbs**: Displays a trail behind where you have walked.
- **Break Indicators**: Renders the progress of a block being broken.
- **Camera Tweaks**: Allows modification of the third person camera.
- **Chams**: Tweaks rendering of entities.
- **City Esp**: Displays blocks that can be broken in order to city another player.
- **Entity Owner**: Displays the name of the player who owns the entity you're looking at.
- **Esp**: Renders entities through walls.
- **Free Look**: Allows more rotation options in third person.
- **Freecam**: Allows the camera to move away from the player.
- **Fullbright**: Lights up your world!
- **Hand View**: Alters the way items are rendered in your hands.
- **Hole Esp**: Displays holes that you will take less damage in.
- **Item Highlight**: Highlights selected items when in guis.
- **Item Physics**: Applies physics to items on the ground.
- **Light Overlay**: Shows blocks where mobs can spawn.
- **Logout Spots**: Displays a box where another player has logged out at.
- **Marker**: Renders shapes. Useful for large scale projects.
- **Nametags**: Displays customizable nametags above players, items and other entities.
- **No Render**: Disables certain animations or overlays from rendering.
- **Pop Chams**: Renders a ghost where players pop totem.
- **Storage Esp**: Renders all specified storage blocks.
- **Time Changer**: Makes you able to set a custom time.
- **Tracers**: Displays tracer lines to specified entities.
- **Trail**: Renders a customizable trail behind your player.
- **Trajectories**: Predicts the trajectory of throwable items.
- **Tunnel Esp**: Highlights tunnels.
- **Void Esp**: Renders holes in bedrock layers that lead to the void.
- **Wall Hack**: Makes blocks translucent.
- **Waypoints**: Allows you to create waypoints.
- **Xray**: Only renders specified blocks. Good for mining.
- **Zoom**: Zooms your view.

</details>

<details>
<summary><b>World</b> (27)</summary>

- **Ambience**: Change the color of various pieces of the environment.
- **Auto Breed**: Automatically breeds specified animals.
- **Auto Brewer**: Automatically brews the specified potion.
- **Auto Mount**: Automatically mounts entities.
- **Auto Nametag**: Automatically uses nametags on entities without a nametag. WILL nametag ALL entities in the specified distance.
- **Auto Shearer**: Automatically shears sheep.
- **Auto Sign**: Automatically writes signs. The first sign's text will be used.
- **Auto Smelter**: Automatically smelts items from your inventory.
- **Base Finder**: Spots chunks that look player-built (storage, concrete, beacons, written signs...) and reports them as possible bases.
- **Build Height**: Allows you to interact with objects at the build limit.
- **Collisions**: Adds collision boxes to certain blocks/areas.
- **Echest Farmer**: Places and breaks EChests to farm obsidian.
- **Enderman Look**: Either looks at all Endermen or prevents you from looking at Endermen.
- **Excavator**: Excavate a selection area. (Needs Baritone.)
- **Flamethrower**: Ignites every alive piece of food.
- **Highway Builder**: Automatically builds highways.
- **Infinity Miner**: Allows you to essentially mine forever by mining repair blocks when the durability gets low. Needs a mending pickaxe. (Needs Baritone.)
- **Liquid Filler**: Places blocks inside of liquid source blocks within range of you.
- **Mount Bypass**: Allows you to bypass the IllegalStacks plugin and put chests on entities.
- **New Chunks**: Marks chunks that were just generated (new) or were loaded before (old). Old chunks in the wild are trails.
- **No Ghost Blocks**: Attempts to prevent ghost blocks arising.
- **Nuker**: Breaks blocks around you.
- **Packet Mine**: Sends packets to mine blocks without the mining animation.
- **Spawn Proofer**: Automatically spawnproofs unlit areas.
- **Stash Finder**: Searches loaded chunks for storage blocks. Saves to `.minecraft/gundi-client`.
- **Timer**: Changes the speed of everything in your game.
- **Vein Miner**: Mines all nearby blocks with this type.

</details>

<details>
<summary><b>Misc</b> (20)</summary>

- **Anti Packet Kick**: Attempts to prevent you from being disconnected by large packets.
- **Auto Reconnect**: Automatically reconnects when disconnected from a server.
- **Auto Tp Accept**: Accepts /tpa requests from friends only.
- **Better Beacons**: Select effects unaffected by beacon level.
- **Better Chat**: Improves your chat experience in various ways.
- **Book Bot**: Automatically writes in books.
- **Coord Guard**: Blocks chat messages that would leak your coordinates. Send again to confirm.
- **Discord Presence**: Displays Gundi as your presence on Discord. (under development)
- **Inventory Tweaks**: Various inventory related utilities.
- **Message Aura**: Sends a specified message to any player that enters render distance.
- **Notebot**: Plays noteblock nicely.
- **Notifier**: Notifies you of different events.
- **Offhand Crash**: An exploit that can crash other players by swapping back and forth between your main hand and offhand.
- **Packet Canceller**: Allows you to cancel certain packets.
- **Packet Logger**: Allows you to log certain packets.
- **Server Spoof**: Spoof client brand, resource pack and channels.
- **Sound Blocker**: Cancels out selected sounds.
- **Spam**: Spams specified messages in chat.
- **Swarm**: Allows you to control multiple instances of Gundi from one central host.
- **Teleport Guard**: Pauses sneaking and moving modules during /tpa, /home and /spawn countdowns.

</details>

## FAQ

**Can I use it on servers? Can I get banned?**
Many servers don't allow utility mods like this one, and their anti-cheat can detect several modules (fly, speed, reach, killaura and others). You use Gundi Client on servers at your own risk: read the server's rules first, and don't blame the server, or us, if you get banned.

**Where are my settings saved?**
In `.minecraft/gundi-client`. Profiles from the Configs tab are saved there too. To start fresh, close the game and delete that folder.

**How do I update?**
When a new version is out, the title screen shows "Update available". Click it to open the release page, download the new jar, and replace the old one in your `mods` folder. Your settings are kept.

**How do I turn off the update check?**
Open the GUI, click **More → Client settings**, and turn off **Check for updates** under Misc. The check only asks GitHub for the list of releases. It doesn't send anything about you or your game.

**Do Meteor Client addons work?**
No. Gundi Client is based on Meteor Client, but its code has been renamed and changed, so addons made for Meteor won't load. Gundi has its own addon support.

## Building from source

You need a JDK 21 or newer.

```
git clone <this repository>
cd gundi-client
./gradlew build
```

The jar is written to `build/libs/`. `./gradlew runClient` starts a test copy of Minecraft with the mod loaded.

## Credits and license

Gundi Client is a modified version of [Meteor Client](https://github.com/MeteorDevelopment/meteor-client) by Meteor Development (MineGame159, squidoodly, seasnail and contributors). Thank you to them for the client this is built on. The original copyright notices are kept at the top of each source file.

Gundi Client is licensed under the [GNU General Public License v3.0](LICENSE), the same as Meteor Client. If you share a jar you built, you must also share its source code under the same license.

Gundi Client is not affiliated with Mojang, Microsoft or Meteor Development. It's provided as-is, with no warranty.
