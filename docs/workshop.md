# Multitool controls

Tap the gadget menu key (G by default) for the wheel. Hold for at least 180 ms, point beyond the center and release to switch directly. A tap or a release near the center leaves the wheel open. The top-left HUD follows your held Multitool.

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

The wheel center summarizes the current tool. Choose an outer tool, then **Patterns** to see **Basic** and **Shapes** together. Selecting a basic mode restores the gadget’s geometry and range while keeping the palette, filters and alignment. Selecting a shape replaces the native pattern. Use **Controls** to return to the tool panel and **Tools** for the wheel. **Find** searches shapes and settings. F6 opens the current editor.

If Build shows **No matching blocks**, aim at a surface with free space. Open **Settings → Filters → Match** and choose **Only empty spaces** or **Clear all**. Build needs air at the destination. **Selected block** tests what is already there, so matching a solid block belongs in Replace. Check the anchor in Controls if the preview stays in one place.

The volume setting counts positions, including air. The maximum config value is not a recommended operating size. Dense templates allocate memory per position. Existing transfer, NBT and axis limits still apply. Test larger values gradually and keep a separate Cut limit on shared servers.

On BG2, hover over the block count above Undo and Redo for a material breakdown. Scroll for longer palettes. The footer shows the estimated cost. When charge is low it shows stored / required energy in red, for example `3k FE / 3.88k FE`. The suffixes k, m, b and t mean thousand, million, billion and trillion. Creative mode shows a star. Copy and Move show the selection dimensions before paste. Resetting rotation to 0 degrees, copies to 1 and all other transforms to their defaults restores native Paste when no workshop rules or anchors remain active. The server checks placement and inventory when you use the tool.

Esc exits to the world. The inventory key (E by default) goes back one level and closes the top-level wheel. Text fields and blocking overlays keep the inventory key while focused. Scroll over the tabs or drag the horizontal bar to reveal more sections. Scroll over the content to move down the page. Under **Settings**, click the panel position to switch between right and center. The preference stays on this client. Removing `config/buildinggadgetsextra-centered.flag` while the game is closed restores right docking.

Choose **Build → Patterns → Cone**, set the dimensions and choose **Hollow**. Select a block or add one under **Material** on BG2. Watch the Building Gadgets preview update, close the menu and right-click to place. On BG2, planned removals and plans above the server threshold require `/bge confirm` within 20 seconds. On BG1, use the normal Build or Replace action.

### Reading the center

With a basic mode selected, Build and Replace show the action and range. BG2 shapes show the shape name, dimensions and shell. Select and Move show the next corner, volume or paste offset. Remove shows the native face size and depth when no shape is selected.

## Selecting and moving

In BG2 choose **Select** and the native Copy action. Close the menu, right-click the first corner and Shift + right-click the other. Copy captures the template using the existing storage rules. Open **Select** again. **Place** switches to Paste and returns to the world. **Move** transfers the corners to Cut for review. It does not remove anything. Check the region before pressing **Cut selection**. Wait for the cut to finish, then right-click the destination once. An existing Cut buffer keeps priority and cannot be overwritten. Use the wheel's **Move** directly to avoid creating a copy. BG1 retains separate Copy and Cut selections.

Choose **Select → Library**. Use **Access** to check upload permission. Type part of a name or `*` for favorites, then **Go**. Switch to the native Paste action for normal placement. The BG2 Select panel also offers cropping, stamp spacing, rotation, material remapping and export controls.

## Tool shortcuts on BG2

| Tool | Direct actions | Settings |
|---|---|---|
| Build | Patterns and Material | Geometry, Align, Filters, Presets and Raw configuration |
| Replace | Open Settings → Filters for destination rules. Material selects the replacement for a plan. | Geometry, Align, Filters, Presets and Raw configuration |
| Select | Choose Copy or Paste. Crop, Rotate and Stamp start an editable transform. Library browses templates. | Align, Filters, Presets and Raw configuration |
| Move | Review the selection, cut once and place it. | Jump to coordinates or the paste offset. |
| Remove | Patterns and native destruction dimensions | Geometry, Align, Filters, Presets and Raw configuration |

**Crop**, **Rotate** and **Stamp** open the corresponding controls without changing the draft. Crop sets low and high face counts. Trim controls empty borders and the pivot. Rotate selects the angle around Y. Stamp sets the total number of copies and their spacing along X, Y and Z. For three arches five blocks apart, set Copies to 3 and Step to 5, 0, 0. Choose Original or Remapped separately for export. In small windows, the slider icon opens Settings.

