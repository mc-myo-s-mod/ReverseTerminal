<p align="center">
  <img src="readme/reverse_terminal.png" width="160" alt="Two pixel arrows on a purple ME terminal">
</p>
<h1 align="center">Reverse Terminal</h1>
<p align="center">
  <a href="https://www.curseforge.com/minecraft/mc-mods/ae2-reverse-terminal">
    <img src="https://img.shields.io/curseforge/dt/1898224?style=flat-square&amp;logo=curseforge&amp;label=CurseForge&amp;color=f16436" alt="CurseForge downloads">
  </a>
  <a href="https://modrinth.com/mod/iZohLMUc">
    <img src="https://img.shields.io/badge/Modrinth-00af5c?style=flat-square&amp;logo=modrinth&amp;logoColor=white" alt="Reverse Terminal on Modrinth">
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/github/license/mc-myo-s-mod/ReverseTerminal?style=flat-square&amp;label=License" alt="License: LGPL-3.0">
  </a>
</p>
<p align="center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

Interact with your AE2 ME network and request autocrafting directly from machine and container screens through a floating terminal.

Open a barrel, take oak logs from your ME network, and put them straight into the barrel. If you need planks instead, request a batch from AE2 and return to the same barrel with your search intact.

![Reverse Terminal showing four oak planks beside a barrel, with the same search in JEI](readme/reverse_terminal_ingame.png)

[한국어 가이드](readme/README.ko.md) · [CurseForge description](readme/curseforge-readme.md) · [Modrinth description](readme/modrinth-readme.md)

## Installation

