# Simple Container Selector

## Introduction

**Simple Container Selector** is a **simple, vanilla-style** container item sorting and management mod.

It lets players freely create "category tags" in-game (each tag has a display name and a set of allowed items), bind a tag to a container such as a chest, and deposit matching items from the inventory into the currently open container with one click (**deposit only, never withdraw**). The UI follows the style of Inventory Management: a row of small icon buttons is injected directly into the left side of the container panel, without opening a separate window.

- **Current support**: Singleplayer / integrated server (singleplayer world) environments
- **Supported containers**: Chests / trapped chests (including double chests), barrels, shulker boxes; chest minecarts, chest boats

## Features

### Category Tags

- A tag consists of a **display name** and a set of allowed items.
- Tags support: create, rename, delete, add/remove items, and clear items.
- Tags are **game-level configuration**, independent of world saves and shared across the game.

### Container Tag Binding

- Each container independently stores two states:
  - **Tag mode toggle**: whether "sort/deposit by tag" is enabled;
  - **Bound tag**: the category tag assigned to this container.
- Just like vanilla, double chests are treated as a single container; entity containers such as chest minecarts and chest boats keep their tag when moving or when chunks are unloaded.

### Left-Side Button Column on Container Screens

When a supported container is opened, 5 icons appear on the **left** side of the container panel, from top to bottom (hover to show tooltips):

| Position | Icon | Function |
| --- | --- | --- |
| 1 | Status icon | **Status display**: shows a green check when tags are allowed (tag mode enabled), otherwise a red cross; not clickable |
| 2 | Tag mode switch | Toggles the tag mode of the current container |
| 3 | Tag configuration | Opens the **combined tag configuration screen** (tag selection / item editing) |
| 4 | Deposit by tag | **Deposit by tag**: moves matching items from the inventory into the container (deposit only) |
| 5 | Export as tag | **Exports items already in the current container** as a draft tag: opens the configuration screen pre-filled with the item types present in the container; name it and confirm to create a new tag |

