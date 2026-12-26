<div style="text-align: center">
  <h1>Reverse Terminal</h1>
</div>
<p style="text-align: center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

Interact with your AE2 ME network and request autocrafting directly from machine and container screens through a floating terminal.

## Getting started

Install **Reverse Terminal**, [Applied Energistics 2](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2) and [Myotus Lib](https://www.curseforge.com/minecraft/mc-mods/myotus-lib) on both the client and server. Choose builds for the same Minecraft version and loader.

1. Craft an **ME Reverse Terminal** with one ME Terminal, one Formation Core and one Annihilation Core. The recipe is shapeless and fits in your 2×2 crafting grid.
2. Attach the part to a powered ME cable with **one free channel**. Place the machine or container directly against the front of the part.
3. **Open the machine or container** as usual. The ME terminal appears beside its inventory.

## What you can do

* **Find what you need.** Search the network, filter by storage type or show only craftable entries. Right-click the sort button to reverse the order.
* **Move items.** Take a stack from the terminal and place it in a machine slot. Alt + left-click a stack in your inventory with an empty cursor to send it to ME storage.
* **Transfer fluids.** Right-click an empty terminal slot with a filled bucket to store the fluid and keep the bucket. Left-click a stored fluid to refill it.
* **Request autocrafting.** Middle-click a craftable item to choose a quantity and crafting CPU. Click the hammer to check running jobs.
* **Arrange the panel.** Drag the gap beside the search field to move it or the bottom-right corner to resize it. RT remembers the layout for each menu type.

## Compatible blocks

Reverse Terminal works with vanilla chests, barrels and hoppers. The table lists modded blocks tested with RT 0.4.0. Other blocks with standard container screens may work too.

| Mod | Examples | Tested on |
| --- | --- | --- |
| [Sophisticated Storage](https://www.curseforge.com/minecraft/mc-mods/sophisticated-storage) | Barrels, iron barrels and chests | 1.20.1, 1.21.1, 26.1.2 |
| [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks) | Backpacks placed in the world | 1.20.1, 1.21.1, 26.1.2 |
| [Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism) | Enrichment Chamber, Crusher and Basic Smelting Factory | 1.20.1, 1.21.1 |
| [Immersive Engineering](https://www.curseforge.com/minecraft/mc-mods/immersive-engineering) | Wooden Crate and Reinforced Crate | 1.20.1, 1.21.1 |
| [Thermal Expansion](https://www.curseforge.com/minecraft/mc-mods/thermal-expansion) | Redstone Furnace and Pulverizer | 1.20.1 |

## Optional integrations

**AE2WTLib.** Combine an ME Reverse Terminal and an Advanced Card to make a **Reverse Terminal Card**. Install it in a linked wireless terminal and carry it in your inventory or a compatible Curios slot. The panel uses wireless range and power. A physical RT takes priority on the same network, and a network already open in an ME storage screen gets no duplicate wireless panel.

**Recipe viewers.** Hover over an item or fluid and press **R** for recipes or **U** for uses. Two-way search works with JEI, EMI and REI on 1.20.1 and 1.21.1. On 26.1.2, JEI supports search sync. REI and PF-EMI support lookups with a separate search field.

With [Applied Flux](https://www.curseforge.com/minecraft/mc-mods/applied-flux), right-click the **part** with an empty hand and insert an **Induction Card**. Set the side of the machine touching the part to accept power from the ME network.