Use **Find** inside a tool for shapes and settings. For example, search for `remap` and click **Output blocks**. On BG2 choose **Material** and **Add block** to search registered blocks by name or ID. Try `oak planks`, `minecraft:stone` or a mod ID. Cancel returns to the palette without adding an entry. **Library** has its own filename and favorites search. Page arrows appear when multiple pages are available. Long hints and labels scroll back and forth within their bounds. Entering text hides the hint immediately. Clearing the field brings it back. Your input stays under normal cursor control.

## Editing a plan

- **Patterns → Shapes** sets the shape, dimensions and orientation. Open **Settings → Geometry** for thickness and precise measurements. Use + and − or click the number to type a value. Path and Bezier open the control points directly.
- **Material** shows each block beside its weight controls. Click **Add block** at the top, search by name or ID, then click a result. Each new entry starts at weight 1. The + and − buttons change its relative weight. Click an existing block to replace it or Remove to delete it. When two or more entries are present, scroll down to set Seed. The palette saves automatically.
- **Settings → Align** sets grid, offsets and individual axis locks. **Pin hit**, **Air +5** and **Unpin** act immediately with a clean draft.
- **Settings → Filters → Match** starts with **Add condition**. Search for a property, block ID or tag. Pick **Logs**, click **Include** to switch to **Exclude**, then add **Non-air**. **Match all** now keeps non-air blocks outside the logs tag. **Match any** accepts a block when at least one row passes. Non-air includes liquids. Exact state checks both the selected block and its properties.
- Click a condition name to replace it, **X** to remove the row or **Clear all** to remove that filter. A quick rule replaces the current rows. Check warnings for incompatible choices. Existing mixed expressions show separate groups. Conditions within a group must all pass. Each group is an alternative. For template plans **Source** checks the input and **Destination** checks the world.
- **Area** limits which matches count. Connected keeps only face-connected matches reachable from the anchor. All matches includes separate groups.
- **Output → Remap → Add pair** asks for the original and replacement blocks in order. Click either name to replace it. **Variant** sets a family and optional state overrides. Use Default to drop an override. Check the result in the world since available families and properties depend on the target block and server. Remove has no Output group.
- **Settings → Presets** shows eight numbered slots. Choose one before **Save** or **Load**. **Finish** and the **Undo** and **Redo** arrows open a review. **Limits** shows server caps. **Reset defaults** asks for confirmation before clearing the profile settings and anchor.
- **Save** asks before overwriting a preset. **Load** replaces the current profile settings.
- **Settings → Raw configuration** is optional. It edits pending options only. Enter `shape=cone size=7,5,7 shell=1` without a command prefix. Copy and Paste transfer the draft text. **Done** checks syntax and schedules a save. **Cancel** leaves the previous draft intact. Use `grid=-` to clear a saved grid. Server checks still apply. Each pending edit has a 230-character budget including option names. The editor shortens vanilla IDs and omits weights of 1. Long mod IDs may reach the character limit before the 16-entry limit. If a single palette, remap or condition list is too long, shorten it. If several pending edits together are too long, let the current changes save first.

BG2 renders drafts as translucent blocks using its native model renderer. The draft uses the current shape or cached template, materials, transforms and local filters. A mint box marks a shape cell without a selected material. Pick a block or palette to see its model. Red boxes mark removals. Drafts are provisional. Protection, placement, cost and reach are checked on the server.

The BG2 footer estimates blocks and FE for custom plans. Right-click submits the plan for server checks. For a detailed review, run `/bge preview` and then `/bge confirm` within 20 seconds. **Finish**, **Undo** and **Redo** also wait for confirmation. The server checks the plan again before committing.

To preview an elevated build without support, look toward the desired center and run `/bge anchor 5`. Clear it with `/bge clear`. The server derives the anchor from your view, checks loaded chunks and applies BG2's current ray-trace distance multiplied by the Multitool setting. All positions must be within reach. Grid and offset apply to the anchor.

BG2 means Forge 1.20.1, NeoForge 1.21.1 and NeoForge 26.1.2 in this guide. Forge 1.16.5 differences appear below.

## Server upload permissions

