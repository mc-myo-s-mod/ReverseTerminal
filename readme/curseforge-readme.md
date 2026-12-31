<div style="text-align: center">
  <h1>Reverse Terminal</h1>
</div>
<p style="text-align: center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

**Access your ME network from a machine or container screen.** Take ingredients from storage, put them straight into the machine and request more through AE2 autocrafting.

## ME Reverse Terminal

Mount the part on an ME cable so its front touches a machine or container. When you open the machine or container, your ME storage appears beside its inventory.

Connect several networks to the same machine to get a separate panel for each one.

## Reverse Terminal Card

With [AE2 Wireless Terminals (AE2WTLib)](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2-wireless-terminals), put a **Reverse Terminal Card** in an upgrade slot of a wireless terminal linked to your ME network.

Keep the terminal in your **inventory** or a compatible **Curios slot**. Open any supported machine or container, even one without a part. There's no need to hold or open the wireless terminal.

Normal wireless range and power limits apply. Collapsing the panel stops idle battery drain. If a part or an open ME terminal already shows the same network, the card skips it.

## Floating Terminal

* Search, sort and filter items and fluids. Switch to **Craftable** with the second button on the left toolbar to see a **+** in place of each stack count.
* Use AE2's crafting screens and return to your container with your search and scroll position intact.
* Expanded panels find free space around the inventory and remember their layout by menu type. Collapsed buttons stack along the left edge by default. Containers with the same screen class share button positions.

## Controls

| Action | Control |
| --- | --- |
| Store items from your inventory | With an empty cursor, **Alt + left-click** a stack or **Alt + drag** across several stacks |
| Take items from ME storage | In the default view, **left-click** for a stack or **right-click** for one item. **Shift + left-click** moves items to your inventory in any view. |
| Empty a bucket | **Right-click** an empty ME slot with a filled bucket |
| Fill a bucket | **Left-click** a stored fluid with an empty bucket |
| Request autocrafting | **Middle-click** a craftable item or **left-click** it in **Craftable** view. In the default view, left-clicking a `+` entry with an empty cursor opens crafting only if the network cannot supply the item. |
| Check crafting jobs | Click the hammer beside the search field |
| Move or resize the panel | Drag the gap beside the search field or the bottom-right corner |
| Move a collapsed button | Hold **Alt** and left-drag the arrow button. **Alt + middle-click** resets that button. |
| Reset position and size | **Middle-click** the gap beside the search field |

With multiple networks open, click the destination panel before using **Alt + left-click**.

## Compatibility

The part works with vanilla chests, barrels and hoppers. The table shows examples tested with RT 0.4.0.

| Mod | Examples | Tested on |
| --- | --- | --- |
| [Sophisticated Storage](https://www.curseforge.com/minecraft/mc-mods/sophisticated-storage) | Barrels, iron barrels and chests | 1.20.1, 1.21.1, 26.1.2 |
| [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks) | Backpacks placed in the world | 1.20.1, 1.21.1, 26.1.2 |
| [Mekanism](https://www.curseforge.com/minecraft/mc-mods/mekanism) | Enrichment Chamber, Crusher and Basic Smelting Factory | 1.20.1, 1.21.1 |
| [Immersive Engineering](https://www.curseforge.com/minecraft/mc-mods/immersive-engineering) | Wooden Crate and Reinforced Crate | 1.20.1, 1.21.1 |
| [Thermal Expansion](https://www.curseforge.com/minecraft/mc-mods/thermal-expansion) | Redstone Furnace and Pulverizer | 1.20.1 |

Press **R** for recipes or **U** for uses. Search sync works with JEI on all three versions and with EMI and REI on 1.20.1 and 1.21.1. REI and PF-EMI on 26.1.2 use separate search fields.

With [Applied Flux](https://www.curseforge.com/minecraft/mc-mods/applied-flux), insert an **Induction Card** into the part to power the adjacent machine. Set the side facing the part to accept power from the ME network.
