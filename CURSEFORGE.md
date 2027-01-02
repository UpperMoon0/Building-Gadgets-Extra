# Building Gadgets Extra

Building Gadgets Extra is an addon for **Building Gadgets** and **Building Gadgets 2** that gives builders more freedom and makes copied builds easier to reuse.

Everything fits into the familiar Building Gadgets workflow, so the extra controls stay close to the tools you already use.

![A translucent gold pyramid above a forest beside the Patterns panel showing dimensions of 5 × 3 × 5 and a count of 43 blocks](https://raw.githubusercontent.com/UpperMoon0/Building-Gadgets-Extra/main/docs/screenshots/pyramid-preview.png)

*Choose **Build → Patterns → Pyramid** on the Builder’s Multitool. Adjust the dimensions and check the preview in your world before placing the blocks. Shown on Forge 1.20.1.*

## Current Features

### Template Mirroring

- Flip a copied build left-to-right with **Mirror Horizontal**.
- Turn it upside down with **Mirror Vertical**.
- Use mirroring with the **Copy Paste Gadget** and, where available, the **Cut Paste Gadget**.
- Find the mirror buttons directly in the radial menu whenever the gadget is ready to paste.
- Stairs, doors, chests, and other directional blocks turn with the mirrored build.

On the Builder’s Multitool, open **Select → Paste**. Use the horizontal or vertical arrows to mirror the build, then adjust **Paste offset** to line it up.

![Paste controls with horizontal and vertical mirror buttons, Replace blocks enabled and X, Y and Z offsets](https://raw.githubusercontent.com/UpperMoon0/Building-Gadgets-Extra/main/docs/screenshots/paste-controls.png)

### Save and Reuse Your Builds

- Save the build held by your gadget as a standard Minecraft structure file on your computer.
- Load a saved build into the **Copy Paste Gadget** whenever you are in Paste mode.
- Choose the file with your normal Windows, macOS, or Linux file picker—no commands or extra menus required.
- Take builds from one singleplayer world or multiplayer server to another.
- Keep saved builds in the default `.minecraft/building_gadgets_extra/structures` folder, or choose another folder.
- Preserve block geometry and orientation through the structure-file workflow.

Saved builds use Minecraft's standard `.nbt` structure format, so they can also be used with vanilla Structure Blocks. Mobs and other entities are not included.

For multiplayer safety, external structure files can only be imported into the Copy Paste Gadget while it remains in Paste mode. Uploads stay bound to the initiating gadget/profile and are revalidated through final commit, so switching gadget, multitool profile, or mode aborts the pending import. Imported block-entity NBT is deliberately stripped, so inventories and other arbitrary block-entity contents from a local file are **not** restored onto a server. Building Gadgets 2 ports also sanitize imported block states through upstream validation.

By default, imports are limited to a 100,000-position bounding volume, an 8 MiB compressed transfer, and a 64 MiB decoded-NBT budget. The volume includes air inside the declared dimensions. Concurrent transfers are also capped per player.

### Builder's Multitool

The Builder's Multitool combines the supported gadget roles into one physical endgame tool. Each virtual profile keeps its own mode, range/settings, template identity and undo history, while the tool shares one FE battery. Bound inventory position and side are profile-local as well, and energy use follows the currently active gadget profile.

The server setting `multitoolRangeMultiplier` defaults to 2.0 (allowed: 1.0-4.0), doubling targeting reach for every profile, Build To Me distance, Build/Exchange range, and destruction dimensions. With normal upstream settings, targeting becomes 64 blocks and the Build/Exchange range cap becomes 30. `multitoolMaxRange=0` follows the multiplier; values 1-4096 override the Build/Exchange cap. Existing values such as 32 are preserved. Set `nativeMaxRange` from 1 to 64 for ordinary BG2 Build and Exchange tools. Its default is 15.

Creative players can use the multitool with an empty FE battery. Survival players still require and consume the configured energy for the corresponding gadget profile.

## Dependencies

Install [PacketWeave 0.1.3+](https://www.curseforge.com/minecraft/mc-mods/packetweave) on both server and client. Clients also require [OpenUI MC 0.0.13+](https://www.curseforge.com/minecraft/mc-mods/openui-mc). Use the matching Minecraft/loader build for each dependency, together with Building Gadgets or Building Gadgets 2 below.

## Multiplayer

Building Gadgets Extra works in singleplayer and multiplayer. For multiplayer, install it on the server and on each player's client. Every player keeps their own saved-build collection on their computer, while gadget/template changes remain server-authoritative.

## Supported Versions

- Minecraft 26.1.2 with NeoForge and Building Gadgets 2 1.4.6+ (compiled against 26.1.2.3)
- Minecraft 1.21.1 with NeoForge and Building Gadgets 2 1.3.9+ (compiled against 21.1.1)
- Minecraft 1.20.1 with Forge and Building Gadgets 2 1.0.8+
- Minecraft 1.16.5 with Forge and Building Gadgets 3.8.4+

The dependency ranges have no arbitrary upper bound. Use the artifact for the matching Minecraft and loader version; newer upstream versions are accepted by metadata but still require compatibility testing when upstream APIs change.

### Server upload permissions

Structure uploads stay open when the server starts without a policy file. A missing or invalid file during manual reload disables uploads and reports command failure. In `config/buildinggadgetsextra-uploads.properties`, set `uploadPolicy=OPERATORS` for operators and listed moderators, `ALLOWLIST` for listed players only, or `DISABLED` to block all uploads. Use `uploadAllowedUuids` and `uploadDeniedUuids` for comma-separated UUIDs. Denials win. Exports remain available.

Players can check their own access with `/bge uploads`. Admins can apply file edits with `/bge uploads reload` and check an online player with `/bge uploads check <player>`.

### Multitool controls

Tap the gadget menu key (G by default) for the wheel. Hold for at least 180 ms, point beyond the center and release to switch directly. A tap or a release near the center leaves the wheel open. The top-left HUD follows your held Multitool.

![Builder’s Multitool wheel with Build selected and Replace, Select, Move and Remove around the center](https://raw.githubusercontent.com/UpperMoon0/Building-Gadgets-Extra/main/docs/screenshots/multitool-wheel.png)

| Wheel | Use |
|---|---|
| Build | Place blocks with ordinary right-click controls or plan a shape. |
| Replace | Exchange existing blocks using the Exchange profile. |
| Select | Copy a region, paste a template or open the library. |
| Move | Review a Cut selection and place it once. |
| Remove | Adjust the Destruction profile. |

When the multitool opens Adjust Selection, use the **Select** panel. Enter both corners or use **+** and **-** to change a coordinate by one. **World** edits absolute block positions. In **Relative**, Start moves the whole region and End measures from the new Start. Press Enter to save. **Clear selection** forgets the corners and leaves the world intact. In Paste, type an offset or use **+** and **-** on X, Y or Z to move the preview one block at a time (-16 to 16). **Reset offset** returns all three to zero. The same panel handles removal dimensions.

On BG2, **Replace blocks** shows the current setting for Select or Move. **On** lets a paste overwrite existing blocks and destroys their drops. Workshop templates skip air in the source. Destination filters and server restrictions still apply. Ordinary Building Gadgets items retain their own screens.

Workshop pastes apply the X, Y and Z paste offsets after aligning the target to the grid, including on pinned targets. If you pinned a paste before 0.0.11, pin it again before using a nonzero offset. Changing offsets or replacement invalidates the previous preview. Review again before confirming.

Changes save automatically after a short pause. If the server rejects a change, the editor shows the error and restores the last accepted settings. Close the editor with **X** to aim. Changing a setting never places blocks.

On BG2, **Material** opens the palette directly. An empty palette uses the gadget selection. Choose **Add block** once for a single material or repeat to mix blocks. Select a row to replace just that entry. Removing the last entry restores the gadget selection. Search by the name in your Minecraft language or by registry ID, such as `Block of Gold` or `minecraft:gold_block`. Hover to see the ID. The same search works for filters and remap choices. Saved settings always use IDs.

![Material palette with Stone weighted 3 and Andesite weighted 1](https://raw.githubusercontent.com/UpperMoon0/Building-Gadgets-Extra/main/docs/screenshots/material-palette.png)

*Set Stone to 3 and Andesite to 1 to make stone three times as likely as andesite.*

The wheel center summarizes the current tool. Choose an outer tool, then **Patterns** to see **Basic** and **Shapes** together. Selecting a basic mode restores the gadget’s geometry and range while keeping the palette, filters and alignment. Selecting a shape replaces the native pattern. Use **Controls** to return to the tool panel and **Tools** for the wheel. **Find** searches shapes and settings. F6 opens the current editor.

If Build shows **No matching blocks**, aim at a surface with free space. Open **Settings → Filters → Match** and choose **Only empty spaces** or **Clear all**. Build needs air at the destination. **Selected block** tests what is already there, so matching a solid block belongs in Replace. Check the anchor in Controls if the preview stays in one place.

The volume setting counts positions, including air. The maximum config value is not a recommended operating size. Dense templates allocate memory per position. Existing transfer, NBT and axis limits still apply. Test larger values gradually and keep a separate Cut limit on shared servers.

On BG2, hover over the block count above Undo and Redo for a material breakdown. Scroll for longer palettes. The footer shows the estimated cost. When charge is low it shows stored / required energy in red, for example `3k FE / 3.88k FE`. The suffixes k, m, b and t mean thousand, million, billion and trillion. Creative mode shows a star. Copy and Move show the selection dimensions before paste. The server checks placement and inventory when you use the tool.

**Survival paste on BG2:** You can use multiple stacks of the same block. For example, 64 stone in one slot and 1 in another can pay for 65 placements. A single placement still needs its whole cost from one slot, so keep two slabs together for a double slab. If a paste is blocked, check the named item or compare the required FE with the charge left in the tool.

Esc exits to the world. The inventory key (E by default) goes back one level and closes the top-level wheel. Text fields and blocking overlays keep the inventory key while focused. Scroll over the tabs or drag the horizontal bar to reveal more sections. Scroll over the content to move down the page. Under **Settings**, click the panel position to switch between right and center. The preference stays on this client. Removing `config/buildinggadgetsextra-centered.flag` while the game is closed restores right docking.

Choose **Build → Patterns → Cone**, set the dimensions and choose **Hollow**. Select a block or add one under **Material** on BG2. Watch the Building Gadgets preview update, close the menu and right-click to place. On BG2, planned removals and plans above the server threshold require `/bge confirm` within 20 seconds. On BG1, use the normal Build or Replace action.

### Copying more than 100,000 positions

On BG2, run `/bge` to see the server's active limits. Stop the world or server, set `maxCopyVolume = 1000000` in the **server's** generated `buildinggadgetsextra-server.toml`, restart and check `/bge` again.

- Forge 1.20.1 uses `<world>/serverconfig/`.
- NeoForge 1.21.1 and 26.1.2 generated the file in `config/` in our GameTest runs. Check for a world override if the displayed value differs.
- The default 100,000-position bounding volume includes air. The allowed range is 1 to 2,147,483,647. This applies to Copy/Paste, native structure imports and Cut/Paste on BG2. Set `maxCutVolume` to a positive value to give cuts their own cap. The default 0 inherits `maxCopyVolume`.
- Larger selections consume more memory and can stall world ticks. The 8 MiB transfer and 64 MiB decoded-NBT budgets still apply. The separate workshop budget applies to interactive plans.

Forge 1.16.5 already supports larger world copies through Building Gadgets' `Max Copy Dimensions` server setting (and its operator-controlled `OverrideCopySize` command); Extra's `maxCopyVolume` controls native structure imports on that version.

Large BG2 copy previews are synchronized in bounded chunks rather than one oversized packet. Preview transfers are limited to 8 MiB of serialized NBT and a 64 MiB decoded-NBT budget. Update Extra on both the server and all clients together because copy-preview transport is protocol-sensitive.

### Live Build/Exchange mirroring

On Forge 1.20.1, NeoForge 1.21.1, and NeoForge 26.1.2, select the Builder's Multitool Building or Exchanging profile and use **Horizontal Mirror** or **Vertical Mirror** in its radial menu. Each toggle stays with that profile. Preview and placement use the same mirrored candidates, with directional block states transformed per copy. Horizontal mirroring follows the facing axis; vertical mirroring uses the operation anchor. Existing candidates take precedence when copies overlap.

Interactive plans are limited to 65,536 positions. Oversized or overflowing plans reject the operation, and live mirroring is also available on Forge 1.16.5. Update Extra on both server and clients together for matching protocols.

### Composable live modifiers

Select the Builder's Multitool Building or Exchanging profile. Its settings area contains Range, the existing profile options, and a **Modifiers** group. Horizontal/Vertical Mirror, Array and Radial have visible On/Off states. The separate Array and Radial icons (or disclosure buttons) expand their numeric controls inline; they do not open another screen.

The profile toolbar, Range, mode grid and modifier controls use one flat visual style. Total copies and compact axis fields keep the expanded forms readable at larger GUI scales.

Array repeats with signed X/Y/Z spacing in blocks. Radial repeats around the vertical Y axis with center offsets relative to the operation origin. Counts include the original. Enabled counts are 2-16; spacing and center offsets are bounded to -64..64. Turning a stage off preserves its configured count and offsets. Each expanded stage has its own reset. Composition order is shown only when multiple stages are enabled and lists only those stages.

Valid numeric edits save on Enter or leaving the field. Toggles save immediately. The server confirms the active profile's settings; there is no extra Apply/Cancel screen. Invalid fields show a specific error. Scrolling and resizing preserve edits; settings do not overlap the mode grid at smaller GUI sizes. Build and Exchange settings are independent. Copy/Paste, Cut/Paste, Destruction and native gadgets keep their existing workflows.

Radial geometry rounds to blocks and directional states rotate to the nearest supported quarter turn. Overlaps keep the first candidate and are charged once. Preview and placement share the common planner. Plans above 65,536 positions or coordinate overflow are rejected with feedback; normal inventory, FE, world and protection rules still apply. All four versions support live modifiers; update clients and servers together.

## License

Building Gadgets Extra, including its code and assets, is licensed under the [GNU General Public License, version 3 only](https://github.com/UpperMoon0/Building-Gadgets-Extra/blob/main/LICENSE) (GPL-3.0-only). Third-party components retain their own licenses.
