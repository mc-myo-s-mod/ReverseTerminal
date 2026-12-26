<p align="center">
  <img src="readme/reverse_terminal.png" width="160" alt="Two pixel arrows on a purple ME terminal">
</p>
<h1 align="center">Reverse Terminal</h1>
<p align="center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

Interact with your AE2 ME network and request autocrafting directly from machine and container screens through a floating terminal.

Open a barrel, take oak logs from your ME network, and put them straight into the barrel. If you need planks instead, request a batch from AE2 and return to the same barrel with your search intact.

![Reverse Terminal showing four oak planks beside a barrel, with the same search in JEI](readme/reverse_terminal_ingame.png)

[한국어 가이드](readme/README.ko.md) · [CurseForge description](readme/curseforge-readme.md) · [Modrinth description](readme/modrinth-readme.md)

## Installation

Install **Reverse Terminal**, **Applied Energistics 2** ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2) · [Modrinth](https://modrinth.com/mod/ae2)) and **Myotus Lib** ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/myotus-lib) · [Modrinth](https://modrinth.com/mod/myotus-lib)) on both the client and server. Use matching Minecraft, loader and RT versions. Myotus must include the Floating GUI API. Recipe viewers and machine mods are optional.

## Set up your first terminal

1. Craft an **ME Reverse Terminal** with one ME Terminal, one Formation Core and one Annihilation Core. The recipe is shapeless and fits in your 2×2 crafting grid.
2. Attach the part to a powered ME cable with **one free channel**. The arrow and border on the front take on the cable color. Place the machine or container directly against that face.
3. **Open the machine or container** as usual. The ME terminal appears beside its inventory.

The part uses **0.5 AE/t** while idle. For a multiblock, attach the part to the block you actually right-click.

## Use a wireless terminal

With **AE2WTLib** installed, combine an ME Reverse Terminal part and an AE2 Advanced Card in any arrangement. Insert the **Reverse Terminal Card** into a linked wireless terminal's upgrade slot. Keep the terminal in your inventory or equip it in a compatible Curios slot, then open a container. The wireless panel uses the terminal's connection and battery. Removing the terminal or losing the connection closes its panel.

A physical RT takes priority on the same ME network. An open ME storage terminal also hides its own wireless panel. Other networks remain available. Returning from AE2 crafting works for containers that RT can reopen, including ordinary chests and barrels. Some item-based menus do not expose a safe way to reopen them.

AE2WTLib is optional for the physical part. For the card, use 15.3.3-forge on 1.20.1, 19.6.1 on 1.21.1 or 26.1.4-beta on 26.1.2, or a compatible later release. On 26.1.2, AE2WTLib 26.1.4-beta needs at least AE2 26.1.15-beta.

For Minecraft 26.1.2, the Maven Central build of Myotus 26.1.0 targets a screen method that AE2 26.1.16-beta removed. Pair that Myotus build with AE2 26.1.15-beta, or use a compatible Myotus build for the newer AE2 client.

## Connect more than one network

Attach parts from different ME networks to different faces of the same container. Each network gets one panel, even if several parts share that network. Storage, filters and crafting requests belong to the panel you use. With recipe viewer search sync enabled, the panels share the viewer’s query.

Click **−** to collapse the panel into a double-arrow button tinted by its cable. Tabs stack down the left edge of the inventory. For **Alt + left-click**, click the destination panel first. If you haven't selected a panel, the first expanded one receives the stack. With all panels collapsed, RT leaves inventory clicks to the machine.

## Using the terminal

| Action | Control |
| --- | --- |
| Find an item or fluid | Type in the search field. Right-click to clear it. |
| Sort and filter | Use the left toolbar to select storage types or show only craftable entries. Right-click the sort button to reverse the order. |
| Deposit from your inventory | With an empty cursor, **Alt + left-click** a stack in your inventory or hotbar. Anything that does not fit stays in the slot. |
| Deposit from the cursor | Click an empty terminal slot. Left-click stores the stack and right-click stores one item. |
| Take items | With an empty cursor, left-click for a stack or right-click for one. **Shift + left-click** sends a stack to your inventory. |
| Move an item into a machine | Pick it up from ME storage, then click the machine’s input slot. |
| Transfer fluid | Right-click an empty terminal slot with a filled bucket to keep the empty bucket. Left-click a stored fluid with an empty bucket to fill it. |
| Request autocrafting | Middle-click or **Ctrl + left-click** an entry marked `+`. Choose the amount, review the plan and select a crafting CPU in AE2. |
| Check progress | Click the hammer beside the search field. Its number counts busy crafting CPUs. |

AE2 handles crafting with your network’s patterns, ingredients and CPUs. When you return to the machine, RT restores the search and scroll position.

### Move or resize the panel

RT looks for room around the open container. Drag the gap between the search field and the minimize button to move the panel. Hold **Shift** to move without snapping. Drag the bottom-right corner to change the number of rows and columns.

- Click **−** to collapse the panel. Click its tab to reopen it.
- Middle-click the gap beside the search field to reset both position and size.
- Layouts are saved by menu type. A barrel and a small chest share a layout because both use `minecraft:generic_9x3`.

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

**Power transfer.** With [Applied Flux](https://modrinth.com/mod/appflux), right-click the **part** with an empty hand and insert an **Induction Card**. Set the side of the machine touching the part to accept power from the ME network. If the machine covers the part, install the card before placing the machine.

### If the panel is missing

Check the direction of the part, ME power and channel availability, then close and reopen the machine. If only a tab fits, click it to expand the panel or reduce your GUI scale. Screens that bypass Minecraft’s standard container menus may not show RT.

## Building from source

These are the build inputs for [RT 0.7.0](gradle/mod.properties). The module links point to the exact dependency settings.

| Minecraft | Loader | Java | AE2 | Myotus |
| --- | --- | --- | --- | --- |
| [1.20.1](forge-1-20-1/gradle.properties) | Forge 47.4.17 | 17 | 15.4.10 | `15.2.0` |
| [1.21.1](neoforge-1-21-1/gradle.properties) | NeoForge 21.1.219 | 21 | 19.2.17 | `19.2.0` |
| [26.1.2](neoforge-26-1-2/gradle.properties) | NeoForge 26.1.2.100 | 25 | 26.1.15-beta | `26.1.0` |

Run the root wrapper with JDK 21 and make Java 17, 21 and 25 available as toolchains. Myotus is available from Maven Central. The root build forwards 26.1.2 tasks to that module’s Gradle 9 wrapper.

```powershell
cmd.exe /c "gradlew.bat compileJava test build --console=plain"
cmd.exe /c "gradlew.bat :neoforge-1-21-1:runClient -Precipe_viewer=jei -Pjei_version=19.70.0.462 --console=plain"
```

Add `-PrtWireless=true` to development runs to load AE2WTLib and Curios. For recipe viewers, `-Precipe_viewer` accepts `none` (default), `jei`, `emi` or `rei`. Each module writes its JAR to `build/libs/`.

## GitHub Actions

[Check](.github/workflows/check.yml) builds and tests all three targets on branch pushes, pull requests and manual runs. The JARs and JUnit results are available for seven days.

[Publish GitHub Release](.github/workflows/publish-release.yml) runs when you publish a GitHub Release. Select a commit on the default branch and use one tag per Minecraft version, such as `v1.21.1-0.7.0`. The leading `v` is optional. The RT version must match [gradle/mod.properties](gradle/mod.properties), with an optional suffix such as `-hotfix1`. Supply release notes in the release body or the root `CHANGELOG.md`. A pre-release publishes as a beta.

The workflow attaches the selected JAR to GitHub. To publish that same file elsewhere, configure the corresponding RT project ID and token in **Settings → Secrets and variables → Actions**. Leave an ID unset to skip that platform.

| Platform | Repository variable | Secret |
|---|---|---|
| Modrinth | `MODRINTH_PROJECT_ID` | `MODRINTH_TOKEN` |
| CurseForge | `CURSEFORGE_PROJECT_ID` | `CURSEFORGE_TOKEN` |
