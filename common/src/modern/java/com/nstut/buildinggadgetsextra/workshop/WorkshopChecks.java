package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.setup.ExtraRegistration;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.function.BiFunction;

public final class WorkshopChecks {
    private static void survivalPaste(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player,
                                      BlockPos start, BuildersMultitool tool, boolean removeBeforeConfirm) {
        var level = helper.getLevel();
        var mode = player.gameMode.getGameModeForPlayer();
        var held = player.getMainHandItem();
        var inv = player.getInventory();
        var first = inv.getItem(9);
        var second = inv.getItem(10);
        var stack = new ItemStack(tool);
        tool.selectTool(stack, MultitoolMode.COPY_PASTE);
        GadgetNBT.setMode(stack, new com.direwolf20.buildinggadgets2.util.modes.Paste());
        var data = com.direwolf20.buildinggadgets2.common.worlddata.BG2Data.get(level.getServer().overworld());
        var id = GadgetNBT.getUUID(stack);
        var blocks = new java.util.ArrayList<StatePos>();
        for (int i=0;i<3;i++) blocks.add(new StatePos(Blocks.STONE.defaultBlockState(), BlockPos.ZERO.east(i)));
        blocks.add(new StatePos(Blocks.AIR.defaultBlockState(), BlockPos.ZERO.east(3)));
        data.addToCopyPaste(id, blocks);
        GadgetNBT.setCopyUUID(stack);
        if (!GadgetNBT.getPasteReplace(stack)) GadgetNBT.toggleSetting(stack, Platform.PASTE_REPLACE);
        String prefix = "BGEWorkshop1_" + MultitoolMode.COPY_PASTE.serializedName() + "_";
        Platform.write(stack, prefix + "settings", "remap=stone>oak_planks");
        Platform.write(stack, prefix + "anchor", level.dimension()+";base:"+start.getX()+","+start.getY()+","+start.getZ());
        try {
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            level.setBlockAndUpdate(start.east(2), Blocks.OAK_PLANKS.defaultBlockState());
            inv.setItem(9, new ItemStack(Items.OAK_PLANKS));
            inv.setItem(10, new ItemStack(Items.OAK_PLANKS));
            String receipt = "1234567890abcdef1234567890abcdef";
            int queueSize = ServerTickHandler.buildMap.size();
            StockSlots.chargeFixture(stack);
            int charge = com.direwolf20.buildinggadgets2.util.BuildingUtils.getEnergyStored(stack);
            helper.assertTrue(!player.isCreative() && charge>0, "Need charged survival Multitool");
            helper.assertTrue(Workshop.run(player, "review", receipt+" preview")==1,
                    "Loaded paste must use two split planks, skipping air and the matching target");
            if (!removeBeforeConfirm) {
                var existing = new java.util.HashSet<>(ServerTickHandler.buildMap.keySet());
                helper.assertTrue(Workshop.run(player, "accept", receipt)==1, "Funded survival paste must enqueue");
                var jobs = ServerTickHandler.buildMap.keySet().stream().filter(key -> !existing.contains(key)).toList();
                helper.assertTrue(jobs.size()==1, "Exactly one paste job");
                var jobId = jobs.get(0);
                try {
                    var job = ServerTickHandler.buildMap.get(jobId);
                    helper.assertTrue(job.statePosList.size()==2 && job.buildType==ServerBuildList.BuildType.BUILD,
                            "Only the two changed positions should be queued");
                    for (int i=0; i<2; i++) ServerTickHandler.build(job,player);
                    int debit = charge - com.direwolf20.buildinggadgets2.util.BuildingUtils.getEnergyStored(stack);
                    helper.assertTrue(job.statePosList.isEmpty() && inv.getItem(9).isEmpty() && inv.getItem(10).isEmpty()
                            && debit==2*com.direwolf20.buildinggadgets2.util.BuildingUtils.getEnergyCost(stack),
                            "Pay exactly two planks and two active-profile FE charges");
                    for (int i=0; i<2; i++) {
                        helper.assertTrue(level.getBlockEntity(start.east(i)) instanceof
                                com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE be
                                && be.targetBlock.is(Blocks.OAK_PLANKS), "Real queue must place the remapped block");
                    }
                    helper.assertTrue(level.getBlockState(start.east(2)).is(Blocks.OAK_PLANKS)
                            && level.getBlockState(start.east(3)).isAir(), "Matching block and air must remain untouched");
                } finally {
                    ServerTickHandler.buildMap.remove(jobId);
                }
                return;
            }
            inv.setItem(10, ItemStack.EMPTY);
            helper.assertTrue(Workshop.run(player, "accept", receipt)==0, "Confirmation cannot reuse missing stock");
            helper.assertTrue(inv.getItem(9).getCount()==1 && level.getBlockState(start).isAir()
                    && level.getBlockState(start.east()).isAir() && ServerTickHandler.buildMap.size()==queueSize
                    && com.direwolf20.buildinggadgets2.util.BuildingUtils.getEnergyStored(stack)==charge,
                    "A refused paste may not spend FE, consume materials or enqueue changes");
            inv.setItem(10, new ItemStack(Items.OAK_PLANKS));
            helper.assertTrue(Workshop.run(player, "accept", receipt)==0, "Failed confirmation consumes the preview");
        } finally {
            data.getCopyPasteList(id,true);
            for (int i=0;i<3;i++) level.setBlockAndUpdate(start.east(i),Blocks.AIR.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND,held);
            inv.setItem(9,first);
            inv.setItem(10,second);
            player.gameMode.changeGameModeForPlayer(mode);
        }
    }

