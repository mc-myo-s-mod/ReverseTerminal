<h1 align="center">Reverse Terminal</h1>
<p align="center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

Interact with your AE2 ME network and request autocrafting directly from machine and container screens through a floating terminal.

## How it works

Open a barrel, take oak logs from your ME network, and put them straight into the barrel. If you need planks instead, request a batch from AE2 and return to the same barrel with your search intact.

## Setup

Install **Reverse Terminal**, [Applied Energistics 2](https://modrinth.com/mod/ae2) and [Myotus Lib](https://modrinth.com/mod/myotus-lib) on both the client and server. Choose builds for the same Minecraft version and loader.

1. Craft an **ME Reverse Terminal** with one ME Terminal, one Formation Core and one Annihilation Core. The recipe is shapeless and fits in your 2×2 crafting grid.
2. Attach the part to a powered ME cable with **one free channel**. Place the machine or container directly against the front of the part.
3. **Open the machine or container** as usual. The ME terminal appears beside its inventory.

## Controls

| Action | Control |
| --- | --- |
| Find items and fluids | Type in the search field. Use the left toolbar to sort results and filter storage types. |
| Store a stack | Alt + left-click it in your inventory with an empty cursor |
| Take a stack or one item | Left-click or right-click an item in ME storage |
| Empty or fill a bucket | Right-click an empty ME slot with a filled bucket, or left-click a fluid with an empty bucket |
| Request autocrafting | Middle-click or Ctrl + left-click a craftable item |
| Check crafting jobs | Click the hammer beside the search field |
| Move, resize or reset | Drag the gap beside the search field, drag the bottom-right corner or middle-click the gap |

## Tested containers and machines

Reverse Terminal works with vanilla chests, barrels and hoppers. The table lists modded blocks tested with RT 0.4.0. Other blocks with standard container screens may work too.

| Mod | Examples | Tested on |
| --- | --- | --- |
| [Sophisticated Storage](https://modrinth.com/mod/sophisticated-storage) | Barrels, iron barrels and chests | 1.20.1, 1.21.1, 26.1.2 |
| [Sophisticated Backpacks](https://modrinth.com/mod/sophisticated-backpacks) | Backpacks placed in the world | 1.20.1, 1.21.1, 26.1.2 |
| [Mekanism](https://modrinth.com/mod/mekanism) | Enrichment Chamber, Crusher and Basic Smelting Factory | 1.20.1, 1.21.1 |
| [Immersive Engineering](https://modrinth.com/mod/immersiveengineering) | Wooden Crate and Reinforced Crate | 1.20.1, 1.21.1 |
| [Thermal Expansion](https://modrinth.com/mod/thermal-expansion) | Redstone Furnace and Pulverizer | 1.20.1 |

## Optional integrations

**AE2WTLib.** Combine an ME Reverse Terminal and an Advanced Card to make a **Reverse Terminal Card**. Install it in a linked wireless terminal and carry it in your inventory or a compatible Curios slot. The panel uses wireless range and power. A physical RT takes priority on the same network, and a network already open in an ME storage screen gets no duplicate wireless panel.

Hover over an item or fluid and press **R** for recipes or **U** for uses. Two-way search works with JEI, EMI and REI on 1.20.1 and 1.21.1. On 26.1.2, JEI supports search sync. REI and PF-EMI support lookups with a separate search field.

With [Applied Flux](https://modrinth.com/mod/appflux), right-click the **part** with an empty hand and insert an **Induction Card**. Set the side of the machine touching the part to accept power from the ME network.