Install **Reverse Terminal**, **Applied Energistics 2** ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2) · [Modrinth](https://modrinth.com/mod/ae2)) and **Myotus Lib** ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/myotus-lib) · [Modrinth](https://modrinth.com/mod/myotus-lib)) on both the client and server. Use matching Minecraft, loader and RT versions. When upgrading from a build that uses an older storage sync protocol, update both ends together. Myotus must include the Floating GUI API. Recipe viewers and machine mods are optional.

## Set up your first terminal

In Creative mode, find the **ME Reverse Terminal** in the **Myotus** or **AE2** tab. With AE2WTLib installed, both tabs also include the **Reverse Terminal Card**.

1. Craft an **ME Reverse Terminal** with one ME Terminal, one Formation Core, one Annihilation Core and one Charged Ender Pearl. The recipe is shapeless and fits in your 2×2 crafting grid.
2. Attach the part to a powered ME cable with **one free channel**. The arrow and border on the front take on the cable color. Place the machine or container directly against that face.
3. **Open the machine or container** as usual. The ME terminal appears beside its inventory.

The part uses **0.5 AE/t** while idle. For a multiblock, attach the part to the block you actually right-click.

## Use a wireless terminal

With **AE2WTLib** installed, combine an ME Reverse Terminal part and an AE2 Advanced Card in any arrangement. Insert the **Reverse Terminal Card** into a linked wireless terminal's upgrade slot. Keep the terminal in your inventory or equip it in a compatible Curios slot, then open a container. Taking a linked terminal out of an already open container also activates the panel. Removing the terminal or losing the connection closes its panel.

A physical RT takes priority on the same ME network. An open ME storage terminal also hides its own wireless panel. Other networks remain available. Going back from AE2 crafting reopens supported containers, including chests, barrels and vanilla crafting tables. Vanilla returns crafting ingredients when the table closes, so its grid reopens empty. RT will not follow a replacement terminal in the original slot. Some item-based menus do not expose a safe way to reopen them.

AE2WTLib is optional for the physical part. For the card, use 15.3.3-forge on 1.20.1, 19.6.1 on 1.21.1 or 26.1.4-beta on 26.1.2, or a compatible later release. On 26.1.2, AE2WTLib 26.1.4-beta needs at least AE2 26.1.15-beta.

For Minecraft 26.1.2, the Maven Central build of Myotus 26.1.0 targets a screen method that AE2 26.1.16-beta removed. Pair that Myotus build with AE2 26.1.15-beta, or use a compatible Myotus build for the newer AE2 client.

## Connect more than one network

Attach parts from different ME networks to different faces of the same container. Each network gets one panel, even if several parts share that network. Storage, filters and crafting requests belong to the panel you use. With recipe viewer search sync enabled, the panels share the viewer’s query.

Click **−** to collapse the panel into a double-arrow button tinted by its cable. By default, tabs stack down the left edge of the inventory. For **Alt + left-click**, click the destination panel first. If you haven't selected a panel, the first expanded one receives the stack. An Alt-drag that starts on an inventory stack stays on the selected network. If that panel disappears or folds, the transfer stops until you release the mouse. With all panels collapsed, RT leaves inventory clicks to the machine.

## When the storage list loads

RT opens the container first. For each expanded panel, RT checks recent tick time and the time left in the current tick before it reads ME storage. With a 50 ms tick budget, a server averaging 15, 30 or 50 ms of work waits 3, 6 or 10 ticks respectively. After 10 ticks or 750 ms, the next available server tick can start the read even if the server is busy. A single menu starts at most one new network per tick.

Once loading starts, changes in server load no longer delay that transfer. Large lists arrive in batches of up to 512 entries per tick and are sorted once the batch sequence is complete. You can type a search or deposit items while the list loads.

A collapsed panel, including one collapsed for lack of space, skips storage updates. Expanding it starts a fresh load. Closing a menu discards work still in progress. RT checks the wireless link while folded without drawing idle power. An active RT crafting screen still needs a powered connection. The physical part keeps its normal idle cost.

## Using the terminal

| Action | Control |
| --- | --- |
| Find an item or fluid | Type in the search field. Right-click to clear it. |
| Sort and filter | Use the left toolbar to select storage types or show only craftable entries. Right-click the sort button to reverse the order. |
| Deposit from your inventory | With an empty cursor, **Alt + left-click** a stack in your inventory or hotbar. Anything that does not fit stays in the slot. |
| Deposit from the cursor | Click an empty terminal slot. Left-click stores the stack and right-click stores one item. |
| Take items | In the default view, left-click with an empty cursor for up to a stack or right-click for one. **Shift + left-click** moves items to your inventory in any view. |
| Move an item into a machine | Pick it up from ME storage, then click the machine’s input slot. |
| Transfer fluid | Right-click an empty terminal slot with a filled bucket to keep the empty bucket. Left-click a stored fluid with an empty bucket to fill it. |
| Request autocrafting | **Middle-click** a craftable item or **left-click** it in **Craftable** view. In the default view, left-clicking a `+` entry with an empty cursor opens crafting only if the network cannot supply the item. |
| Check progress | Click the hammer beside the search field. Its number counts busy crafting CPUs. |

**MEGA Cells.** Fit a Bulk Item Cell with a Compression Card and connect a Decompression Module to the network. Even if all your iron is stored as blocks, the ingot entry can show `+`. In the default view, **left-click** it to unpack ingots onto your cursor, **Shift + left-click** to send them to your inventory, or **right-click** for one ingot. Update RT on both the client and server for the left-click behavior.

With an empty cursor, click a stored fluid to borrow a bucket from ME storage. If there is too little fluid to fill it, RT returns the bucket to the network. If the network refuses it, the empty bucket stays on the cursor.

<details>
<summary>Server log shows <code>Unconfirmed ME insertion</code></summary>

A storage provider failed before reporting how much it accepted. RT returns any amount it can confirm was never sent. The log lists the player UUID, resource and maximum unconfirmed quantity. Check the destination before restoring items or fluids manually, since it may already have accepted part or all of the transfer.

</details>

Use the second button on the left toolbar to switch to **Craftable**. The `+` moves to the stack count position. Left-click with an empty cursor to request more, even if you already have some in storage.

Choose the amount, review the plan and select a crafting CPU in AE2. When you return to the machine, RT restores your search and scroll position.

### Move or resize the panel

RT looks for room around the open container. Drag the gap between the search field and the minimize button to move the panel. Hold **Shift** to move without snapping. Drag the bottom-right corner to change the number of rows and columns.

- Click **−** to collapse the panel. Click its tab to reopen it.
- Middle-click the gap beside the search field to reset both position and size.
- Hold **Alt** and drag a collapsed arrow button with the left mouse button to move it. **Alt + middle-click** returns that button to the default stack.
- Containers that use the same screen class share button positions, even at different block coordinates.
- Expanded panel layouts are saved by menu type. A barrel and a small chest share a layout because both use `minecraft:generic_9x3`.

The client config at `config/reverseterminal-client.toml` controls resizing and grid limits. The default minimum is 4 columns on 1.20.1 and 1.21.1, and 3 on 26.1.2. All three default to a maximum of 9 columns and 8 rows. RT uses its own row limits and the space available on screen. Changing AE2’s terminal style leaves the floating panel height unchanged.

## Compatibility

Reverse Terminal works with vanilla chests, barrels and hoppers. The table lists modded blocks tested with RT 0.4.0. Other blocks with standard container screens may work too.

| Mod | Examples | Tested on |
| --- | --- | --- |
| Sophisticated Storage | Barrels, iron barrels and chests | 1.20.1, 1.21.1, 26.1.2 |
| Sophisticated Backpacks | Backpacks placed in the world | 1.20.1, 1.21.1, 26.1.2 |
| Mekanism | Enrichment Chamber, Crusher and Basic Smelting Factory | 1.20.1, 1.21.1 |
| Immersive Engineering | Wooden Crate and Reinforced Crate | 1.20.1, 1.21.1 |
| Thermal Expansion | Redstone Furnace and Pulverizer | 1.20.1 |

Open a placed backpack by right-clicking the block. Opening it from your inventory or through a remote tool can bypass the block interaction that RT needs.

**Recipe viewers.** Hover over an item or fluid and press **R** for recipes or **U** for uses. Two-way search works with JEI, EMI and REI on 1.20.1 and 1.21.1. On 26.1.2, JEI supports search sync. REI and PF-EMI support lookups with a separate search field.

**JEI layout performance.** On JEI versions that build a slot list for every candidate grid, RT temporarily backports [JEI #4675](https://github.com/mezz/JustEnoughItems/pull/4675). This speeds up bookmark placement on crowded screens, even before an RT panel opens. Once JEI removes that list-building call, RT leaves the calculation to JEI.

**Power transfer.** With [Applied Flux](https://modrinth.com/mod/appflux), right-click the **part** with an empty hand and insert an **Induction Card**. Set the side of the machine touching the part to accept power from the ME network. If the machine covers the part, install the card before placing the machine.

### If the panel is missing

Check the direction of the part, ME power and channel availability, then close and reopen the machine. If only a tab fits, click it to expand the panel or reduce your GUI scale. Screens that bypass Minecraft’s standard container menus may not show RT.

## Building from source

RT follows the major version of AE2. Each Minecraft module sets its own `mod_version` in `gradle.properties` and can receive minor and patch releases independently.

| Minecraft | RT | Loader | Java | AE2 | Myotus |
| --- | --- | --- | --- | --- | --- |
| [1.20.1](forge-1-20-1/gradle.properties) | `15.0.1` | Forge 47.4.17 | 17 | 15.4.10 | `15.2.0` |
| [1.21.1](neoforge-1-21-1/gradle.properties) | `19.0.1` | NeoForge 21.1.219 | 21 | 19.2.17 | `19.2.0` |
| [26.1.2](neoforge-26-1-2/gradle.properties) | `26.0.1` | NeoForge 26.1.2.100 | 25 | 26.1.15-beta | `26.1.0` |

Run the root wrapper with JDK 21 and make Java 17, 21 and 25 available as toolchains. Myotus is available from Maven Central. The root build forwards 26.1.2 tasks to that module’s Gradle 9 wrapper.

```powershell
cmd.exe /c "gradlew.bat compileJava test build --console=plain"
cmd.exe /c "gradlew.bat :neoforge-1-21-1:runClient -Precipe_viewer=jei --console=plain"
```

Add `-PrtWireless=true` to development runs to load AE2WTLib and Curios. For recipe viewers, `-Precipe_viewer` accepts `none` (default), `jei`, `emi` or `rei`. Each module writes its JAR to `build/libs/`.

## GitHub Actions

[Check](.github/workflows/check.yml) builds and tests all three targets on branch pushes, pull requests and manual runs. The JARs and JUnit results are available for seven days.

[Publish GitHub Release](.github/workflows/publish-release.yml) runs only when you publish a GitHub Release. Pushing a tag alone does not publish anything. Select a commit on the default branch and use one release per Minecraft version, for example `v1.20.1-15.0.1`, `v1.21.1-19.0.1` or `v26.1.2-26.0.1`. The release tag must match the Minecraft version and `mod_version` in the selected module’s `gradle.properties`. The leading `v` is optional. Hotfixes can use `-hotfix` or `-hotfix1`.

The workflow attaches the tested JAR to the published release. Pre-releases publish as betas on configured platforms. Write the release notes in the GitHub Release body or provide a non-empty `CHANGELOG.md` at the repository root.

To publish the same JAR on Modrinth or CurseForge, configure the corresponding RT project ID and token in **Settings → Secrets and variables → Actions**. Leave an ID unset to skip that platform. If only platform publishing failed, rerun the failed job.

| Platform | Repository variable | Secret |
|---|---|---|
| Modrinth | `MODRINTH_PROJECT_ID` | `MODRINTH_TOKEN` |
| CurseForge | `CURSEFORGE_PROJECT_ID` | `CURSEFORGE_TOKEN` |
