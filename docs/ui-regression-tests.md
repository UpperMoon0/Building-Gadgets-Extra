# UI regression coverage

UI acceptance requires a complete player workflow and independent authoritative observations. A rendered menu, a server method test, or a generic range-test pass alone cannot establish that Cut/Paste works.

## Editor navigation and preview

The modern integrated client checks that E types in Find, goes back from Settings to Patterns outside text fields, and that Esc returns to the world. A two-block Creative preview verifies the material breakdown and stable Undo position. A simulated energy shortfall verifies the compact stored / required display. The Forge 1.20.1 captures are `preview-summary.png`, `preview-materials.png` and `preview-energy-fixture.png` in `build/client-integration`. Only the first two use the live preview totals.

## Required modern Cut/Paste lifecycle

The shared native client driver runs on Forge 1.20.1, NeoForge 1.21.1, and NeoForge 26.1.2. It uses the same scenario against integrated and dedicated servers; there is no single-player-only early return.

1. Confirm Cut is disabled without a selection. Wait for the client to receive the fixture stone block, then click Clear on that empty selection and verify no copy UUID appears. Type both corners through the inline fields, commit, and require selection controls, enabled Cut, no copy UUID and an unchanged source block. Clear the populated selection and require blank fields, disabled Cut and no copy UUID before continuing.
2. Send a normal item-use interaction through the client connection. Confirm the first corner arrives and Cut is still disabled.
3. Send a Shift item-use interaction. Confirm both corners arrive and the actual Cut button becomes usable.
4. Click Cut through the mounted OpenUI screen. Require the open menu to change to Paste without reopening or reselecting the profile.
5. Check field geometry and preserve an unfinished Paste draft through repeated resize. Toggle fullscreen in both directions, reopen the menu, and switch to Build and back. All must retain the same cut buffer and Paste controls.
6. Close the menu and wait for the actual preview cache to contain the matching cut UUID and expected block/state/relative position.
7. Send Paste through the client connection. Require the world update, consumed buffer, empty selection controls, and disabled Cut button.

The server only prepares isolated test terrain and positions the player. It does **not** seed selection coordinates, invoke Paste, or write client assertions. It independently records typed coordinates and populated Clear without a copy buffer, both corner interactions, accepted cut UUID, source removal, destination placement, consumed buffer, and return to selection. The resulting block remains in the disposable test world so client block-update verification cannot race fixture cleanup. The next run resets the fixture area. Player restoration waits until the client has observed the block updates and leaves the Cut/Paste profile, so distant saved-world spawn positions cannot unload the fixture during validation.

Client bootstrap waits for resource loading to finish and the initial menu to remain stable before connecting or opening a world, so startup cannot replace an in-progress connection screen. Boot failures record the actual screen and overlay.

Native server GameTests additionally cover repeated empty/populated Clear, selection-only coordinate writes, unchanged stored snapshots and source blocks, late edits after a cut, and stale Cut edits in the Copy profile. Normal Copy still uses the upstream snapshot packet.

Each stage has a bounded timeout with its name, held mode, buffer state, corners, and player pose in diagnostics. Tests exercise actual fullscreen changes; synthetic layout checks supplement them.

## Building Gadgets 2 CopyGUI production regression

Open BG2 CopyGUI with a multitool and verify that the OpenUI Select panel appears. Enter signed offsets in both corners. An incomplete minus sign must block saving. Check World and Relative in both directions. End offsets use the edited Start. After saving, the relative Start returns to zero. The integration scenario checks Start (4, -2, 0) and End (9, 0, 7) both on the server and on the synchronized stack. The client and server emit copy-gui-client-pass.txt and copy-gui-server-pass.txt. A separate stock BG2 item still opens CopyGUI and checks its immediate incrementer behavior in copy-gui-native-pass.txt.

Test Paste and Remove entry points with the matching tool mode. Verify that offsets or dimensions are visible in the active profile. Check both hands with different gadgets. Only screens owned by the multitool should be redirected.

## CI gates and artifacts

`scripts/verify_client_evidence.py` requires nonempty client/server pass markers, absence of failure markers, and matching `cut-flow-client.json` / `cut-flow-server.json` proofs. Every required transition and both operation UUIDs must match. Dedicated proof cannot stand in for integrated proof, or vice versa. The verifier's negative tests remove every required transition in turn, remove the whole scenario, mismatch UUIDs, add failures beside passes, and remove screenshots; all must be rejected.

Forge 1.20.1 additionally requires screenshots of typed-coordinate selection, first-corner selection, ready-to-cut, automatic Paste, and the return to selection. The Jenkins job archives the available logs, PNGs, JSON proofs and pass/failure markers even on failure. Other modern ports assert native layout geometry but do not claim pixel comparison coverage. The Forge 1.20.1 software-rendered fixture keeps the full 1920×1080 captures. Intermediate edits use OpenUI input layout; screenshot and paint assertions still render the complete scene. Its server observation budget is 12 minutes with a 15-minute client process limit, including startup. Pixel appearance still needs inspection; these checks catch missing, overlapping, unlaid, or clipped primary controls rather than judging icon aesthetics.

Forge 1.16.5 retains its dedicated UI/range/modifier suite and runs native server state probes for fresh Cut mode, stale actions, repeated Cut requests, profile restoration, and empty-buffer actions. CI requires `legacy-cut-state-pass.txt`. This is explicitly state coverage, not the modern full world-move scenario; its upstream selection/template APIs differ.

## Running locally

The full Linux entry point is `bash scripts/jenkins_verify.sh`. Use a fresh isolated checkout, managed JDKs (set `JAVA_HOME_21` and `JAVA_HOME_25`, with 8 and 17 also discoverable), Python 3.11+, Mesa, Xvfb, xauth, and free loopback port 25565. It accepts the Minecraft EULA for disposable fixtures; run only with prior acceptance. It checks all four packaged mixins, three modern GameTest servers, integrated clients on Forge 1.20.1 and NeoForge 26.1.2, and dedicated pairs on all four targets. The CI scripts pass `scripts/ci-libraries.gradle` to resolve common Java libraries directly from Maven Central before loader proxies, including in the pinned dependency builds. No global Gradle configuration or submodule changes are needed. Dedicated fixtures use seeded flat terrain. The modern client must see a marker from the server in the preview chunk before accepting air as the baseline; both real stone updates are still required. Never reuse old pass markers. The output manifest is evidence only, not publication authority.


- Evidence verifier self-tests: `python -m unittest discover -s scripts -p test_verify_client_evidence.py`.
- Forge integrated client: `./gradlew :forge-1.20.1:runClientIntegrationTest -PuiScreenshots`.
- Forge dedicated pair: `:forge-1.20.1:runClientIntegrationTestServer` and `:forge-1.20.1:runDedicatedClientIntegrationTest` in separate terminals. Use the isolated `run-client-integration-server` directory with offline mode and port 25565.
- Verify integrated results: `python scripts/verify_client_evidence.py --result-dir forge-1.20.1/build/client-integration --mode integrated --require-cut --require-copy-gui --require-screenshots`.
- Dedicated results use `build/client-integration-dedicated` and `--mode dedicated`.
- NeoForge uses the corresponding target tasks; 26.1.2 uses its own Java 25 / Gradle 9 wrapper.

Never run these fixture drivers in a user's normal client/world. Their dedicated run directories and enable property are intentional isolation boundaries.
