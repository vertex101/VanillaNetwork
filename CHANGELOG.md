# Changelog

## Unreleased

- Updated to Minecraft 26.4.1. NeoForge for it is still in beta, and needs to be 26.4.1.12-beta or newer.

## 0.6.0 (2027-01-02)

- **Processing recipes:** put a Crafter Connector on a furnace or another machine instead of a Crafter, and set what goes in, what comes out and how many to keep. It sends ingredients until there are enough. It switches by itself, depending on the block it's attached to.
- JEI's + button sets processing recipes too, from any kind of recipe that has items.

## 0.5.0 (2026-12-31)

- **Facade Cable:** a cable the size of a full block that can look like another block, so you can run your network through walls and floors. Right-click it with a solid block to copy its look; the block isn't used up. Sneak and right-click with an empty hand to clear it.
- Right-click a Network Cable with a Facade Cable to swap it in place and get the cable back.

## 0.4.1 (2026-12-31)

- The Redstone Upgrade is 2.5 times faster: it now crafts a set every 0.4 seconds, the pace of a hopper.
- Import Connectors take up to a stack at a time from the container in front of a Crafter, so they keep up with it.
- Fixed items being counted twice when a network reached the same storage in two ways, such as through a Sophisticated Storage controller and a chest attached to it.

## 0.4.0 (2026-12-30)

- **Crafter Connector:** keeps a vanilla Crafter supplied from the network. Set a recipe and how many to keep in stock, and it loads one full set of ingredients at a time. Give the Crafter a redstone pulse to craft each set.
- **Redstone Upgrade:** use it on a Crafter Connector, and the connector sends the pulse itself each time it loads a set. Break the connector to get it back.
- JEI's + button sets the recipe of a Crafter Connector.

## 0.3.0 (2026-12-30)

- **Import Connector:** moves items out of a container and into the network, at the speed of a hopper. Its filter chooses what to take.
- **Export Connector:** keeps a container stocked from the network. The stack size of each listed item is the amount to keep.
- All three kinds of connector fit around the same cable, and each has its own color.

## 0.2.0 (2026-12-29)

- One block can now hold a cable and a connector on each of its sides, so a single cable can link up to six containers. Use a connector on a container next to a cable, or on the cable itself, to add it.
- Each connector in the block keeps its own filter and priority, and can be broken on its own.
- Connectors from older versions are converted when their chunk loads, and keep their settings.

## 0.1.2 (2026-12-26)

- The Crafting Terminal now has its own front with a crafting grid, so you can tell it apart from the Network Terminal.

## 0.1.1 (2026-12-26)

- Vanilla Network is now licensed under MIT, so you're free to use it in modpacks.
- No gameplay changes. Worlds from 0.1.0 work as they are.

## 0.1.0 (2026-12-26)

First release, for Minecraft 26.3 on NeoForge.

- **Network Connector:** links a chest, barrel or other container to the network. It's a flat panel that shares its block with the cable.
- **Network Cable:** joins connectors and terminals, up to 64 blocks from the terminal.
- **Network Terminal:** shows everything in the linked containers. Take items out, put them in, search by name or mod, and sort by name or amount.
- **Crafting Terminal:** a terminal with a crafting grid that refills itself from the network.
- **Connector filters:** choose what the network may store in each container, and set which ones fill first.
- **Binder Mix and Binder:** made from clay, gravel, sand and dirt, and used to craft cable.
- **JEI support (optional):** fill the crafting grid from a recipe with the + button.
