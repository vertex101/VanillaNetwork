# Vanilla Network

Early-game, vanilla-friendly storage networks for NeoForge (Minecraft 26.4.1). Items stay in your chests and barrels; the network is only a view of them.

- `gradlew runClient`: start the game with the mod
- `gradlew runGameTestServer`: run the in-game tests
- `gradlew runVisualCheck`: build a sample network and save screenshots to `run/26.4.1/visual/screenshots`
- `gradlew runGallery`: build a storage room and save pictures for the store pages to `run/26.4.1/gallery/screenshots`
- `gradlew build`: build the jar into `build/libs`

## Roadmap
- [x] Project setup, placeable cable, connector and terminal
- [x] Cables connect and find attached containers
- [x] Terminal shows the combined item list
- [x] Take out and put in items
- [x] Search, sorting, recipes and textures
- [x] Crafting terminal
- [x] JEI support for the crafting terminal
- [x] Connector filters
- [x] Several connectors in one block
- [x] Import and export connectors
- [x] Crafter connector
- [x] Facade cable
- [x] Processing recipes for furnaces and other machines

## License
[MIT](LICENSE)