    private static void loadedPaste(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player,
                                    BlockPos start, BuildersMultitool tool) {
        ItemStack stack=new ItemStack(tool);
        tool.selectTool(stack,MultitoolMode.COPY_PASTE);
        GadgetNBT.setMode(stack,new com.direwolf20.buildinggadgets2.util.modes.Paste());
        var blocks=new java.util.ArrayList<StatePos>();
        blocks.add(new StatePos(Blocks.STONE.defaultBlockState(),BlockPos.ZERO));
        blocks.add(new StatePos(Blocks.STONE.defaultBlockState(),BlockPos.ZERO.east()));
        blocks.add(new StatePos(Blocks.AIR.defaultBlockState(),BlockPos.ZERO.east(2)));
        var data=com.direwolf20.buildinggadgets2.common.worlddata.BG2Data.get(helper.getLevel().getServer().overworld());
        var id=GadgetNBT.getUUID(stack);
        data.addToCopyPaste(id,blocks);
        GadgetNBT.setCopyUUID(stack);
        var copy=GadgetNBT.getCopyUUID(stack);
        var options=new com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions("remap=stone>oak_planks");
        helper.getLevel().setBlockAndUpdate(start.east(),Blocks.DIRT.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(start.east(2),Blocks.DIRT.defaultBlockState());
        try {
            for(boolean replace:new boolean[]{false,true,false,true}) {
                if(GadgetNBT.getPasteReplace(stack)!=replace) GadgetNBT.toggleSetting(stack,Platform.PASTE_REPLACE);
                tool.selectTool(stack,MultitoolMode.BUILD);
                stack=stack.copy();
                tool.selectTool(stack,MultitoolMode.COPY_PASTE);
                helper.assertTrue(copy.equals(GadgetNBT.getCopyUUID(stack)) && id.equals(GadgetNBT.getUUID(stack))
                        && GadgetNBT.getPasteReplace(stack)==replace,"Loaded template lost its replacement setting");
                var plan=new Blueprint(player,stack,options).plan(start,false);
                helper.assertTrue(plan.size()==(replace?2:1) && plan.stream().allMatch(c->c.after().is(Blocks.OAK_PLANKS)
                        && (c.pos().equals(start) || replace && c.pos().equals(start.east()))),"Wrong replacement targets");
                helper.assertTrue(Blueprint.sketch(player,stack,options,start,blocks).equals(
                        plan.stream().map(c->new PlanPreview.Cell(c.pos(),c.after())).toList()),"Paste preview differs from plan");
            }
            var pin=start.west();
            String key="BGEWorkshop1_"+MultitoolMode.COPY_PASTE.serializedName()+"_anchor";
            Platform.write(stack,key,helper.getLevel().dimension()+";base:"+pin.getX()+","+pin.getY()+","+pin.getZ());
            var before=Workshop.PasteState.read(stack);
            for(int dx:new int[]{1,0}) {
                GadgetNBT.setRelativePaste(stack,new BlockPos(dx,0,0));
                var origin=Workshop.placementOrigin(pin,options,stack);
                helper.assertTrue(origin.equals(pin.east(dx)) && before.equals(Workshop.PasteState.read(stack))==(dx==0),
                        "Pinned paste must track changes and reset");
                var shifted=new Blueprint(player,stack,options).plan(origin,false);
                helper.assertTrue(!shifted.isEmpty() && Workshop.sketch(player,stack,"remap=stone>oak_planks",blocks).equals(
                        shifted.stream().map(c->new PlanPreview.Cell(c.pos(),c.after())).toList()),"Pinned paste preview diverged");
            }
            var distant=start.east(10000);
            var backInRange=java.util.List.of(new StatePos(Blocks.STONE.defaultBlockState(),start.subtract(distant)));
            try {
                Blueprint.sketch(player,stack,options,distant,backInRange);
                throw new IllegalStateException("Unreachable origin produced a partial preview");
            } catch (IllegalArgumentException rejected) {
                helper.assertTrue(rejected.getMessage().contains("Origin unavailable"),"Check origin before relative cells");
            }
            Platform.write(stack,key,"");
            // The first target is empty. A build-only queue would silently skip the second one.
            var actor=Platform.creativePlayer(helper);
            actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
            actor.setPos(player.getX(),player.getY(),player.getZ());
            var changes=new Blueprint(player,stack,options).plan(start,false);
            var jobId=Workshop.submit(helper.getLevel(),actor,stack,changes);
            var written=new java.util.ArrayList<Blueprint.Change>();
            try {
                WorkshopQueue.track(jobId,changes,written::addAll);
                var job=ServerTickHandler.buildMap.get(jobId);
                helper.assertTrue(job.buildType==ServerBuildList.BuildType.EXCHANGE,"Mixed paste needs a replacement queue");
                for(int i=0;i<changes.size() && !job.statePosList.isEmpty();i++) ServerTickHandler.exchange(job,actor);
                helper.assertTrue(written.size()==2 && written.containsAll(changes)
                        && helper.getLevel().getBlockState(start.east(2)).is(Blocks.DIRT),
                        "Mixed paste must write both solid entries and leave source air alone");
            } finally {
                ServerTickHandler.buildMap.remove(jobId);
            }
        } finally {
            data.getCopyPasteList(id,true);
            helper.getLevel().setBlockAndUpdate(start,Blocks.AIR.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(start.east(),Blocks.AIR.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(start.east(2),Blocks.AIR.defaultBlockState());
        }
    }

    public static void plan(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player) {
        ItemStack stack=new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
        BuildersMultitool tool=(BuildersMultitool)stack.getItem();
        tool.selectTool(stack,MultitoolMode.BUILD);
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        BlockPos start=helper.absolutePos(new BlockPos(1,3,1));
        player.setPos(start.getX()+0.5,start.getY()+1,start.getZ()+0.5);
        for(int i=0;i<4;i++) helper.getLevel().setBlockAndUpdate(start.offset(i,0,0),Blocks.AIR.defaultBlockState());
        WorkshopStockChecks.run(helper,player,stack);
        survivalPaste(helper,player,start,tool,true);
        survivalPaste(helper,player,start,tool,false);
        loadedPaste(helper,player,start,tool);
        String defaults=ExtraConfig.WORKSHOP_DEFAULTS.get();
        try {
            ItemStack fresh=new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
            tool.selectTool(fresh,MultitoolMode.COPY_PASTE);
            var blocks=new java.util.ArrayList<com.direwolf20.buildinggadgets2.util.datatypes.StatePos>();
            blocks.add(new com.direwolf20.buildinggadgets2.util.datatypes.StatePos(Blocks.STONE.defaultBlockState(),BlockPos.ZERO));
            GadgetNBT.setMode(fresh,new com.direwolf20.buildinggadgets2.util.modes.Paste());
            ExtraConfig.WORKSHOP_DEFAULTS.set("turn=1 repeat=2");
            String reset="turn=0 repeat=1 trim=0 connected=0 offset=0,0,0 grid=1 crop=0,0,0;0,0,0 origin=0,0,0 mask=any source=any";
            helper.assertTrue(Workshop.planned(fresh,"") && !Workshop.planned(fresh,reset)
                    && Workshop.planned(fresh,reset+" origin=min") && Workshop.planned(fresh,reset+" turn=1"),
                    "Returning transforms to defaults restores native Paste until a transform is active again");
            ExtraConfig.WORKSHOP_DEFAULTS.set("export=1 remap=stone>dirt");
            helper.assertTrue(Workshop.export(player,fresh,blocks).get(0).state.is(Blocks.DIRT),"New templates honor pack export rules");
            ExtraConfig.WORKSHOP_DEFAULTS.set("export=1 remap=stone>unknown:missing");
            helper.assertTrue(Workshop.export(player,fresh,blocks)==blocks,"Invalid defaults keep original blocks");
        } finally {
            ExtraConfig.WORKSHOP_DEFAULTS.set(defaults);
        }
        String expectedPolicy=System.getenv("BGE_TEST_UPLOAD_POLICY");
        if (expectedPolicy!=null) {
            var policy=com.nstut.buildinggadgetsextra.common.StructureUploadPolicy.current();
            helper.assertTrue(policy.status(player.getUUID(),false).equals("Structure uploads = "+expectedPolicy+" (denied)")
                    && policy.allows(player.getUUID(),true)==expectedPolicy.equals("OPERATORS"),
                    "Server startup must load the configured restricted upload policy");
        }
        String profile="BGEWorkshop1_"+MultitoolMode.BUILD.serializedName()+"_";
        helper.assertTrue(Workshop.run(player,"set","size=2,1,1 palette=stone mask=air")==1,
                "Server must accept a valid profile");
        String original=Platform.read(stack,profile+"settings");
        helper.assertTrue(original.contains("palette=stone") && Workshop.run(player,"save","8")==1,
                "Preset must save the active settings");
        helper.assertTrue(Workshop.run(player,"apply","0123456789ab grid=0")==0 && Workshop.run(player,"anchor","129")==0
                && Workshop.run(player,"set","mask="+String.join("|",java.util.Collections.nCopies(17,"air")))==0
                && original.equals(Platform.read(stack,profile+"settings")),"Invalid overrides must leave settings intact");
        helper.assertTrue(Workshop.run(player,"reset","")==1 && Platform.read(stack,profile+"settings").isEmpty(),
                "Reset returns to pack defaults");
        helper.assertTrue(Workshop.run(player,"load","8")==1 && original.equals(Platform.read(stack,profile+"settings")),
                "Preset must survive resetting the profile");
        Workshop.run(player,"reset","");
        helper.assertTrue(!Workshop.planned(stack,"") && !Workshop.usePlan(player),"Native mode must retain BG2 input");
        helper.assertTrue(Workshop.run(player,"set","shape=cone size=5,3,5 palette=stone")==1 &&
                Workshop.planned(stack,""),"Saved shapes take over the active geometry");
        helper.assertTrue(Workshop.run(player,"apply","0123456789ab shape=- points=- size=- axis=- shell=-")==1 &&
                Workshop.planned(stack,"") && !Workshop.configured(stack).contains("shape=")
                && Workshop.configured(stack).contains("palette=stone"),"Basic mode keeps material settings only");
        Workshop.run(player,"reset","");
        var opts=new com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions(
                "shape=line size=3,1,1 repeat=2 step=1,0,0 palette=oak_planks variant=stairs properties=facing:east,half:top mask=air&!stone connected=1");
        var planner=new Blueprint(player,stack,opts);
        var changes=planner.plan(start,false);
        helper.assertTrue(changes.size()==4,"Overlap must be deduplicated before assignment, got "+changes.size());
        helper.assertTrue(changes.equals(new Blueprint(player,stack,opts).plan(start,false)),"Preview must match repeated server plan");
        helper.assertTrue(!planner.available(start.offset(10000,0,0)),"Reject distant anchors");
        var sketch=Blueprint.sketch(player,stack,opts,start,null);
        helper.assertTrue(sketch.equals(changes.stream().map(c->new PlanPreview.Cell(c.pos(),c.after())).toList()),
                "Draft and server must agree on connected, repeated stairs with state overrides");
        var packet=new PlanPreview(GadgetNBT.getUUID(stack),"0123456789abcdef0123456789abcdef",sketch);
        var wire=Platform.wire(helper);
        try {
            packet.write(wire);
            helper.assertTrue(packet.equals(PlanPreview.read(wire)) && !wire.isReadable(),"Preview packet round trip");
            wire.clear();
            wire.writeUUID(packet.gadget()); wire.writeUtf(""); wire.writeVarInt(65536+97);
            try {
                PlanPreview.read(wire);
                throw new IllegalStateException("Unbounded preview accepted");
            } catch (IllegalArgumentException expected) {
                helper.assertTrue(expected.getMessage().contains("size"),"Expected bounded preview error");
            }
        } finally { wire.release(); }
        var stairs=changes.get(0).after();
        helper.assertTrue(stairs.is(Blocks.OAK_STAIRS),"Family lookup");
        var rules=new Materials(new com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions(
                "remap=oak_stairs>spruce_stairs mask=stone|state:half=top"),player,stack);
        var remapped=rules.resolve(stairs,start);
        helper.assertTrue(remapped.is(Blocks.SPRUCE_STAIRS) && rules.accepts(stairs,remapped)
                && remapped.getValue(net.minecraft.world.level.block.StairBlock.FACING)==net.minecraft.core.Direction.EAST,
                "Remapping must retain orientation and half");
        helper.getLevel().setBlockAndUpdate(start.offset(1,0,0),Blocks.STONE.defaultBlockState());
        helper.assertTrue(new Blueprint(player,stack,opts).plan(start,false).size()==1,"Connected mask cannot cross a filtered cell");
        helper.assertTrue(changes.get(0).reverse().reverse().equals(changes.get(0)),"History is reversible");
        java.util.UUID id=java.util.UUID.randomUUID();
        java.util.List<Blueprint.Change> written=new java.util.ArrayList<>();
        try {
            for (var c:changes) ServerTickHandler.addToMap(id,new StatePos(c.after(),c.pos()),helper.getLevel(),
                    GadgetNBT.getRenderTypeByte(stack),player,false,false,stack,ServerBuildList.BuildType.BUILD,true,BlockPos.ZERO);
            WorkshopQueue.track(id,changes,written::addAll);
            var job=ServerTickHandler.buildMap.get(id);
            // Replace one queued cell with another replaceable state. BG2 alone would overwrite it.
            helper.getLevel().setBlockAndUpdate(start.offset(1,0,0),Blocks.WATER.defaultBlockState());
            for(int i=0;i<4;i++) ServerTickHandler.build(job,player);
            helper.assertTrue(helper.getLevel().getBlockState(start.offset(1,0,0)).is(Blocks.WATER),"Queued edit overwrote a diverged cell");
            helper.assertTrue(written.size()==3 && !written.contains(changes.get(1)),"Undo must only include submitted render transitions");
        } finally {
            ServerTickHandler.buildMap.remove(id);
            for (var c:changes) helper.getLevel().setBlockAndUpdate(c.pos(),Blocks.AIR.defaultBlockState());
        }
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        helper.assertTrue(Finishing.allowed(player,Blocks.OAK_LOG.defaultBlockState())
                && !Finishing.allowed(player,Blocks.CHEST.defaultBlockState()),"Finishing whitelist");
        var tools=java.util.List.of(Items.IRON_AXE,Items.IRON_HOE,Items.IRON_SHOVEL);
        var results=java.util.List.of(Blocks.STRIPPED_OAK_LOG,Blocks.FARMLAND,Blocks.DIRT_PATH);
        for(int i=0;i<tools.size();i++) {
            var initial=(i==0?Blocks.OAK_LOG:Blocks.DIRT).defaultBlockState();
            helper.getLevel().setBlockAndUpdate(start,initial);
            helper.getLevel().setBlockAndUpdate(start.above(),Blocks.AIR.defaultBlockState());
            ItemStack hand=new ItemStack(tools.get(i));
            player.setItemInHand(InteractionHand.OFF_HAND,hand);
            var batch=java.util.List.of(new Blueprint.Change(start,initial,initial));
            helper.assertTrue(Finishing.run(player,batch)==1 && helper.getLevel().getBlockState(start).is(results.get(i)),
                    "Expected vanilla finishing with "+tools.get(i));
            helper.assertTrue(Finishing.run(player,batch)==0,"Do not reuse stale finishing plan");
            helper.assertTrue(player.isCreative() || hand.getDamageValue()==1,"Survival finishing charges durability once");
        }
        // The receipt covers exactly one preview on the held tool. A wrong click must not
        // consume the current preview and a second submission cannot repeat the job.
        String receipt="11111111111111111111111111111111";
        Platform.write(stack,profile+"anchor",helper.getLevel().dimension()+";"+start.getX()+","+start.getY()+","+start.getZ());
        helper.getLevel().setBlockAndUpdate(start,Blocks.OAK_LOG.defaultBlockState());
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.IRON_AXE));
        helper.assertTrue(Workshop.run(player,"review",receipt+" finish")==1
                && Workshop.run(player,"accept","22222222222222222222222222222222")==0
                && helper.getLevel().getBlockState(start).is(Blocks.OAK_LOG),"Only the displayed preview can be confirmed");
        helper.assertTrue(Workshop.run(player,"accept",receipt)==1
                && helper.getLevel().getBlockState(start).is(Blocks.STRIPPED_OAK_LOG)
                && Workshop.run(player,"accept",receipt)==0,"Review commits exactly once");
        helper.getLevel().setBlockAndUpdate(start,Blocks.AIR.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    }

    public static void copyAndRange(GameTestHelper helper, Player player, BiFunction<BlockPos,BlockPos,AABB> areaFactory) {
        int previous = ExtraConfig.MAX_COPY_VOLUME.get();
        String expectedLimit = System.getenv("BGE_TEST_COPY_LIMIT");
        if (expectedLimit != null) helper.assertTrue(ExtraConfig.maxCopyVolume()==Integer.parseInt(expectedLimit),
                "Initial loaded server copy limit must match the on-disk fixture");
        int previousCut = ExtraConfig.MAX_CUT_VOLUME.get();
        int previousRange = ExtraConfig.NATIVE_RANGE.get();
        int previousMulti = ExtraConfig.MULTITOOL_MAX_RANGE.get();
        try {
            for (var item : new net.minecraft.world.item.Item[]{Registration.Building_Gadget.get(), Registration.Exchanging_Gadget.get()}) {
                ItemStack nativeTool = new ItemStack(item);
                ExtraConfig.NATIVE_RANGE.set(45);
                GadgetNBT.setToolRange(nativeTool, 42);
                helper.assertTrue(GadgetNBT.getToolRange(nativeTool) == 42, "native range override");
                ExtraConfig.NATIVE_RANGE.set(15);
                helper.assertTrue(GadgetNBT.getToolRange(nativeTool) == 15, "restored native cap");
            }
            ExtraConfig.MAX_CUT_VOLUME.set(0);
            ItemStack nativeCopy = new ItemStack(com.direwolf20.buildinggadgets2.setup.Registration.CopyPaste_Gadget.get());
            ItemStack multitool = new ItemStack(ExtraRegistration.BUILDERS_MULTITOOL.get());
            ExtraConfig.MAX_COPY_VOLUME.set(Integer.MAX_VALUE);
            helper.assertTrue(ExtraConfig.maxCopyVolume()==Integer.MAX_VALUE && ExtraConfig.maxCutVolume()==Integer.MAX_VALUE,
                    "Copy and inherited Cut accept the signed integer ceiling");
            ExtraConfig.MULTITOOL_MAX_RANGE.set(4096);
            for (var mode : new MultitoolMode[]{MultitoolMode.BUILD,MultitoolMode.EXCHANGING}) {
                ((BuildersMultitool) multitool.getItem()).selectTool(multitool,mode);
                GadgetNBT.setToolRange(multitool,4097);
                helper.assertTrue(GadgetNBT.getToolRange(multitool)==4096,"Multitool range clamps at 4096");
            }
            ((BuildersMultitool) multitool.getItem()).selectTool(multitool, MultitoolMode.COPY_PASTE);
            for (ItemStack stack : new ItemStack[]{nativeCopy, multitool}) {
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                // Above world height: a large all-air selection without loading extra chunks.
                BlockPos start = new BlockPos(0, 1000, 0);
                GadgetNBT.setCopyStartPos(stack, start);
                GadgetNBT.setCopyEndPos(stack, start.offset(120, 120, 10));
                // Use this version's native box semantics to measure the regression fixture.
                var area = areaFactory.apply(start, GadgetNBT.getCopyEndPos(stack));
                int expected = (int) BlockPos.betweenClosedStream(area).count();
                BlockPos last = BlockPos.betweenClosedStream(area).reduce((a, b) -> b.immutable()).orElseThrow().subtract(start);
                helper.assertTrue(expected > 100_000 && expected < 1_000_000, "fixture must cross the old cap");
                com.direwolf20.buildinggadgets2.util.modes.Copy copy = new com.direwolf20.buildinggadgets2.util.modes.Copy();
                ExtraConfig.MAX_COPY_VOLUME.set(100_000);
                helper.assertTrue(copy.collectWorld(net.minecraft.core.Direction.UP, player, start,
                        Blocks.AIR.defaultBlockState()).isEmpty(), "default cap must reject this large air selection");
                ExtraConfig.MAX_COPY_VOLUME.set(1_000_000);
                helper.assertTrue(copy.collectWorld(net.minecraft.core.Direction.UP, player, start,
                        Blocks.AIR.defaultBlockState()).size()==expected, "one-million configuration must accept this selection");
                ExtraConfig.MAX_COPY_VOLUME.set(expected);
                helper.assertTrue(ExtraConfig.maxCutVolume() == expected, "unset Cut follows Copy");
                ExtraConfig.MAX_CUT_VOLUME.set(12345);
                helper.assertTrue(ExtraConfig.maxCutVolume() == 12345, "explicit Cut cap");
                ExtraConfig.MAX_CUT_VOLUME.set(0);
                var copied = copy.collectWorld(net.minecraft.core.Direction.UP, player, start, Blocks.AIR.defaultBlockState());
                helper.assertTrue(copied.size() == expected, "configured cap must accept every position including air, got " + copied.size());
                helper.assertTrue(copied.stream().allMatch(entry -> entry.state.isAir()), "air entries must be preserved");
                helper.assertTrue(copied.stream().anyMatch(entry -> entry.pos.equals(BlockPos.ZERO))
                        && copied.stream().anyMatch(entry -> entry.pos.equals(last)),
                        "relative selection bounds must be preserved");
                ExtraConfig.MAX_COPY_VOLUME.set(expected - 1);
                try {
                    Blueprint.checkedTemplate(copied,new com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions(""),expected);
                    throw new IllegalStateException("Cached preview ignored lowered copy limit");
                } catch (IllegalArgumentException rejected) {
                    helper.assertTrue(rejected.getMessage().contains(Integer.toString(expected-1)),"Show actual copy limit");
                }
                helper.assertTrue(copy.collectWorld(net.minecraft.core.Direction.UP, player, start,
                        Blocks.AIR.defaultBlockState()).isEmpty(), "lowering the server cap must reject existing selections");
            }
        } finally {
            ExtraConfig.MAX_CUT_VOLUME.set(previousCut);
            ExtraConfig.MULTITOOL_MAX_RANGE.set(previousMulti);
            ExtraConfig.NATIVE_RANGE.set(previousRange);
            ExtraConfig.MAX_COPY_VOLUME.set(previous);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }
}
