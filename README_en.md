# Simple Container Selector

[English](README_en.md) | [简体中文](README.md) | [MIT LICENSE](LICENSE)

> Author: [SkyScale0707](https://github.com/SkyScale0707) · Target: Minecraft 1.21.2 / Fabric

## Introduction

**Simple Container Selector** is a container item sorting and management mod for **Minecraft 1.21.2 / Fabric**.

It lets players freely create "category tags" in-game (each tag has a display name and a set of allowed items), bind a tag to a container such as a chest, and deposit matching items from the inventory into the currently open container with one click (**deposit only, never withdraw**). The UI follows the style of Inventory Management: a row of small icon buttons is injected directly into the left side of the container panel, without opening a separate window.

- **Mod ID**: `simple-container-selector`
- **Environment**: Minecraft `1.21.2` (Yarn `1.21.2+build.1`), Fabric Loader `>= 0.20.1`, Fabric API `0.106.1+1.21.2`, Java 21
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
- In Fabric API 0.106.1 for Minecraft 1.21.2, Data Attachments are server-side persistence only and are not synced to the client; this mod reads binding data from the real integrated-server objects through its singleplayer bridge.

### Left-Side Button Column on Container Screens

When a supported container is opened, 5 small 14×14 icons appear on the **left** side of the container panel, from top to bottom (hover to show tooltips):

| Position | Icon | Function |
| --- | --- | --- |
| 1 | Status icon (`allow_use` / `deny_use`) | **Status display**: shows a green check when tags are allowed (tag mode enabled), otherwise a red cross; not clickable |
| 2 | `allow_selector` | Toggles the tag mode switch of the current container |
| 3 | `add_tags` | Opens the **combined tag configuration screen** (tag selection / item editing) |
| 4 | `sort_by_tag` | **Deposit by tag**: moves matching items from the inventory into the container using vanilla `QUICK_MOVE` (deposit only, sent as fast as possible within the same frame) |
| 5 | `set_the_current_as_tag` | **Exports items already in the current container** as a draft tag: opens the configuration screen pre-filled with the item types present in the container; name it and confirm to create a new tag |

<p align="center">
  <img src="screenshot/基础界面展示(4个按钮).png" alt="Left-side button column on the container screen" width="720">
</p>

<p align="center"><i>In-game view: the button column on the left side of the container screen (the top icon is the status display; the other 4 are clickable buttons; buttons on the right belong to other sorting mods installed alongside)</i></p>

<p align="center">
  <img src="screenshot/关闭tag分类效果.png" alt="Tag mode disabled state" width="720">
</p>

<p align="center"><i>When tag mode is disabled, the status icon turns into a red cross; hovering allow_selector shows the "Tag mode: OFF, click to enable" tooltip</i></p>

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

<p align="center">
  <img src="screenshot/定义tag界面.png" alt="Tag configuration screen" width="720">
</p>

<p align="center"><i>Tag configuration screen: tag list on the left, name field and main item display on the right, player hotbar at the bottom, and the + / − / CRLF buttons at the top</i></p>

<p align="center">
  <img src="screenshot/定义tag界面(其他模组，这里以传送石碑为例子).png" alt="Defining a tag for modded items (Waystones example)" width="720">
</p>

<p align="center"><i>Items are chosen from the registry, so items from other mods can be tagged too (shown here with items from the Waystones mod)</i></p>

### Sign Naming Integration (`inject_text`)

A two-way naming convenience between containers and signs (**not a hard binding**; nothing is synced automatically):

- **Container → Sign (inject name)**:
  - Place a standing or wall sign attached to a container that has a bound tag (or right-click an existing sign to edit it; **hanging signs are not supported**). Supported attached blocks: chests, trapped chests, barrels, and shulker boxes.
  - An `inject_text` button appears on the left side of the sign edit screen; clicking it takes the tag's plain-text name (without colors/styles), truncates it to fit the sign's per-line width limit (vanilla 90px), and writes it to the **second line only** (overwriting its previous content); other lines are untouched. The edit is saved by vanilla when editing finishes.
- **Sign → New tag on container (read name)**:
  - When `set_the_current_as_tag` is clicked on a container with an attached sign, the mod scans attached standing/wall signs (both halves of a double chest are checked; front text first, falling back to back text), reads the second line, and pre-fills it into the name field of the draft `config_table` screen so it can be edited before creating the tag.

<p align="center">
  <img src="screenshot/tag命名注入命名牌效果展示.png" alt="Sign name injection button in the sign edit screen" width="720">
</p>

<p align="center"><i>The inject_text button on the left side of the sign edit screen: hovering shows "Inject tag name ..., writes the name to the second sign line"; clicking writes the attached container's tag name into the second line</i></p>

## Usage

1. Place the mod JAR into the game's `mods` folder (Minecraft 1.21.2, Fabric Loader, Fabric API 0.106.1+1.21.2, and Java 21 must be installed).
2. Enter a singleplayer world and open a supported container such as a chest, barrel, shulker box, chest minecart, or chest boat; the button column appears on the left side of the container panel.
3. Click the 3rd button (`add_tags`) to open the tag configuration screen:
   - Enter a new tag name in the top name field and click `+` to create a tag (or left-click an existing tag);
   - Click an item in the bottom hotbar and then `+` to add it to the current tag; click an item in the main display above and then `−` to remove it;
   - Click **CRLF** to save the configuration and assign the currently selected tag to this container, automatically returning to the container screen.
4. Alternatively, click the 5th button (`set_the_current_as_tag`) to directly export the items already in the container: enter a name in the name field and click `+`, or click **CRLF** directly, to create and apply the new tag. If the container has an attached standing/wall sign, the name field is pre-filled with the sign's second line for convenient editing.
5. Click the 2nd button (`allow_selector`) to enable tag mode; the status icon changes to `allow_use` (green check).
6. Click the 4th button (`sort_by_tag`); matching items in the inventory are moved into the container in one go; only deposits are performed—existing items in the container are never withdrawn.
7. **Sign name injection**: attach a standing or wall sign to a tagged chest / trapped chest / barrel / shulker box (or right-click an existing sign to edit it), then click the `inject_text` button on the left side of the sign edit screen; the tag name is truncated to the line width limit and written to the sign's second line.
8. Press `Esc` to return from the configuration screen to the container screen; selecting a tag in the left column or creating one with `+` does not change the container binding until CRLF is clicked.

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

Container bindings are stored as persistent attachments on the container object itself via the Fabric Data Attachment API (server-side only on 1.21.2 and read directly through the singleplayer bridge):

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
