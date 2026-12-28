---
navigation:
  title: ME Reverse Terminal
  icon: reverseterminal:reverse_terminal
  position: 82
categories:
  - reverseterminal
item_ids:
  - reverseterminal:reverse_terminal
  - reverseterminal:reverse_terminal_card
---

# ME Reverse Terminal

<ItemImage id="reverseterminal:reverse_terminal" scale={3} />

Attach the terminal to the side of an ME cable facing a chest or machine. Place the chest or machine directly against the terminal. Once the cable has power and a free channel, open the chest or machine to see ME storage beside it.

## Reverse Terminal Card

<ItemImage id="reverseterminal:reverse_terminal_card" scale={2} />

With AE2 Wireless Terminals (AE2WTLib), you can use the floating panel without attaching a part to each machine. Craft a **Reverse Terminal Card** by combining an ME Reverse Terminal with an Advanced Card.

1. Insert the card into an upgrade slot of a charged wireless terminal linked to your ME network.
2. Keep the terminal in your inventory or equip it in a compatible Curios slot.
3. Open a supported machine or container. The panel appears automatically. You can leave the wireless terminal in its slot.

The terminal's range and power limits apply. Collapse the panel to stop its idle battery drain. If a part connects to the same network, its panel takes priority. The card also skips the network you are already viewing in an ME terminal.

## Induction Card

With **Applied Flux**, the ME Reverse Terminal part can supply the machine in front of it with FE stored on the ME network.

1. Right-click the **part** with an empty hand and place one **Induction Card** in its upgrade slot. If the machine would cover the part, install the card first.
2. Set the side of the machine touching the part to accept energy.

The part supplies power while it is online, even with the screen closed. Make sure the network has FE in storage. The AE power that runs the network does not supply the machine.

## Connect more than one network

Attach parts from different ME networks to different faces of the same container. Each network gets one panel, even if several parts share that network. Storage, filters and crafting requests belong to the panel you use. With recipe viewer search sync enabled, the panels share the viewer’s query.

Click **−** to collapse the panel into a double-arrow button tinted by its cable. Tabs stack down the left edge of the inventory. For **Alt + left-click**, click the destination panel first. If you haven't selected a panel, the first expanded one receives the stack. With all panels collapsed, RT leaves inventory clicks to the machine.

## Find items

Type in the search field above the slots. Right-click the field to clear it. If Search Sync is available in the terminal settings, turn it on to share the search text between the terminal and your recipe viewer. You can type in either field.

Use the top button on the left to change the sort order. Right-click it to reverse the order. The buttons below it control what to display, which storage types to include and the terminal settings.

## Move items and fluids

- **Alt + left-click** a stack in your inventory or hotbar with an empty cursor to store it in the ME network. Any items that do not fit stay in the slot.
- To store an item held on the cursor, click an item slot or an empty slot in the terminal. Left-click to store the stack or right-click to store one.
- With an empty cursor in the default view, left-click a stored item to take up to a stack or right-click to take one. **Shift + left-click** moves items directly to your inventory, even in the **Craftable** view.
- To store just the fluid, hold a filled bucket and right-click an empty terminal slot. The empty bucket stays on the cursor. To refill it, left-click the stored fluid.

## Request crafting

With an empty cursor, **middle-click** a craftable item to request more. If the item is out of stock, you can also **left-click** it.

To request crafts with a left-click even when items are in stock, use the second button on the left toolbar to switch to **Craftable**. A plus sign (+) replaces the stack count in this view.

Enter the quantity, review the ingredients and select a crafting CPU. Click the hammer beside the search field to view running jobs. Its number shows how many crafting CPUs are busy.

## Move and resize the panel

Drag the gap between the search field and the minimize button to move the panel. Drag the bottom-right corner to resize it. Middle-click the gap to reset both the position and size. Click the minus button to collapse the panel, then click its tab to reopen it.

## Recipe

<RecipeFor id="reverseterminal:reverse_terminal" />
