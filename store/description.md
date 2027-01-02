# Vanilla Network

See and use everything in your chests from one screen, early in the game and without power.

Put a connector on each chest or barrel, join them with cable, and open a terminal. **Your items never leave your chests.** The network only shows you what's in them, so you can still open any chest by hand, and breaking a cable never costs you an item.

## Features

- **One list for all your storage.** Search by name, or type `@` and a mod's name to see only that mod's items. Sort by name or amount.
- **Take out and put in.** Click or shift-click, just like a chest.
- **Crafting terminal.** Craft straight from your storage. The grid refills itself from the network after each craft.
- **Filters and priorities.** Decide what each container may be given and which ones fill first.
- **Import and export connectors.** Move items in and out of furnaces, farms and other containers automatically, at the speed of a hopper.
- **Simple autocrafting.** A Crafter Connector keeps a vanilla Crafter, a furnace or another machine supplied, and stops when you have enough.
- **Hidden cables.** Facade Cables take the look of a solid block, so they disappear into walls and floors.
- **JEI support (optional).** Press + on a recipe to fill the crafting grid from your network, or to set a Crafter Connector's recipe.
- **No power, and no cost to run.**

## Getting started

1. Mix a clay ball, gravel, sand and dirt to make 4 **Binder Mix**, then smelt it into **Binder**.
2. Craft some **Network Cable**, **Network Connectors** and a **Network Terminal**.
3. Place a connector on each chest or barrel you want to link.
4. Run cable from the connectors to the terminal. One block has room for a cable and a connector on each side, so a single cable can link several chests.
5. Right-click the terminal.

## Recipes

| Item | Ingredients | Makes |
|---|---|---|
| Binder Mix | Clay ball, gravel, sand or red sand, dirt (any arrangement) | 4 |
| Binder | Smelt Binder Mix | 1 |
| Network Cable | 3 copper ingots in the middle row, 6 Binder above and below | 8 |
| Facade Cable | Network Cable and a Binder (any arrangement) | 1 |
| Network Connector | Hopper in the center, a copper ingot on each of its 4 sides | 4 |
| Import Connector | Network Connector and a hopper (any arrangement) | 1 |
| Export Connector | Network Connector and a dropper (any arrangement) | 1 |
| Crafter Connector | Network Connector, redstone dust and a crafting table (any arrangement) | 1 |
| Redstone Upgrade | Redstone repeater, redstone torch and a copper ingot (any arrangement) | 1 |
| Network Terminal | 5 planks, 2 copper ingots, 1 glass, 1 redstone dust | 1 |
| Crafting Terminal | Network Terminal and a crafting table | 1 |

## Filters

Right-click a connector to choose what the network may store in its container: anything, only the items you list, everything except them, or nothing. "Nothing" is handy for furnaces, because you can take the results out without the network putting items in.

Filters never hide items or stop you taking them out.

## Import and export

- **Import Connector (blue):** takes items out of its container and stores them in the network. If there's no room, they stay where they are.
- **Export Connector (gold):** keeps its container stocked. List an item, and the stack size is the amount to keep: 16 coal means 16 coal. Right-click a slot to change it by one.

To run a furnace, use an export connector on top for what you want to smelt, another on the side for fuel, and an import connector below for the results.

Containers with only an import or export connector don't show up in the terminal.

## Autocrafting

1. Put a chest or barrel at the front of a vanilla Crafter to catch the results.
2. Put a **Crafter Connector (gray)** on any other side of the Crafter. Open it, lay out a recipe, and choose how many to keep.
3. Put an Import Connector on the chest or barrel, so the results go into your network.

The connector loads one full set of ingredients at a time, and each redstone pulse crafts one set. Use a **Redstone Upgrade** on the connector and it sends the pulse itself, once for every set it loads, up to 2.5 sets a second.

It uses exactly the items you laid out, so named or enchanted ones are safe. Ingredients that must be crafted first need their own Crafter.

## Furnaces and other machines

A Crafter Connector on anything other than a Crafter uses a processing recipe: you set what goes in, what comes out, and how many to keep. For a furnace:

1. Put the **Crafter Connector** on top. Open it, put the ingredient on the left and the result on the right, or press + on a smelting recipe in JEI.
2. Put an **Export Connector** on a side, and list your fuel.
3. Put an **Import Connector** below to bring the results into your network.

It only sends ingredients while you have fewer than you want to keep, and no more than two sets at a time. Machines from other mods work if they take items from the side the connector is on.

## Hiding cables

- **Give it a look:** right-click a Facade Cable with a solid full block, such as stone bricks or planks. The block isn't used up.
- **Clear the look:** sneak and right-click with an empty hand.
- **Hide cables you already have:** right-click a Network Cable with a Facade Cable to swap it. You get the cable back.

Blocks you can see through, such as glass and leaves, can't be used as a look.

## Good to know

- A network reaches up to 64 blocks from the terminal, measured along the cable.
- Only containers in loaded chunks are shown.
- Networks that touch become one network.
- Breaking a connector clears its filter.
- To remove one connector from a shared block, break its panel. Breaking the cable in the middle removes everything in that block.
- Containers from other mods should work if they support NeoForge's standard item storage. If one doesn't, please report it.

## Requirements

- Minecraft 26.4.1 with NeoForge 26.4.1.12-beta or newer
- Needed on both the client and the server
- JEI is optional

Free to use in modpacks. Licensed under MIT.