To restrict structure imports to server staff on any supported port, copy [the sample file](buildinggadgetsextra-uploads.properties) to `config/buildinggadgetsextra-uploads.properties` in the **server instance** and run `/bge uploads reload`. On an integrated server this is the game instance's config directory. The policy applies to all worlds in that instance. It is separate from the per-world TOML.

```properties
uploadPolicy=OPERATORS
staffUuids=
```

| uploadPolicy | Who can import a local .nbt file |
|---|---|
| EVERYONE | Any player who passes the usual gadget and template checks. This is the fallback when the file is absent. |
| OPERATORS | Operators and explicitly listed moderators. Forge 1.16.5, Forge 1.20.1 and NeoForge 1.21.1 require vanilla level 2 or higher for operators. NeoForge 26.1.2 uses the server player list's isOp check. |
| ALLOWLIST | Only listed UUIDs, including operators only when listed. |
| DISABLED | Nobody, including operators and listed moderators. |

For moderators without operator privileges, set `uploadAllowedUuids` to a comma-separated list of full, hyphenated player UUIDs from your authenticated server. Existing `staffUuids` entries count alongside this list. Leave both empty for operators only in OPERATORS mode. Use `uploadDeniedUuids` to exclude individual players under any policy, including operators. Denials take priority. This does not grant other permissions. External staff role names and creative mode do not grant access by themselves. The server must authenticate identities for a UUID list to be trustworthy.

Use **F6 → Library → Access** or `/bge uploads` to check your own access. The server logs the mode at startup. An unreadable file, an existing file with no valid uploadPolicy, or a malformed UUID disables uploads until a successful reload or restart. Operator changes take effect on the next chunk or import check without restarting. Admins can use `/bge uploads check <player>` for an online player and `/bge uploads reload` to apply changes. A missing file on manual reload disables imports. Set EVERYONE explicitly to reopen uploads.

Both the OS picker and library send data through the same server check. A denied client can still send network packets. Extra rejects their contents before buffering the transfer, checks permission again before parsing and before replacing the template, and cancels an unauthorized sender's pending transfers. Existing templates, world copying, pasting, server-to-client exports and other mods' transfer systems are unaffected.

## Pack settings

Edit `buildinggadgetsextra-server.toml` on the server while the world is stopped. Forge generates it under `<world>/serverconfig/`. Both tested NeoForge servers generated it under `config/`. Check world overrides when distributing an existing save. After restart, run `/bge` on BG2 to read the active Copy, Cut, native range, Multitool range and workshop limits. A client-only edit cannot raise them.

The example below uses all the built-in defaults on BG2. Omit any key to let the loader supply its default.

```toml
maxCopyVolume = 100000
maxCutVolume = 0
nativeMaxRange = 15
multitoolMaxRange = 0
multitoolRangeMultiplier = 2.0
workshopLimit = 4096
historyDepth = 10
bulkLimit = 64
workshopDefaults = ""
workshopConfirmAbove = 1024
blockFamilies = ""
debugInstrumentation = false
```

| Key | Range and behavior |
|---|---|
| maxCopyVolume | 1–2,147,483,647 inclusive. Counts air inside the bounding box. Structure imports retain their 8 MiB wire and 64 MiB decoded limits. BG2 needs four bytes per position plus metadata, so even an all-air import must be smaller than 2,097,152 positions to sync. |
| maxCutVolume | 0 inherits maxCopyVolume. Set 1–2,147,483,647 to cap destructive selections independently. Raising Copy to one million also raises Cut unless you set this key. |
| nativeMaxRange | 1–64 for BG2 Build and Exchange. Applies to slider, range key and reading stored values. |
| multitoolMaxRange | 0 uses the scaled upstream base. A value from 1–4096 overrides the Build/Exchange cap. |
| multitoolRangeMultiplier | 1.0–4.0 for Multitool targeting and scaled limits. |
| workshopLimit | 0 disables workshop actions. 1–65,536 limits unique positions, and also bounds the input size of stamps. Start small on busy servers. |
| historyDepth | 0–32 tracked operations per profile and direction, with an additional ceiling of 65,536 change records per direction. |
| bulkLimit | 0–256 finishing candidates. 0 disables finishing. |
| workshopConfirmAbove | BG2 only. From 0 to 65,536. Planned right-click actions above this count require confirmation. The default is 1,024. Zero requires it for every plan. Planned removals always require it. Native gadget operations keep their own rules. |
| workshopDefaults | Up to 1,024 characters of options. New and reset profiles use these until settings are saved. Use a blank string for native geometry, selected material, no mask or offset, and unit grid. |
| blockFamilies | Up to 8,192 characters of comma-separated base/variant pairs. Explicit entries take precedence over built-in families. |
| debugInstrumentation | Enables existing diagnostic logging. Leave off during normal play. |

