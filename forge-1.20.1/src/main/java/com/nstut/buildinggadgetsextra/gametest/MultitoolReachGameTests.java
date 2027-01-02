package com.nstut.buildinggadgetsextra.gametest;

import com.direwolf20.buildinggadgets2.setup.Config;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.VectorHelper;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.modes.BuildToMe;
import com.mojang.authlib.GameProfile;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.setup.ExtraRegistration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.UUID;

@GameTestHolder(ExtraConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MultitoolReachGameTests {
    // NightConfig autosaves each set. The file watcher can replay a temporary
    // override after the fixture restores it. Keep synchronous changes off disk.
    private static void withTemporaryConfig(Runnable check) {
        var disk = net.minecraftforge.fml.config.ConfigTracker.INSTANCE.fileMap()
                .get("buildinggadgetsextra-server.toml").getConfigData();
        try {
            ExtraConfig.SPEC.setConfig(com.electronwill.nightconfig.core.CommentedConfig.copy(disk));
            check.run();
        } finally {
            ExtraConfig.SPEC.setConfig(disk);
        }
    }

    @GameTest(template = "bge_empty", timeoutTicks = 20)
    public static void allProfilesReachFurtherAndBuildToMeUsesTheExtendedReach(GameTestHelper helper) {
        withTemporaryConfig(() -> checkReach(helper));
    }

    private static void checkReach(GameTestHelper helper) {
        Player player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "bge-reach"));
        ItemStack stack = new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
        BuildersMultitool tool = (BuildersMultitool) stack.getItem();
        int oldNative = Config.RAYTRACE_RANGE.get();
        double oldMultiplier = ExtraConfig.MULTITOOL_RANGE_MULTIPLIER.get();
        int oldOverride = ExtraConfig.MULTITOOL_MAX_RANGE.get();
        try {
            Config.RAYTRACE_RANGE.set(32);
            ExtraConfig.MULTITOOL_RANGE_MULTIPLIER.set(2.0);
            ExtraConfig.MULTITOOL_MAX_RANGE.set(0);
            player.setPos(0.5, 300, 0.5);
            player.setYRot(0);
            player.setXRot(0);
            player.setOldPosAndRot();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            for (MultitoolMode mode : MultitoolMode.values()) {
                tool.selectTool(stack, mode);
                double distance = VectorHelper.getLookingAt(player, stack).getLocation().distanceTo(player.getEyePosition(0));
                helper.assertTrue(Math.abs(distance - 64) < 0.01, mode + " must target at 64 blocks, got " + distance);
            }
            tool.selectTool(stack, MultitoolMode.BUILD);
            GadgetNBT.setToolRange(stack, 999);
            helper.assertTrue(GadgetNBT.getToolRange(stack) == 30, "automatic Build/Exchange cap must be twice 15");
            BuildToMe mode = new BuildToMe() {
                @Override public boolean isPosValid(Level level, Player actor, BlockPos pos, BlockState state) { return true; }
            };
            helper.assertTrue(mode.collectWorld(Direction.NORTH, player, new BlockPos(0, 300, 48),
                    Blocks.STONE.defaultBlockState()).size() == 47, "Build To Me must cross its old 32-block cap");
            tool.selectTool(stack, MultitoolMode.DESTRUCTION);
            GadgetNBT.setToolValue(stack, 20, "left");
            GadgetNBT.setToolValue(stack, 32, "depth");
            helper.assertTrue(GadgetNBT.getToolValue(stack, "left") == 20, "destruction must exceed 16");
            ExtraConfig.MULTITOOL_RANGE_MULTIPLIER.set(1.0);
            helper.assertTrue(GadgetNBT.getToolValue(stack, "left") == 16
                    && GadgetNBT.getToolValue(stack, "depth") == 16, "lower config must bound existing destruction values");
            ItemStack nativeTool = new ItemStack(Registration.Building_Gadget.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, nativeTool);
            ExtraConfig.MULTITOOL_RANGE_MULTIPLIER.set(3.0);
            double nativeDistance = VectorHelper.getLookingAt(player, nativeTool).getLocation().distanceTo(player.getEyePosition(0));
            helper.assertTrue(Math.abs(nativeDistance - 32) < 0.01, "native gadget reach must be unchanged");
            helper.assertTrue(mode.collectWorld(Direction.NORTH, player, new BlockPos(0, 300, 48),
                    Blocks.STONE.defaultBlockState()).size() == 31, "native Build To Me must be unchanged");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Config.RAYTRACE_RANGE.set(oldNative);
            ExtraConfig.MULTITOOL_RANGE_MULTIPLIER.set(oldMultiplier);
            ExtraConfig.MULTITOOL_MAX_RANGE.set(oldOverride);
        }
        helper.succeed();
    }

    @GameTest(template = "bge_empty", timeoutTicks = 60)
    public static void workshopPlanning(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bge-workshop"));
        withTemporaryConfig(() -> com.nstut.buildinggadgetsextra.workshop.WorkshopChecks.plan(helper, player));
        helper.succeed();
    }

    @GameTest(template = "bge_empty", timeoutTicks = 40)
    public static void configurableCopyVolumePreservesAirAndServerBounds(GameTestHelper helper) {
        Player player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "bge-copy-volume"));
        withTemporaryConfig(() -> com.nstut.buildinggadgetsextra.workshop.WorkshopChecks.copyAndRange(
                helper, player, (start,end) -> new net.minecraft.world.phys.AABB(start, end)));
        helper.succeed();
    }

    @GameTest(template = "bge_empty", timeoutTicks = 100)
    public static void millionBlockCopyNetworkRoundTrip(GameTestHelper helper) {
        withTemporaryConfig(() -> com.nstut.buildinggadgetsextra.workshop.CopyChecks.millionBlockCopyNetworkRoundTrip(helper));
    }

    @GameTest(template = "bge_empty", timeoutTicks = 100)
    public static void copyNetworkRejectsMalformedData(GameTestHelper helper) {
        com.nstut.buildinggadgetsextra.workshop.CopyChecks.copyNetworkRejectsMalformedData(helper);
    }


    @GameTest(template = "bge_empty", timeoutTicks = 40)
    public static void arrayAndRadialUseServerSettingsAndRotateStates(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bge-modifiers"));
        ItemStack stack = new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
        BuildersMultitool tool = (BuildersMultitool) stack.getItem();
        tool.selectTool(stack, MultitoolMode.BUILD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        int[] settings = {1,0,0,0,4,0,0,0};
        helper.assertTrue(com.nstut.buildinggadgetsextra.network.ModifierHandler.apply(player, MultitoolMode.BUILD.ordinal(), settings), "server must accept valid modifier parameters");
        helper.assertTrue(!com.nstut.buildinggadgetsextra.network.ModifierHandler.apply(player, MultitoolMode.EXCHANGING.ordinal(), settings), "stale profile request must be rejected");
        helper.assertTrue(!com.nstut.buildinggadgetsextra.network.ModifierHandler.apply(player, MultitoolMode.BUILD.ordinal(), new int[]{17,0,0,0,1,0,0,0}), "hostile copy count must be rejected");
        var sourceState = Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST);
        var mode = new com.direwolf20.buildinggadgets2.util.modes.BaseMode(false) {
            public net.minecraft.resources.ResourceLocation getId() { return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("buildinggadgetsextra", "modifier_test"); }
            public java.util.ArrayList<com.direwolf20.buildinggadgets2.util.datatypes.StatePos> collectWorld(Direction side, net.minecraft.world.entity.player.Player actor, BlockPos start, net.minecraft.world.level.block.state.BlockState state) {
                return new java.util.ArrayList<>(java.util.List.of(new com.direwolf20.buildinggadgets2.util.datatypes.StatePos(state,new BlockPos(2,1,0))));
            }
            public boolean isPosValid(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player actor, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { return true; }
        };
        var start = helper.absolutePos(new BlockPos(3,1,3));
        var plan = mode.collect(Direction.UP,player,start,sourceState);
        helper.assertTrue(plan.size()==4,"radial must produce four candidates");
        helper.assertTrue(plan.stream().anyMatch(e->e.pos.equals(new BlockPos(0,1,2)) && e.state.getValue(net.minecraft.world.level.block.StairBlock.FACING)==Direction.SOUTH),"radial state and position must rotate together");
        helper.assertTrue(plan.stream().anyMatch(e->e.pos.equals(new BlockPos(-2,1,0)) && e.state.getValue(net.minecraft.world.level.block.StairBlock.FACING)==Direction.WEST),"half-turn must preserve stair orientation");
        tool.selectTool(stack,MultitoolMode.EXCHANGING);
        helper.assertTrue(!MultitoolState.getLiveModifiers(stack).enabled(),"modifier settings must not leak between profiles");
        tool.selectTool(stack,MultitoolMode.BUILD);
        helper.assertTrue(MultitoolState.getLiveModifiers(stack).value(4)==4,"profile switching must restore modifiers");
        helper.assertTrue(com.nstut.buildinggadgetsextra.network.ModifierHandler.apply(player,MultitoolMode.BUILD.ordinal(),new int[]{3,-2,1,0,1,0,0,0}),"array settings must apply");
        plan=mode.collect(Direction.UP,player,start,sourceState);
        helper.assertTrue(plan.size()==3 && plan.stream().anyMatch(e->e.pos.equals(new BlockPos(-2,3,0))),"array must translate on all selected axes");
        ItemStack nativeTool = new ItemStack(com.direwolf20.buildinggadgets2.setup.Registration.Building_Gadget.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,nativeTool);
        helper.assertTrue(!com.nstut.buildinggadgetsextra.network.ModifierHandler.apply(player,MultitoolMode.BUILD.ordinal(),settings),"native gadgets must reject addon modifier settings");
        helper.assertTrue(mode.collect(Direction.UP,player,start,sourceState).size()==1,"native gadget plan must remain unchanged");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        helper.succeed();
    }
}
