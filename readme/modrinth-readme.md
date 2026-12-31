<h1 align="center">Reverse Terminal</h1>
<p align="center">
  <img src="https://img.shields.io/badge/Forge-1.20.1-43536B?style=flat-square" alt="Forge 1.20.1">
  <img src="https://img.shields.io/badge/NeoForge-1.21.1%20%7C%2026.1.2-D65F25?style=flat-square" alt="NeoForge 1.21.1 and 26.1.2">
</p>

**Reverse Terminal** adds a floating ME terminal to machine and container screens. Move items, fill or empty buckets and request AE2 autocrafting while you work.

## ME Reverse Terminal

Mount the part on an ME cable so its front touches a machine or container. When you open the machine or container, your ME storage appears beside its inventory.

Connect several networks to the same machine to get a separate panel for each one.

## Reverse Terminal Card

With [AE2 Wireless Terminals (AE2WTLib)](https://modrinth.com/mod/applied-energistics-2-wireless-terminals), put a **Reverse Terminal Card** in an upgrade slot of a wireless terminal linked to your ME network.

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
| [Sophisticated Storage](https://modrinth.com/mod/sophisticated-storage) | Barrels, iron barrels and chests | 1.20.1, 1.21.1, 26.1.2 |
| [Sophisticated Backpacks](https://modrinth.com/mod/sophisticated-backpacks) | Backpacks placed in the world | 1.20.1, 1.21.1, 26.1.2 |
| [Mekanism](https://modrinth.com/mod/mekanism) | Enrichment Chamber, Crusher and Basic Smelting Factory | 1.20.1, 1.21.1 |
| [Immersive Engineering](https://modrinth.com/mod/immersiveengineering) | Wooden Crate and Reinforced Crate | 1.20.1, 1.21.1 |
| [Thermal Expansion](https://modrinth.com/mod/thermal-expansion) | Redstone Furnace and Pulverizer | 1.20.1 |

Press **R** for recipes or **U** for uses. Search sync works with JEI on all three versions and with EMI and REI on 1.20.1 and 1.21.1. REI and PF-EMI on 26.1.2 use separate search fields.

With [Applied Flux](https://modrinth.com/mod/appflux), insert an **Induction Card** into the part to power the adjacent machine. Set the side facing the part to accept power from the ME network.