See [the example TOML](workshop-example.toml) for a copy limit of one million with a lower Cut limit. To add a custom building material, adapt these settings.

```toml
maxCopyVolume = 1000000
maxCutVolume = 100000
nativeMaxRange = 32
workshopDefaults = "shape=ellipse size=5,1,5 shell=1"
blockFamilies = "example:marble/stairs=example:marble_stairs,example:marble/slab=example:marble_slab"
```

Replace the example IDs with registered blocks. Unknown targets produce an error. The workshop never guesses a similarly named modded block. A malformed or unavailable material in a fresh default palette falls back to the built-in profile with a warning. Reset a broken saved profile using `/bge reset`.

## Recipes for players

Every line below changes settings only. Right-click to use the settings. Options persist independently for each profile. Use `/bge show` to inspect, `/bge set palette=-` to remove one option, and `/bge reset` to clear settings and anchor. Use `/bge save 1` and `/bge load 1` for slots 1–8. The versioned preset stores settings, active gadget action when compatible, range, live modifiers and mirror flags. It does not copy charge, inventory bindings, history, anchors or template ownership.

```text
/bge set shape=cone size=9,7,9 shell=1 axis=y
/bge set palette=stone*5,andesite*3,air*1 seed=42
/bge set mask=air&!water connected=1
/bge set shape=bezier size=1,2,1 points=0,0,0;4,6,2;8,0,6
/bge set shape=path points=0,0,0;3,4,0;5,4,6
/bge set grid=4 relative=1 offset=4,0,-4 lock=y
/bge set palette=oak_planks variant=stairs properties=facing:east,half:top
```

- Shapes include line, wall, ramp, ellipse, cylinder, ellipsoid, pyramid, cone, arc, path and bezier. Size is X,Y,Z from 1–128. X and Z set the footprint. Use equal dimensions for circles and spheres. A ramp rises along Z. Use axis x, y or z to orient the local Y axis. Shell 0 fills the shape. Positive thickness goes up to 64.
- A line or wall can use endpoints from points. Path accepts 2–16 controls within ±128 per axis. Bezier accepts 3 or 4. Use semicolons between points. Paths connect face-to-face. Size X and Y extrude a rectangular section. Arc is a half ellipse using X and Z as radii. Geometry scans and path sections have a 1,048,576-work ceiling.
- Palette supports at most 16 registered block IDs with integer weights 1–10,000. Omitted weights are 1. Seed is a signed 32-bit integer. The same world coordinate and seed select the same entry after overlaps collapse. Air creates gaps. A shortage blocks the plan without rerolling. The server checks player and bound inventories through BG2. Chat shows inventory-only shortfalls before external storage.
- Destination mask and source filter accept any, air, solid (any non-air), replaceable, selected (block), exact (selected state), offhand, block IDs, tags such as #minecraft:logs, and state:half=top. Use ! for NOT, & for AND and | for OR. AND binds first. The Filters tab can compose these without typing commands. Each filter is limited to 16 terms. Connected 1 keeps only face-connected candidates reachable from the anchor.
- Grid 1–128 snaps to the nearest step, with ties toward positive coordinates. Relative 1 uses the pinned or hit origin. Offset nudges up to 128 per axis. Lock x, y, z or combinations preserve those anchor coordinates.
- Variant accepts stairs, slab, wall, fence, fence_gate, button and pressure_plate. Built-in mappings cover common plank and stone families. Missing variants reject the plan. Properties can set axis, facing, half or type. Double slabs cannot be forced through this option.

## Copy, selection and stamping

Choose Select, capture the source normally, or open Library to search the client folder `building_gadgets_extra/structures` four files at a time. Open and Export still use the OS dialogs. Imports use the original bounded upload and NBT validation path. Library entries are direct regular .nbt files only.

```text
/bge set trim=1 crop=1,0,0;0,0,1 origin=min turn=1
/bge set remap=oak_stairs>spruce_stairs,oak_planks>spruce_planks
/bge set repeat=3 step=7,0,0
/bge set export=1
```

