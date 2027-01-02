package com.nstut.buildinggadgetsextra.clienttest;

import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.setup.ExtraRegistration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.function.Consumer;

/** Shared authoritative-server observer for BG2-based ports (1.20.1+). */
public final class ModernServerRangeObserver {
    private static final int PROVISION_DELAY_TICKS = 20;
    // Same chunk as both preview cells, below the work area and off the aim line.
    public static final BlockPos TERRAIN_MARKER = new BlockPos(3, 119, -6);

    private static ServerPlayer watchedPlayer;
    private static Consumer<ServerPlayer> copyTransportSender;
    private static int loginTicks;
    private static int observationTicks;
    private static boolean provisioned;
    private static boolean finished;
    private static boolean modifiersObserved;
    private static boolean buildRangeObserved;
    private static boolean exchangeRangeObserved;
    private static boolean copySelectionObserved;
    private static boolean nativeCopyGuiObserved;
    private static boolean destructionRangesObserved;

    private ModernServerRangeObserver() {}

    /**
     * Start watching a newly logged-in player. The test stack is intentionally provisioned from
     * a later server tick rather than directly inside the login event: vanilla can still be
     * completing its initial inventory synchronization while that event is firing.
     */
    public static void setupAndWatch(ServerPlayer player, Consumer<ServerPlayer> sender) {
        // UI/transport verification must not depend on terrain or damage in a copied GameTest world.
        player.setInvulnerable(true);
        copyTransportSender = sender;
        watchedPlayer = player;
        loginTicks = 0;
        observationTicks = 0;
        provisioned = false;
        CutPasteServerScenario.reset();
        finished = false;
        modifiersObserved = false;
        buildRangeObserved = false;
        exchangeRangeObserved = false;
        copySelectionObserved = false;
        nativeCopyGuiObserved = false;
        destructionRangesObserved = false;
    }

    /** Must be called from the loader's normal post-server-tick event. */
    public static void tick() {
        tick(ClientRangeRoundTripScenario.TIMEOUT_TICKS);
    }

    public static void tick(int observationLimit) {
        if (finished || watchedPlayer == null) return;

        if (!provisioned) {
            loginTicks++;
            if (loginTicks < PROVISION_DELAY_TICKS) return;
            provision(watchedPlayer);
            // Exercise the actual upstream send path, including our redirect and real client decoder.
            copyTransportSender.accept(watchedPlayer);
            provisioned = true;
            return;
        }

        observationTicks++;
        CutPasteServerScenario.tick(watchedPlayer);
        ItemStack held = watchedPlayer.getItemInHand(InteractionHand.MAIN_HAND);
        if (held.getItem() instanceof BuildersMultitool) {
            if (MultitoolState.getLiveModifiers(held).value(0) == 2 && MultitoolState.getLiveModifiers(held).value(4) == 4) modifiersObserved = true;
            MultitoolMode mode = MultitoolState.getActiveMode(held);
            if (mode == MultitoolMode.BUILD
                    && GadgetNBT.getToolRange(held) == ClientRangeRoundTripScenario.TARGET_RANGE) {
                buildRangeObserved = true;
            }
            if (mode == MultitoolMode.EXCHANGING
                    && GadgetNBT.getToolRange(held) == ClientRangeRoundTripScenario.EXCHANGE_TARGET_RANGE) {
                exchangeRangeObserved = true;
            }
            if (mode == MultitoolMode.COPY_PASTE
                    && GadgetNBT.getCopyStartPos(held).getX() == ClientRangeRoundTripScenario.COPY_START_X_TARGET) {
                copySelectionObserved = true;
            }
            if (mode == MultitoolMode.COPY_PASTE
                    && GadgetNBT.getCopyStartPos(held).equals(new BlockPos(4, -2, 0))
                    && GadgetNBT.getCopyEndPos(held).equals(new BlockPos(9, 0, 7))) {
                if (!nativeCopyGuiObserved) {
                    nativeCopyGuiObserved = true;
                    write("copy-gui-server-pass.txt", "authoritative BG2 CopyGUI via OpenUI: start=(4,-2,0), end=(9,0,7)");
                }
            }
            if (mode == MultitoolMode.DESTRUCTION
                    && GadgetNBT.getToolValue(held, "left") == ClientRangeRoundTripScenario.DESTRUCTION_LEFT_TARGET
                    && GadgetNBT.getToolValue(held, "depth") == ClientRangeRoundTripScenario.DESTRUCTION_DEPTH_TARGET) {
                destructionRangesObserved = true;
            }
        }

        if (CutPasteServerScenario.complete() && modifiersObserved && buildRangeObserved && exchangeRangeObserved && copySelectionObserved && nativeCopyGuiObserved && destructionRangesObserved) {
            finished = true;
            write("server-pass.txt", "authoritative server range/profile observer saw build/exchange profiles, copy selection, native BG2 CopyGUI coordinates, and destruction ranges");
            return;
        }

        if (observationTicks > observationLimit) {
            finished = true;
            write("server-fail.txt", "server did not observe all UI mutations; build=" + buildRangeObserved
                    + " exchange=" + exchangeRangeObserved
                    + " copy=" + copySelectionObserved
                    + " nativeCopyGui=" + nativeCopyGuiObserved
                    + " destruction=" + destructionRangesObserved
                    + " mode=" + MultitoolState.getActiveMode(held)
                    + " range=" + GadgetNBT.getToolRange(held)
                    + " copyStart=" + GadgetNBT.getCopyStartPos(held)
                    + " left=" + GadgetNBT.getToolValue(held, "left")
                    + " depth=" + GadgetNBT.getToolValue(held, "depth"));
        }
    }

