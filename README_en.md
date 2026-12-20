# Simple Container Selector

## Introduction

**Simple Container Selector** is a container item sorting and management mod for **Minecraft 1.21.1 / Fabric**.

It lets players freely create "category tags" in-game (each tag has a display name and a set of allowed items), bind a tag to a container such as a chest, and deposit matching items from the inventory into the currently open container with one click (**deposit only, never withdraw**). The UI follows the style of Inventory Management: a row of small icon buttons is injected directly into the left side of the container panel, without opening a separate window.

- **Mod ID**: `simple-container-selector`
- **Environment**: Minecraft `1.21.1`, Fabric Loader `>= 0.20.1`, Fabric API, Java 21
- **Current support**: Singleplayer / integrated server (singleplayer world) environments; networking for dedicated multiplayer servers is planned for a later stage
- **Supported containers**: Chests / trapped chests (including double chests), barrels, shulker boxes; chest minecarts, chest boats

## Features

### Category Tags

- A tag consists of a **stable ID** (e.g. `simple-container-selector:xxx`), a **display name** (`Text.name`), and a set of **item IDs**.
- Tags support: create, rename, delete, add/remove items, and clear items; items are matched explicitly by registry name (e.g. `minecraft:stone`).
- Tags are **game-level configuration**, independent of world saves and shared across the game.

### Container Tag Binding

- Each container independently stores two states (Fabric Data Attachment, persisted with the container itself rather than by world coordinates):
  - **Tag mode toggle**: whether "sort/deposit by tag" is enabled;
  - **Bound tag ID**: the category tag assigned to this container.
- Just like vanilla, double chests are treated as a single container (the main half is used for reads and writes); entity containers such as chest minecarts and chest boats keep their tag when moving or when chunks are unloaded.

### Left-Side Button Column on Container Screens

When a supported container is opened, 5 small 14×14 icons appear on the **left** side of the container panel, from top to bottom (hover to show tooltips):

| Position | Icon | Function |
| --- | --- | --- |
| 1 | Status icon (`allow_use` / `deny_use`) | **Status display**: shows a green check when tags are allowed (tag mode enabled), otherwise a red cross; not clickable |
| 2 | `allow_selector` | Toggles the tag mode switch of the current container |
| 3 | `add_tags` | Opens the **combined tag configuration screen** (tag selection / item editing) |
| 4 | `sort_by_tag` | **Deposit by tag**: moves matching items from the inventory into the container using vanilla `QUICK_MOVE` (deposit only, sent as fast as possible within the same frame) |
| 5 | `set_the_current_as_tag` | **Exports items already in the current container** as a draft tag: opens the configuration screen pre-filled with the item types present in the container; name it and confirm to create a new tag |

### Combined Tag Configuration Screen (`config_table`)

- **Left column**: list of existing tag names (scrollable, with a scrollbar); clicking a tag selects it and shows/edits its items. In draft mode (entered via `set_the_current_as_tag`), a "New tag" draft row is shown at the top.
- **Right column**:
  - Top **name field**: text entered here sets the current tag's `name` (in draft mode, it becomes the new tag's name);
  - Middle **9×5 main display**: shows the items contained in the current tag (or draft), scrollable;
  - Bottom **9-slot hotbar**: shows the player's current hotbar items; click to select.
- **Three buttons baked into the texture** (above the panel):
  - **Plus `+`** (when the pointer is in the left column): creates a new tag using the name in the name field (the ID is generated automatically in-game); in draft mode, also writes the draft items;
  - **Minus `−`** (when the pointer is in the left column): deletes the selected tag;
  - **CRLF (Enter)**: saves the configured tag, assigns it to the current container, flushes the config to disk automatically, and returns to the container screen.
- **Adding / removing items**:
  - When the pointer is on the right (after clicking an item in the hotbar or the main display): click `+` to add the selected item to the current tag/draft and show it in the main display above; click an already-added item and then `−` to remove it;
  - Items already in the tag are marked with a translucent green overlay; the currently selected item is marked with a gold border.

## Usage

1. Place the mod JAR into the game's `mods` folder (Fabric Loader and Fabric API must be installed).
2. Enter a singleplayer world and open a supported container such as a chest, barrel, shulker box, chest minecart, or chest boat; the button column appears on the left side of the container panel.
3. Click the 3rd button (`add_tags`) to open the tag configuration screen:
   - Enter a new tag name in the top name field and click `+` to create a tag (or left-click an existing tag);
   - Click an item in the bottom hotbar and then `+` to add it to the current tag; click an item in the main display above and then `−` to remove it;
   - Click **CRLF** to save the configuration and assign the currently selected tag to this container, automatically returning to the container screen.