Trim removes empty outer bounds before cropping. Crop removes the specified counts from low and high X,Y,Z faces. Origin accepts min or explicit relative coordinates. Turn 0–3 rotates by quarter turns around Y. Repeat 1–32 translates copies by the step vector before existing live modifiers. Overlaps retain the first source. Workshop stamps skip air and occupied destinations. The original template is unchanged. Remap accepts 16 pairs. Compatible orientation, half, shape, side connections and waterlogging carry over. Unsupported properties use target defaults. Export 1 derives states when saving a Multitool Copy/Paste file. It keeps the original dimensions and excludes crop, rotation and repeats. Export 0 restores ordinary saving. A new or reset profile inherits export and remap options from `workshopDefaults`. If those defaults reference an unknown block, the server warns the player and exports the original blocks.

Use upstream controls to expand a capture. Workshop edits never retarget Cut/Paste. World changes involving fluids or block entities are excluded from workshop planning. Existing native import/export and Cut workflows remain available.

The Library tab sorts file names alphabetically. Use Star or Unstar to toggle a local favorite. Search for `*` to show favorites or `*tower` for favorite names containing tower. The marker is a zero-byte `.nbt.bge-favorite` file alongside the structure. The browser leaves structure contents untouched.

## Costs and recovery

The optional server review reports affected positions, FE and item types. BG2 charges using the active profile. In creative, energy and material requirements are waived. Use `/bge undo` or `/bge redo` to preview the next reversal and `/bge confirm` to submit it. History stays with the current player, dimension, tool UUID and profile in memory, retaining eight recent combinations per player. Reconnecting or restarting can clear it.

### Why a paste can be refused

The server prices the planned changes, not every block in the saved template. Air skipped by the paste, unchanged blocks and filtered positions do not cost materials. A remap uses the replacement material. Inventory checks and FE checks are separate: a full battery can still be too small for a large plan.

- **Missing materials:** Check the item ID. The Multitool can use several stacks for the plan, including stacks in a linked inventory. BG2 takes items from linked storage before equipped storage and player slots. Two separate one-slab stacks cannot pay for one double slab. If you have exactly enough slabs, put single slabs before full pairs in the order BG2 will use them, or keep the slabs in one stack.
- **Storage that keeps a reserve:** On NeoForge 26.1.2 the preview simulates successive withdrawals together, then rolls them back. On Forge 1.20.1 and NeoForge 1.21.1, the older `IItemHandler` API can only simulate one withdrawal at a time. If a bag or linked inventory hides a minimum reserve, the preview may overestimate what it can supply. Move the required items into ordinary inventory slots before confirming.

On Forge 1.20.1 and NeoForge 1.21.1 a linked slot that displays enough items but refuses extraction blocks the paste, even if you carry spare items. Unlink it or enable extraction. On NeoForge 26.1.2 the native gadget can try the next source instead.
- **Insufficient charge:** Compare required and stored FE. Recharge the tool or reduce the paste area. The server reports both problems if both checks fail.
- **Red boxes:** These mark shortages in the carried inventory before linked storage is considered. Previewing does not reserve or consume anything. If somebody takes items from a shared chest, confirmation checks the available stock again.

### Undo and redo

Survival reversals use BG2's placement, exchange or removal path again. They charge FE and materials and use upstream return rules. Changes after preview require another preview. A second check runs before each queued block. If a position changed, it is skipped. Only observed render transitions enter workshop history. BG2 can reject individual blocks or consume energy before an interruption. This is not an atomic rollback of inventory, FE or neighbor updates.

For finishing, put an axe, hoe or shovel in the offhand. Aim at an exposed log or soil surface, choose **Settings → Presets → Finish** or `/bge finish`, then confirm with **Finish** on the review bar or `/bge confirm`. Vanilla use handles durability. Packs can opt in additional item/block pairs using the item tag `buildinggadgetsextra:finishing_tools` and block tag `buildinggadgetsextra:finishable`. Only opt in safe right-click actions. Finishing has no automatic undo.

## Forge 1.16.5

BG1 owns world copying through Max Copy Dimensions and OverrideCopySize. Maximum allowed Range defaults to 15 and supports 1–32. Extra's maxCopyVolume controls structure imports. The tool panels supply shape geometry, grid, offset, settings slots and four files per library page. Build and Exchange feed the existing BG1 preview, validator and placement path. Use normal gadget input to commit, and choose a basic mode to resume native geometry. The modern workshop planner, material rules, server confirmation, finishing and separate history are unavailable on this port.