![Left-side button column on the container screen](https://raw.githubusercontent.com/SkyScale0707/Simple-Container-Selector/master/screenshot/%E5%9F%BA%E7%A1%80%E7%95%8C%E9%9D%A2%E5%B1%95%E7%A4%BA%284%E4%B8%AA%E6%8C%89%E9%92%AE%29.png)

*In-game view: the button column on the left side of the container screen (the top icon is the status display; the other 4 are clickable buttons; buttons on the right belong to other sorting mods installed alongside)*

![Tag mode disabled state](https://raw.githubusercontent.com/SkyScale0707/Simple-Container-Selector/master/screenshot/%E5%85%B3%E9%97%ADtag%E5%88%86%E7%B1%BB%E6%95%88%E6%9E%9C.png)

*When tag mode is disabled, the status icon turns into a red cross; hovering the 2nd button shows the "Tag mode: OFF, click to enable" tooltip*

### Combined Tag Configuration Screen

- **Left column**: list of existing tag names (scrollable, with a scrollbar); clicking a tag selects it and shows/edits its items. In draft mode (entered via "Export as tag"), a "New tag" draft row is shown at the top.
- **Right column**:
  - Top **name field**: text entered here sets the current tag's name (in draft mode, it becomes the new tag's name);
  - Middle **9×5 main display**: shows the items contained in the current tag (or draft), scrollable;
  - Bottom **9-slot hotbar**: shows the player's current hotbar items; click to select.
- **Three buttons** (above the panel):
  - **Plus `+`** (when the pointer is in the left column): creates a new tag using the name in the name field; in draft mode, also writes the draft items;
  - **Minus `−`** (when the pointer is in the left column): deletes the selected tag;
  - **CRLF (Enter)**: saves the configured tag, assigns it to the current container, and returns to the container screen.
- **Adding / removing items**:
  - When the pointer is on the right (after clicking an item in the hotbar or the main display): click `+` to add the selected item to the current tag/draft and show it in the main display above; click an already-added item and then `−` to remove it;
  - Items already in the tag are marked with a translucent green overlay; the currently selected item is marked with a gold border.

![Tag configuration screen](https://raw.githubusercontent.com/SkyScale0707/Simple-Container-Selector/master/screenshot/%E5%AE%9A%E4%B9%89tag%E7%95%8C%E9%9D%A2.png)

*Tag configuration screen: tag list on the left, name field and main item display on the right, player hotbar at the bottom, and the + / − / CRLF buttons at the top*

![Defining a tag for modded items (Waystones example)](https://raw.githubusercontent.com/SkyScale0707/Simple-Container-Selector/master/screenshot/%E5%AE%9A%E4%B9%89tag%E7%95%8C%E9%9D%A2%28%E5%85%B6%E4%BB%96%E6%A8%A1%E7%BB%84%EF%BC%8C%E8%BF%99%E9%87%8C%E4%BB%A5%E4%BC%A0%E9%80%81%E7%9F%B3%E7%A2%91%E4%B8%BA%E4%BE%8B%E5%AD%90%29.png)

*Items from other mods can be tagged too (shown here with items from the Waystones mod)*

### Sign Naming Integration

A two-way naming convenience between containers and signs (**not a hard binding**; nothing is synced automatically):

- **Container → Sign (inject name)**:
  - Place a standing or wall sign attached to a container that has a bound tag (or right-click an existing sign to edit it; **hanging signs are not supported**). Supported attached blocks: chests, trapped chests, barrels, and shulker boxes.
  - An inject-name button appears on the left side of the sign edit screen; clicking it takes the tag's plain-text name (without colors/styles), truncates it to fit the sign's per-line width limit, and writes it to the **second line only** (overwriting its previous content); other lines are untouched. The edit is saved by vanilla when editing finishes.
- **Sign → New tag on container (read name)**:
  - When "Export as tag" is clicked on a container with an attached sign, the mod scans attached standing/wall signs (both halves of a double chest are checked; front text first, falling back to back text), reads the second line, and pre-fills it into the name field of the draft configuration screen so it can be edited before creating the tag.

![Sign name injection button in the sign edit screen](https://raw.githubusercontent.com/SkyScale0707/Simple-Container-Selector/master/screenshot/tag%E5%91%BD%E5%90%8D%E6%B3%A8%E5%85%A5%E5%91%BD%E5%90%8D%E7%89%8C%E6%95%88%E6%9E%9C%E5%B1%95%E7%A4%BA.png)

*The inject-name button on the left side of the sign edit screen: hover to see the tooltip; clicking writes the attached container's tag name into the second line*

## Usage

1. Place the mod JAR into the game's `mods` folder (Fabric Loader and Fabric API must be installed).
2. Enter a singleplayer world and open a supported container such as a chest, barrel, shulker box, chest minecart, or chest boat; the button column appears on the left side of the container panel.
3. Click the 3rd button to open the tag configuration screen:
   - Enter a new tag name in the top name field and click `+` to create a tag (or left-click an existing tag);
   - Click an item in the bottom hotbar and then `+` to add it to the current tag; click an item in the main display above and then `−` to remove it;
   - Click **CRLF** to save the configuration and assign the currently selected tag to this container, automatically returning to the container screen.
4. Alternatively, click the 5th button to directly export the items already in the container: enter a name in the name field and click `+`, or click **CRLF** directly, to create and apply the new tag. If the container has an attached standing/wall sign, the name field is pre-filled with the sign's second line for convenient editing.
5. Click the 2nd button to enable tag mode; the status icon changes to a green check.
6. Click the 4th button; matching items in the inventory are moved into the container in one go; only deposits are performed—existing items in the container are never withdrawn.
7. **Sign name injection**: attach a standing or wall sign to a tagged chest / trapped chest / barrel / shulker box (or right-click an existing sign to edit it), then click the inject-name button on the left side of the sign edit screen; the tag name is truncated to the line width limit and written to the sign's second line.
8. Press `Esc` to return from the configuration screen to the container screen; selecting a tag in the left column or creating one with `+` does not change the container binding until CRLF is clicked.

> Tip: Depositing by tag requires the current container to have a **bound tag** and **tag mode enabled**; otherwise a message is shown above the hotbar.

## Commands

All `/selecttags` commands are regular in-game commands (**permission level 0**; usable without OP / cheats).

| Command | Description |
| --- | --- |
| `/selecttags -help` | Lists usage of all subcommands |
| `/selecttags list` | Lists all tags |
| `/selecttags show <id>` | Shows details and item list of the specified tag |
| `/selecttags create <id> <name...>` | Creates a tag |
| `/selecttags delete <id>` | Deletes a tag |
| `/selecttags rename <id> <name...>` | Renames a tag |
| `/selecttags additem <id> <item>` | Adds an allowed item to a tag |
| `/selecttags removeitem <id> <item>` | Removes an item from a tag |
| `/selecttags clearitems <id>` | Clears all items in a tag |

## Credits & Notes

- Item-moving logic in this project was inspired by the operation logic of **Inventory Profiles Next (一键背包整理Next)**;
- GUI assets in this project are adapted from **Inventory Management**;
- There are currently no plans for a Forge/NeoForge port.

## LICENSE

This project is licensed under the [MIT License](https://github.com/SkyScale0707/Simple-Container-Selector/blob/master/LICENSE), Copyright (c) 2026 SkyScale0707.
