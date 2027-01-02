# Building Gadgets Extra

Building Gadgets Extra is a Forge and NeoForge addon for [Building Gadgets](https://www.curseforge.com/minecraft/mc-mods/building-gadgets). It adds builder-focused tools and quality-of-life features while keeping Building Gadgets' familiar workflow.

![A translucent gold pyramid above a forest beside the Patterns panel showing dimensions of 5 × 3 × 5 and a count of 43 blocks](docs/screenshots/pyramid-preview.png)

*Choose **Build → Patterns → Pyramid** on the Builder’s Multitool. Adjust the dimensions and check the preview in your world before placing the blocks. Shown on Forge 1.20.1.*

## Current Features

- Mirror Copy Paste Gadget templates horizontally or vertically.
- Use the same mirror controls with the Cut Paste Gadget where supported.
- Keep block orientation and template geometry correct through mirror operations.
- Perform gadget/template mutations on the server for dedicated-server and multiplayer compatibility.
- Save a Copy Paste or Cut Paste Gadget selection as a native vanilla structure `.nbt` file.
- Load vanilla structure files into a Copy Paste Gadget with server-side validation.
- Store exported structures in a player-owned library on the client computer rather than in the server world.
- Transfer structures in bounded chunks with request-bound save responses and server-authoritative import validation.
- Use Minecraft's native Structure Template and compressed NBT logic rather than a custom file format.
- Provide the Builder's Multitool with independent virtual gadget profiles for mode, template, settings, UUID and undo state while sharing one physical FE battery.
- Give the Builder's Multitool configurable double range for targeting, Build/Exchange, Build To Me, and destruction without raising native gadget limits.

## Requirements

| Minecraft | Loader | Building Gadgets | Java |
| --- | --- | --- | --- |
| 26.1.2 | NeoForge 26.1.2.82+ | Building Gadgets 2 1.4.6+ (build target: 26.1.2.3) | 25 |
| 1.21.1 | NeoForge 21.1.240+ | Building Gadgets 2 1.3.9+ (build target: 21.1.1) | 21 |
| 1.20.1 | Forge 47.4.21 | Building Gadgets 2 1.0.8+ | 17 |
| 1.16.5 | Forge 36.2.42 | Building Gadgets 3.8.4+ | 8 |

The Building Gadgets version constraints have no upper cap; the Minecraft and loader constraints still apply. Newer upstream builds may change APIs and must be runtime-tested before claiming compatibility. The listed build targets are the upstream releases used to compile this version.

The mod and [PacketWeave 0.1.3+](https://github.com/UpperMoon0/PacketWeave) must be installed on the server and every connecting client. Clients also require [OpenUI MC 0.0.13+](https://github.com/UpperMoon0/OpenUI-MC). Use the matching Minecraft/loader artifact for each dependency.

## Installation

1. Install the Forge or NeoForge version listed for your Minecraft version above.
2. Install the matching Building Gadgets version.
3. Install PacketWeave on both sides and OpenUI MC on the client.
4. Place the matching `building-gadgets-extra-<loader>-<minecraft>-<version>.jar` in the `mods` folder on both the client and server.

## Usage

1. Copy a structure with the Copy Paste Gadget or, on Building Gadgets 2, the Cut Paste Gadget.
2. Switch the gadget to **Paste** mode and open its radial menu.
3. Use one of the two mirror buttons beside the existing Rotate button. Mirror controls are hidden in Copy/Cut selection modes:
   - **Mirror Horizontal** reflects the structure left-to-right relative to the direction the player is facing.
   - **Mirror Vertical** reflects the structure up-to-down.
4. Preview and paste the transformed structure normally.

On the Builder’s Multitool, open **Select → Paste**. Use the horizontal or vertical arrows to mirror the build, then adjust **Paste offset** to line it up.

![Paste controls with horizontal and vertical mirror buttons, Replace blocks enabled and X, Y and Z offsets](docs/screenshots/paste-controls.png)

### Builder's Multitool

The Builder's Multitool keeps each virtual gadget profile independent while sharing a single physical FE battery. Fresh profiles start on the intended native Building Gadgets mode: Build To Me for Build, Surface for Exchange, Copy for Copy/Paste, and Cut for Cut/Paste.

Choose **Move** to use the Cut/Paste profile.

1. Right-click the first corner, then Shift + right-click the opposite corner.
2. Open the wheel, choose **Move** and press **Cut selection**. The button stays disabled until both corners are selected.
3. The tool automatically enters Paste and the menu shows placement instructions. Wait for the cut to finish, close the menu, aim at the destination, and right-click to paste once.
4. After pasting, the tool returns to selecting a new area. Switching profiles preserves cut contents until they are pasted; a second cut cannot replace them.

Selection and Paste offset controls update from the server while the menu is open. No Back/reselect step is needed.

The server config option `multitoolRangeMultiplier` defaults to **2.0** (allowed: **1.0-4.0**). It scales targeting reach for **all five profiles**, Build To Me's distance cap, the Build/Exchange range cap, and destruction dimensions. With upstream defaults, targeting increases from **32 to 64** blocks and the Build/Exchange range setting increases from **15 to 30**. The range slider controls the size of Build/Exchange patterns; Build To Me instead uses targeting distance.

`multitoolMaxRange` is an optional **Build/Exchange** override: **0** (the new default) follows the multiplier; **1-4096** sets an explicit cap. Existing configurations such as `multitoolMaxRange=32` retain that override. Set it to **0** to follow the multiplier. Legacy 1.16.5 also follows Building Gadgets' configured native range and targeting distance.

Destruction sliders/depth increase from **16 to 32** by default. Combined left+right and up+down limits increase from **16 to 32** on 1.16.5/1.20.1, and from **32 to 64** on 1.21.1/26.1.2, matching each upstream version's geometry. These spans exclude the center block. The GUI, server validation, and restored item values use the configured limits.

Native BG2 Build and Exchange gadgets default to 15. Set `nativeMaxRange` from 1 to 64 to change their range. Copy/Paste and Cut/Paste receive the longer targeting reach; template dimensions, block-count limits, and structure-file transfer limits are separate and are not multiplied.

For diagnosing multitool range/state synchronization, set the server config option `debugInstrumentation=true`. It is **disabled by default**. When enabled, the mod logs structured range-request outcomes such as packet source, active profile, current/requested/resolved range, configured cap, rejection reason, and authoritative publication/state. Logging uses a shared per-category token bucket with a burst of **4** and refill of **2 messages/second**; throttled entries are counted and the next emitted entry reports `suppressedSinceLastLog` so repeated slider/key input cannot flood the server log.

Creative players can use multitool operations with an empty FE battery. Survival players continue to consume and require the energy configured for the corresponding native gadget profile.

### Native Structure Files

1. Hold a Copy Paste Gadget or Cut Paste Gadget and open its radial menu.
2. In **Copy** or **Cut** mode, select **Save to .nbt** to open your operating system's Save dialog and export the current server-authoritative template.
3. With the **Copy Paste Gadget** in **Paste** mode, select **Load from .nbt** to choose a local structure file. External imports are deliberately rejected for Cut/Paste semantics.

The dialogs initially open in `.minecraft/building_gadgets_extra/structures`, but files may be saved to or loaded from any accessible folder. Transfers are chunked and size-limited, each save response is bound to the initiating request, and uploads are bound to the initiating gadget/profile. The server revalidates that the same gadget/profile is still active and still in Paste mode while chunks arrive and immediately before commit; changing gadget, profile, or mode aborts the pending import.

The files use Minecraft's normal compressed structure format and can also be used with vanilla Structure Blocks. Structure entities are not imported or exported. Exported server-owned templates may contain their normal block-entity NBT, but **external block-entity NBT is intentionally stripped on import** so an untrusted client file cannot replay inventories or arbitrary block-entity data on a server. On Building Gadgets 2 ports, imported block states are also passed through upstream validity/cleanup rules.

By default, imports are limited to a 100,000-position bounding volume, an 8 MiB compressed transfer, and a 64 MiB decoded-NBT budget. The bounding-volume limit counts every coordinate inside the declared structure dimensions, including air. These limits protect the server thread from malformed or excessively expensive structure files.

## Building from Source

Clone the repository and run:

```bash
./gradlew build
```

On Windows:

```powershell
.\gradlew.bat build
```

The root build assembles every supported version and runs the Java 25 / Gradle 9 build for 26.1.2 automatically. Compiled JARs are written to each version module's `build/libs` directory.

Run shared and module unit/contract tests with:

```bash
./gradlew test
```

The maintained BG2 ports also have in-game GameTest coverage. The Jenkins verification script runs Forge 1.20.1, NeoForge 1.21.1, and NeoForge 26.1.2 GameTest servers in addition to normal builds. These runtime tests cover multitool profile defaults, range clamping, creative zero-FE behavior, and version-specific gadget operations.

To build one module:

```bash
cd neoforge-26.1.2 && ./gradlew build
./gradlew :neoforge-1.21.1:build
./gradlew :forge-1.20.1:build
./gradlew :forge-1.16.5:build
```

To run a development client for one version:

```bash
cd neoforge-26.1.2 && ./gradlew runClient
./gradlew :neoforge-1.21.1:runClient
./gradlew :forge-1.20.1:runClient
./gradlew :forge-1.16.5:runClient
```

## Project Structure

- `common` contains shared validation, transfer rules, translations, assets, and contract tests.
- `neoforge-26.1.2` contains the Minecraft 26.1.2 NeoForge adapters and its Gradle 9 wrapper required for Java 25.
- `neoforge-1.21.1` contains the Minecraft 1.21.1 NeoForge adapters.
- `forge-1.20.1` contains the Minecraft 1.20.1 Forge and Building Gadgets 2 adapters.
- `forge-1.16.5` contains the Minecraft 1.16.5 Forge and legacy Building Gadgets template-capability adapters.
- Root Gradle files contain project-wide identity, version, author, shared test configuration, and aggregate build configuration.

## Releases

Jenkins is the build entry point. The central [NsTut-CICD](https://github.com/UpperMoon0/NsTut-CICD) configuration must register the main and trusted owner-PR jobs before automatic validation is available. A draft or a fork is not a trusted build. No repository workflow publishes releases.

1. Update `mod_version` in `gradle.properties` and the matching `changelog/<mod_version>.md`.
2. In a fresh isolated Linux checkout with the pinned JDKs, Mesa and Xvfb, run `bash scripts/jenkins_verify.sh`. The script starts disposable Minecraft servers. Only run it if you accept the Minecraft EULA. See the [regression guide](docs/ui-regression-tests.md).
3. Verify the exact main revision, all four packages, their SHA-256 hashes and the release notes in `release-output/manifest.json`. A passing build is **not** a publication.
4. Once enabled, the central publisher handles signed main version bumps after Jenkins and the artifact broker verify the same revision. It publishes all four JARs to CurseForge and a GitHub release with the changelog and checksums. For recovery, use the protected publication process. Check the GitHub tag and CurseForge project 1614988 for existing files before publishing. Use the verified packages with Building Gadgets, PacketWeave and OpenUI MC marked as required. Do not publish duplicate files or move a tag to another commit.

## Configuration and controls

### Server upload permissions

Structure uploads stay open when the server starts without a policy file. A missing or invalid file during manual reload disables uploads and reports command failure. In `config/buildinggadgetsextra-uploads.properties`, set `uploadPolicy=OPERATORS` for operators and listed moderators, `ALLOWLIST` for listed players only, or `DISABLED` to block all uploads. Use `uploadAllowedUuids` and `uploadDeniedUuids` for comma-separated UUIDs. Denials win. Exports remain available.

Players can check their own access with `/bge uploads`. Admins can apply file edits with `/bge uploads reload` and check an online player with `/bge uploads check <player>`.

### Multitool controls

Tap the gadget menu key (G by default) for the wheel. Hold for at least 180 ms, point beyond the center and release to switch directly. A tap or a release near the center leaves the wheel open. The top-left HUD follows your held Multitool.

![Builder’s Multitool wheel with Build selected and Replace, Select, Move and Remove around the center](docs/screenshots/multitool-wheel.png)

| Wheel | Use |
|---|---|
| Build | Place blocks with ordinary right-click controls or plan a shape. |
| Replace | Exchange existing blocks using the Exchange profile. |
| Select | Copy a region, paste a template or open the library. |
| Move | Review a Cut selection and place it once. |
| Remove | Adjust the Destruction profile. |

When the multitool opens Adjust Selection, use the **Select** panel. Enter both corners or use **+** and **-** to change a coordinate by one. **World** edits absolute block positions. In **Relative**, Start moves the whole region and End measures from the new Start. Press Enter to save. **Clear selection** forgets the corners and leaves the world intact. The same OpenUI panel handles paste offsets and removal dimensions in their respective modes. Ordinary Building Gadgets items retain their own screens.

Changes save automatically after a short pause. If the server rejects a change, the editor shows the error and restores the last accepted settings. Close the editor with **X** to aim. Changing a setting never places blocks.

On BG2, **Material** opens the palette directly. An empty palette uses the gadget selection. Choose **Add block** once for a single material or repeat to mix blocks. Select a row to replace just that entry. Removing the last entry restores the gadget selection. Search by the name in your Minecraft language or by registry ID, such as `Block of Gold` or `minecraft:gold_block`. Hover to see the ID. The same search works for filters and remap choices. Saved settings always use IDs.

![Material palette with Stone weighted 3 and Andesite weighted 1](docs/screenshots/material-palette.png)

*Set Stone to 3 and Andesite to 1 to make stone three times as likely as andesite.*

The wheel center summarizes the current tool. Choose an outer tool, then **Patterns** to see **Basic** and **Shapes** together. Selecting a basic mode restores the gadget’s geometry and range while keeping the palette, filters and alignment. Selecting a shape replaces the native pattern. Use **Controls** to return to the tool panel and **Tools** for the wheel. **Find** searches shapes and settings. F6 opens the current editor.

If Build shows **No matching blocks**, aim at a surface with free space. Open **Settings → Filters → Match** and choose **Only empty spaces** or **Clear all**. Build needs air at the destination. **Selected block** tests what is already there, so matching a solid block belongs in Replace. Check the anchor in Controls if the preview stays in one place.

The volume setting counts positions, including air. The maximum config value is not a recommended operating size. Dense templates allocate memory per position. Existing transfer, NBT and axis limits still apply. Test larger values gradually and keep a separate Cut limit on shared servers.

On BG2, hover over the block count above Undo and Redo for a material breakdown. Scroll for longer palettes. The footer shows the estimated cost. When charge is low it shows stored / required energy in red, for example `3k FE / 3.88k FE`. The suffixes k, m, b and t mean thousand, million, billion and trillion. Creative mode shows a star. Copy and Move show the selection dimensions before paste. The server checks placement and inventory when you use the tool.

**Survival paste on BG2:** You can use multiple stacks of the same block. For example, 64 stone in one slot and 1 in another can pay for 65 placements. A single placement still needs its whole cost from one slot, so keep two slabs together for a double slab. If a paste is blocked, check the named item or compare the required FE with the charge left in the tool.

Esc exits to the world. The inventory key (E by default) goes back one level and closes the top-level wheel. Text fields and blocking overlays keep the inventory key while focused. Scroll over the tabs or drag the horizontal bar to reveal more sections. Scroll over the content to move down the page. Under **Settings**, click the panel position to switch between right and center. The preference stays on this client. Removing `config/buildinggadgetsextra-centered.flag` while the game is closed restores right docking.

Choose **Build → Patterns → Cone**, set the dimensions and choose **Hollow**. Select a block or add one under **Material** on BG2. Watch the Building Gadgets preview update, close the menu and right-click to place. On BG2, planned removals and plans above the server threshold require `/bge confirm` within 20 seconds. On BG1, use the normal Build or Replace action.

See [the pack and player guide](docs/workshop.md) for limits, examples, version differences and fallback behavior.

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

Valid numeric edits save on Enter or leaving the field. Toggles save immediately. The server confirms the active profile's settings; there is no extra Apply/Cancel screen. Invalid fields show a specific error. Scrolling and resizing preserve edits; settings do not overlap the mode grid at smaller GUI sizes. Build and Exchange settings are independent. Copy/Paste and Destruction keep their native actions; Cut/Paste advances automatically from selection to one-time placement.

Radial geometry rounds to blocks and directional states rotate to the nearest supported quarter turn. Overlaps keep the first candidate and are charged once. Preview and placement share the common planner. Plans above 65,536 positions or coordinate overflow are rejected with feedback; normal inventory, FE, world and protection rules still apply. All four versions support live modifiers; update clients and servers together.

## Building with pinned dependencies

Clone with `git clone --recurse-submodules` (or initialize an existing clone with
`git submodule update --init --recursive`). Before building a native target, run:

```
python scripts/prepare_dependencies.py --target forge-1.20.1
```

Supported target names are `forge-1.16.5`, `forge-1.20.1`, `neoforge-1.21.1` and
`neoforge-26.1.2`. The script builds standalone PacketWeave and publishes the pinned
OpenUI artifact to Maven local. Use Java 21 for the older build tools and Java 25 for
26.x; `JAVA21_HOME` / `JAVA25_HOME` can select those installations. The gadget jar
contains neither dependency's classes. CI prepares the same pinned revisions.

All five multitool profiles use one shared OpenUI settings panel and wheel style.
Typed Cut coordinates and Clear selection only change the selected corners; press Cut selection to create the pending paste buffer. Normal Copy coordinates keep the upstream snapshot behavior.
Build/Exchange include range and inline modifiers; Copy/Cut include selection coordinates,
Paste includes offsets, and Destruction includes dimensions and Revert. Undo is the
rightmost action. Copy coordinates switch between world and relative positions (legacy
server configuration still controls absolute-coordinate editing). Numeric drafts survive
resize and fullscreen changes. Minecraft adapters retain packet and item access only.
PacketWeave handles chunking, bounded assembly, expiry and byte accounting; gadget
identity, active-profile checks, response correlation and local save paths remain
application policy.

Workflow coverage, required CI evidence, and local test commands are documented in the [native UI regression suite](docs/ui-regression-tests.md).

## License

Building Gadgets Extra, including its code and assets, is licensed under the [GNU General Public License, version 3 only](LICENSE) (GPL-3.0-only). Third-party components retain their own licenses.