    private static void provision(ServerPlayer player) {
        // Both dedicated and integrated clients exercise the same creative preview and placement.
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        player.connection.teleport(0.5,125,-10.5,0,22);
        for(int x=-3;x<=3;x++) for(int y=119;y<=130;y++) for(int z=-12;z<=2;z++)
            player.level().setBlock(new BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
        player.level().setBlock(TERRAIN_MARKER, net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        ItemStack stack = new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
        BuildersMultitool multitool = (BuildersMultitool) stack.getItem();

        // Seed distinct profiles so the client test can detect a submenu built from stale profile data.
        GadgetNBT.setToolRange(stack, ClientRangeRoundTripScenario.START_RANGE);

        multitool.selectTool(stack, MultitoolMode.EXCHANGING);
        GadgetNBT.setToolRange(stack, ClientRangeRoundTripScenario.EXCHANGE_INITIAL_RANGE);

        multitool.selectTool(stack, MultitoolMode.COPY_PASTE);
        GadgetNBT.setCopyStartPos(stack, BlockPos.ZERO);
        GadgetNBT.setCopyEndPos(stack, new BlockPos(2, 2, 2));

        multitool.selectTool(stack, MultitoolMode.DESTRUCTION);
        GadgetNBT.setToolValue(stack, 0, "left");
        GadgetNBT.setToolValue(stack, 0, "right");
        GadgetNBT.setToolValue(stack, 0, "up");
        GadgetNBT.setToolValue(stack, 0, "down");
        GadgetNBT.setToolValue(stack, 0, "depth");

        multitool.selectTool(stack, MultitoolMode.BUILD);

        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // Force a post-login inventory/container diff now that the player's initial sync is complete.
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
    }

    private static void write(String file, String detail) {
        try {
            Path dir = Paths.get(System.getProperty("bge.clientIntegrationResultDir", "build/client-integration"));
            Files.createDirectories(dir);
            Files.write(dir.resolve(file), (detail + "\n").getBytes(StandardCharsets.UTF_8));
            System.out.println("[BGE client integration] " + detail);
        } catch (IOException error) {
            throw new IllegalStateException("cannot write client integration marker " + file, error);
        }
    }
}
