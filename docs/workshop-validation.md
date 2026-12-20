# Workshop reference and regression notes

## Reported behavior

- [GitHub #25](https://github.com/UpperMoon0/Building-Gadgets-Extra/issues/25) and [attached log](https://mclo.gs/5ARtmsc) identify aliasing of the non-private StructureTemplate field f_74482_ during startup. Forge now widens the fields with an access transformer and reads them directly. The packaged mixin check rejects the previous accessor. This removes that alias path. Confirm Project Infinity with Radium separately.
- [CurseForge discussion](https://www.curseforge.com/minecraft/mc-mods/build-gadgets-extra/comments) reports a native range ceiling and a 100,000 ceiling after configuring one million. Check the effective server settings with /bge. Test native and Multitool Copy, then Cut independently. A value in the wrong config location and an upstream Cut constant can both matter. The reporter's active config and gadget were unavailable.
- The dependency floor check guards the earlier [version compatibility fix](https://github.com/UpperMoon0/Building-Gadgets-Extra/issues/23). A floor alone cannot establish behavioral compatibility with future versions.

## Source checkpoints

- [MC-Modding-Src](https://github.com/UpperMoon0/MC-Modding-Src/tree/2474fa0c367e1393f805dc6157dae207626e9387) provided vanilla StructureTemplate layout, ServerPlayerGameMode.useItemOn, ServerLevel, ItemStack and tool behavior. Cross-check Forge's generated mappings for the actual field names. The 1.20.1 palette and size use f_74482_ and f_74484_. The legacy pair is field_204769_a and field_186272_c.
- [Building Gadgets 1](https://github.com/Direwolf20-MC/BuildingGadgets/tree/7f7921acc38cdf6eddaff0f5f9eccf0618ae0f64) supplies the legacy Config, GadgetBuilding and AbstractMode rules. Check against file 4552317.
- Building Gadgets 2 sources for [1.20.1](https://github.com/Direwolf20-MC/BuildingGadgets2/tree/c4b347f9ce423f2c35cf291033f78def68033f58), [1.21.1](https://github.com/Direwolf20-MC/BuildingGadgets2/tree/11cd2efb2719e480018a81cfe5a05bd087cb1388) and [26.1.2](https://github.com/Direwolf20-MC/BuildingGadgets2/tree/31f3a1bdde70ad01cbd72ac4d76096c9c4af5b1e) provided Copy.collectWorld, GadgetCutPaste, GadgetNBT, ModeRadialMenu, EventKeyInput, BuildingUtils, ServerTickHandler and RenderBlockBE. The source branches can differ from the shipped versions. The pinned files 6850495, 9310471 and 9364350 supply the runtime fixtures. Their radial slider constants are doubles.

## Structure upload policy

[Simply Speakers PR 39](https://github.com/UpperMoon0/Simply-Speakers/pull/39) at [6f01267](https://github.com/UpperMoon0/Simply-Speakers/tree/6f01267ef8f09f0a00eaec50a1881212d9ee5e92) supplied the MediaPolicy modes, per-chunk and publication checks and operator lookup. The 26.1.2 port follows PlayerList.isOp. Earlier ports use level 2. Extra also accepts explicitly listed staff UUIDs. The policy is server-only. No client role or config field is trusted.

Use the [operators-only sample](buildinggadgetsextra-uploads.properties) in the server config directory. For restricted GameTest runs copy the sample to each BG2 port's run/config directory and set BGE_TEST_UPLOAD_POLICY=OPERATORS. The assertion checks the loaded policy. The environment variable grants no permissions. StructureUploadPolicyTest covers default, malformed and disabled policies, UUID exceptions and mid-transfer revocation using a PacketWeave registry with two senders. TransferRegressionContractTest verifies the guard locations across all ports.

For multiplayer qualification, use two authenticated players and a known template. Confirm the regular user sees denied in /bge uploads and cannot replace their clipboard from either entry point. Confirm an operator can import. Remove operator status during a multi-chunk transfer, then check that the previous template stays intact. Repeat with the explicit staff list, DISABLED and the absent file. Confirm export still works.

## Coverage and follow-up

Run common tests once. Run the shared version contracts on each port because their classpaths and packaged resources differ. Run the script tests, verify_bg2_dependency_contract.py and verify_copy_gui_mixin.py for each built JAR. Run runGameTestServer on each BG2 port. To prove the effective file setting, set maxCopyVolume to 1000000 at the path in the [guide](workshop.md) and export BGE_TEST_COPY_LIMIT=1000000 before running GameTests. The optional variable is an assertion only. It never configures the mod.

CopyChecks shares native wire round trips and malformed input cases. WorkshopChecks exercises selection bounds, range, deterministic planning, connected masks, family selection, remapping, a changed cell in a live BG2 queue and vanilla finishing. The integrated client fixture opens Build through the wheel or F6 and exercises upstream Copy and Cut. A passing screen-open check does not validate every button.

The [roadmap](https://github.com/UpperMoon0/Building-Gadgets-Extra/issues/18) still needs acceptance work. Keep these cases open during pack testing.

| Issues | Current scope and further checks |
|---|---|
| 4–6 | Palettes, shapes and masks act through workshop plans. Check modded inventories, mask composition and native right-click differences. |
| 7 | In-memory workshop history records BG2 render transitions. Partial jobs and later neighbor changes need survival and multiplayer testing. No atomic inventory or FE rollback. |
| 8–9 | Remaps, crop, trim, pivot and repeat derive from Copy. Expansion uses upstream controls. Air is skipped and Cut stays locked. Check waterlogged and modded states. |
| 10–12 | Slots, native BG2 model previews and explicit families are available. Verify restart, controller access, orientation and shortages against linked storage. Automatic variant cycling remains open. |
| 13 | Local name search, favorites and stamping. Rich metadata, dimension sorting and in-game rename, duplicate and delete controls remain open. |
| 14–15 | Half ellipses, paths, Bézier curves, grid and locks use the live BG2 preview. Arbitrary arc angles and continuous nudge previews remain open. |
| 16–17 | Vanilla offhand use and reach-checked anchors. Confirm claims, modded tool opt-ins, durability exhaustion and dimension transitions on a real multiplayer server. Finishing has no reversal. |

Forge 1.16.5 has a smaller BG1 feature set. See the guide before installing.

## OpenUI tool panels

All ports share WorkshopView and WorkshopDraft. The two adapters connect OpenUI to the port's command and structure file handlers. The upstream gadget screens and OS file pickers remain external. To regenerate the 192 px artwork and texture filtering metadata, compile common and run `java -cp common/build/classes/java/main scripts/WorkshopArt.java` from the repository root with JDK 21. Shape cards sample the planner geometry.

The BG2 integrated client fixture uses OpenUI hit testing to select cards, adjust dimensions, compose masks, switch tabs, cycle slots and retain a draft across Library. Run the target's `runClientIntegrationTest` with `-PuiScreenshots` for captures. On Forge 1.20.1, add `-PuiScreenshotHeight=1017` to reproduce a 1920 by 1017 window at GUI scale 4 when configured in the test client. The fixture checks the four-unit OpenUI content inset on Align, Transform and material buttons and scrolls clipped rows into view before clicking. Forge 1.20.1 additionally exercises 320 × 240 and 640 × 360 layouts and checks the original five click positions and the wheel for overlapping bounds, duplicate Open actions and clicks on the passive status. These fixture clicks do not submit world edits or upload a structure.

The review command combines a settings edit with the existing planner. It constructs the preview from the newly stored options. A request ID ties the floating confirmation control to the active server preview. The server rechecks tool, dimension, player, resources, changes and expiry. The regular /bge workflow remains supported.

The integrated fixture checks the Library hint bounds, focus, disappearance on input and return on clearing. It also checks empty and case-insensitive block searches, ID matching, clearing the query without losing the draft, switching between Match and Area, finding Remap in Output, a material selection and a two-cell review without committing it. After a normal Cut/Paste cycle, it also sends the existing Copy corners to Move, checks that no Cut buffer exists, then clears the corners. WorkshopChecks verifies a mismatched ID cannot consume the pending action, a valid ID executes once and replay fails. Gesture tests cover five directions, the center and tap timing. Manual checks still needed include physical key release across input devices, high-latency selection transfers and a live 1.16.5 client.

## Visual settings regression checks

WorkshopTest covers grouped expressions, exclusions, removal at a group boundary, state conflicts, invalid syntax, legacy options and explicit resets. WorkshopScreenChecks uses the OpenUI runtime to exercise block search, weight and point changes, raw validation and cancellation, rule edits, template source and destination, remapping, variant properties, cropping and spacing. The Crop shortcut must leave the draft empty until a value changes. The fixture checks pending options directly and submits a separate preview to the server.

Manual follow-up includes clipboard interoperability, atypical tag names and very large modded registries, multiplayer defaults and the legacy client layout.

## Material names and save feedback

The modern client checks open Material directly, add two blocks by name and ID, change weights and exercise conditions and remap pickers. The filter checks validate the leading icon and button insets for Logs, Non-air and Block of Gold, including a source filter and an edited destination filter. The editor fixture walks each visited control tree to check for missing button and input tooltips. Searching both `Block of Gold` and `minecraft:gold_block` must return the same localized label. The ID and English word order differ. A second-language resource pack and duplicate names across mods remain manual checks. The picker reads Minecraft block names and falls back to the item name, then the readable registry path. Hover IDs distinguish identical display names.

The shared editor checks verify automatic saves, navigation between Controls and Patterns, and the absence of manual Apply, Discard and Preview steps. Invalid grid values leave the accepted settings intact. Coordinate checks verify the server response separately.

## Native rendering and navigation

Use the same mod build on the server and client. The owner-only plan payload changes the modern Forge channel version to 10 and both NeoForge payload versions to 9. The wire format contains a gadget UUID, a request identifier and at most 65,632 position and state pairs, including up to 96 diagnostic markers. Confirm still recomputes the plan server-side.

The editor uses BG2 VBORenderer.buildRender and drawRender with a dedicated local Copy/Paste gadget. BG2DataClient receives relative state positions under that render-only identity. Real gadget IDs, templates and cut buffers remain separate. Colored boxes use BG2 MyRenderMethods and MissingBlockOverlay. The ordinary gadget renderer remains active outside the plan and the original BG1 render path is unchanged.

PreviewChecks verifies the native BG2 cache revision, material and model identity after closing the editor. It issues a normal main-hand use and checks that both previously empty model positions become stone. The Forge fixture also checks a gold pyramid in the editor. WorkshopChecks compares connected stair positions, checks native fallback and palette preservation, round-trips the diagnostic packet and rejects oversized counts.

### Inventory key and navigation

Economy at 45d6db7 uses OpenUI’s UiContainerScreen for inventory handling. Our non-container screens use the same inventory binding, text-input focus and blocking-overlay checks. The integrated clients exercise an E in search, inventory-key back navigation, Esc exit, header icons, horizontal tab access and the Tools shortcut during Cut/Paste.
