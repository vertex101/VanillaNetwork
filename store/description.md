# Vanilla Network

See and use everything in your chests from one screen, early in the game and without power.

Put a connector on each chest or barrel, join them with cable, and open a terminal. **Your items never leave your chests.** The network only shows you what's in them, so you can still open any chest by hand, and breaking a cable never costs you an item.

## Features

- **One list for all your storage.** Search by name, or type `@` and a mod's name to see only that mod's items. Sort by name or amount.
- **Take out and put in.** Click or shift-click, just like a chest.
- **Crafting terminal.** Craft straight from your storage. The grid refills itself from the network after each craft.
- **Filters and priorities.** Decide what each container may be given and which ones fill first.
- **JEI support (optional).** Press + on a recipe to fill the crafting grid from your network.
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
| Network Connector | Hopper in the center, a copper ingot on each of its 4 sides | 4 |
| Network Terminal | 5 planks, 2 copper ingots, 1 glass, 1 redstone dust | 1 |
| Crafting Terminal | Network Terminal and a crafting table | 1 |

## Filters

Right-click a connector to choose what the network may store in its container: anything, only the items you list, everything except them, or nothing. "Nothing" is handy for furnaces, because you can take the results out without the network putting items in.

Filters never hide items or stop you taking them out.

## Good to know

- A network reaches up to 64 blocks from the terminal, measured along the cable.
- Only containers in loaded chunks are shown.
- Networks that touch become one network.
- Breaking a connector clears its filter.
- To remove one connector from a shared block, break its panel. Breaking the cable in the middle removes everything in that block.
- Containers from other mods should work if they support NeoForge's standard item storage. If one doesn't, please report it.

## Requirements

- Minecraft 26.3 with NeoForge 26.3.0.119 or newer
- Needed on both the client and the server
- JEI is optional

Free to use in modpacks. Licensed under MIT.