4. Alternatively, click the 5th button (`set_the_current_as_tag`) to directly export the items already in the container: enter a name in the name field and click `+`, or click **CRLF** directly, to create and apply the new tag.
5. Click the 2nd button (`allow_selector`) to enable tag mode; the status icon changes to `allow_use` (green check).
6. Click the 4th button (`sort_by_tag`); matching items in the inventory are moved into the container in one go; only deposits are performed—existing items in the container are never withdrawn.
7. Press `Esc` to return from the configuration screen to the container screen; selecting a tag in the left column or creating one with `+` does not change the container binding until CRLF is clicked.

> Tip: Depositing by tag requires the current container to have a **bound tag** and **tag mode enabled**; otherwise a message is shown above the hotbar.

## Commands and External Data Storage

### Commands

All `/selecttags` commands are regular in-game commands (**permission level 0**; usable without OP / cheats).

| Command | Description |
| --- | --- |
| `/selecttags -help` | Lists usage of all subcommands |
| `/selecttags list` | Lists all tags (ID, name, item count) |
| `/selecttags show <id>` | Shows details and item list of the specified tag |
| `/selecttags create <id> <name...>` | Creates a tag |
| `/selecttags delete <id>` | Deletes a tag |
| `/selecttags rename <id> <name...>` | Renames a tag |
| `/selecttags additem <id> <item>` | Adds an allowed item to a tag |
| `/selecttags removeitem <id> <item>` | Removes an item from a tag |
| `/selecttags clearitems <id>` | Clears all items in a tag |

Notes:

- If `<id>` omits the namespace, it is automatically expanded to `simple-container-selector:<id>`; use lowercase letters, digits, and `_ - . /`.
- `<item>` accepts item IDs with Tab completion (e.g. `minecraft:stone`).
- When creating a tag via the configuration GUI, its ID is generated automatically as `simple-container-selector:<name.hashCode()><random>` and guaranteed to be unused; commands allow specifying `<id>` directly.

### External Data Storage

Mod data is split into "global tag configuration" and "container binding (in-world NBT)":

#### 1. Global Tag Configuration (outside world saves)

A tag's `id`, `name`, and `items` are stored in a JSON file:

```
<game directory>/config/simple-container-selector/selectortags.json
```

In a development environment this is `run/config/simple-container-selector/selectortags.json`. Example structure:

```json
{
  "tags": [
    {
      "id": "simple-container-selector:building_blocks",
      "name": "Building Blocks",
      "items": [
        "minecraft:stone",
        "minecraft:oak_planks"
      ]
    }
  ]
}
```

- The file is written immediately after every tag CRUD change and when clicking CRLF in the configuration screen.
- A missing or empty file is treated as "no tags"; on load, invalid or duplicate ID entries are skipped gracefully, and item IDs from uninstalled mods are preserved but never match.

#### 2. Container Binding Data (inside world saves)

Container bindings are stored on the container object itself via the Fabric Data Attachment API:

- **Block containers** (chests/trapped chests, barrels, shulker boxes): block entity NBT;
- **Entity containers** (chest minecarts, chest boats): entity NBT;
- Path: under `fabric:attachments`:

| NBT key | Type | Description |
| --- | --- | --- |
| `simple-container-selector:tag_mode` | Byte (`1b` on / `0b` off; absent means off) | Whether sort/deposit-by-tag mode is enabled |
| `simple-container-selector:container_tag` | String (tag ID) | The tag bound to the container; present only after a tag is assigned via CRLF |

Example (`/data get block <x> <y> <z>`):

```snbt
{
  fabric: {
    attachments: {
      "simple-container-selector:tag_mode": 1b,
      "simple-container-selector:container_tag": "simple-container-selector:33778090.1503683353414782"
    }
  },
  id: "minecraft:chest",
  ...
}
```

- Attachments for double chests are stored uniformly on the main half (the vanilla `FIRST` / `RIGHT` half); inspecting the other half may not show the key.
- Entity containers can be inspected with `/data get entity <selector>`.

## Credits & Notes

- Item-moving logic in this project was inspired by the operation logic of **Inventory Profiles Next (一键背包整理Next)**;
- GUI assets in this project are adapted from **Inventory Management**;
- There are currently no plans for a Forge/NeoForge port.

## LICENSE

This project is licensed under the [MIT License](LICENSE), Copyright (c) 2026 SkyScale0707.
