package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.util.*;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.StructureUploadPolicy;
import com.nstut.buildinggadgetsextra.structure.NativeStructureBridge;
import com.nstut.buildinggadgetsextra.common.planner.*;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.workshop.Blueprint.Change;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import static com.nstut.buildinggadgetsextra.workshop.PlanPreview.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import com.direwolf20.buildinggadgets2.api.gadgets.GadgetModes;

import java.util.*;

public final class Workshop {
    private record Key(UUID tool,MultitoolMode mode,String dimension) {}
    public record PasteState(BlockPos offset,boolean replace,UUID copy) {
        public static PasteState read(ItemStack stack) {
            if (!(stack.getItem() instanceof BuildersMultitool)
                    || MultitoolState.getActiveMode(stack)!=MultitoolMode.COPY_PASTE) return null;
            return new PasteState(GadgetNBT.getRelativePaste(stack),GadgetNBT.getPasteReplace(stack),
                    GadgetNBT.hasCopyUUID(stack)?GadgetNBT.getCopyUUID(stack):null);
        }
    }
    private record Preview(PasteState paste,String action,List<Change> changes,long expiry,Item offhand,String settings,String receipt) {}
    private String receipt="";
    private final List<Cell> markers=new ArrayList<>();
    private void show(List<Change> changes,boolean finish) {
        List<Cell> cells=new ArrayList<>(changes.size()+markers.size());
        for (Change change:changes) {
            if (finish || change.after().isAir()) cells.add(new Cell(change.pos(),finish?FINISH:REMOVE));
            else cells.add(new Cell(change.pos(),change.after()));
        }
        cells.addAll(markers);
        Platform.preview(player,new PlanPreview(GadgetNBT.getUUID(tool),receipt,cells));
    }
    private long previewEnergy;
    private static final class Session {
        final Deque<List<Change>> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
        Preview pending;
        long lastPreview=-1;
    }
    // No world/player references in entries. Keep recent profiles only and enforce a per-profile cell budget.
    private static final Map<ServerPlayer,Map<Key,Session>> sessions=new WeakHashMap<>();
    private final ServerPlayer player;
    private final ServerLevel world;
    private final ItemStack tool;
    private final MultitoolMode mode;
    private final String prefix,dimension;
    private final Session session;
    private final WorkshopOptions options;
    private final Blueprint blueprint;

    public static String storedSettings(ItemStack tool) {
        if (!(tool.getItem() instanceof BuildersMultitool)) return "";
        return Platform.read(tool,"BGEWorkshop1_"+MultitoolState.getActiveMode(tool).serializedName()+"_settings");
    }

    public static String configured(ItemStack tool) {
        String stored=storedSettings(tool);
        return stored.isEmpty()?ExtraConfig.WORKSHOP_DEFAULTS.get():stored;
    }

    public static boolean planned(ItemStack tool,String draft) {
        if (!(tool.getItem() instanceof BuildersMultitool) || ExtraConfig.PLAN_LIMIT.get()==0) return false;
        var mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.CUT_PASTE || mode==MultitoolMode.COPY_PASTE
                && !GadgetNBT.getMode(tool).getId().getPath().equals("paste")) return false;
        String encoded=configured(tool);
        if (encoded.isBlank() && draft.isBlank() && Platform.read(tool,"BGEWorkshop1_"+mode.serializedName()+"_anchor").isEmpty()) return false;
        try {
            var o=new WorkshopOptions(encoded+" "+draft);
            // Editors write explicit defaults when a control is reset. Keep native limits in that case.
            for (String key : new String[]{"shape","palette","lock","remap","variant","properties"})
                if (!o.get(key,"").isEmpty()) return true;
            if (o.number("grid",1,1,128)>1 || o.number("repeat",1,1,32)>1
                    || o.number("connected",0,0,1)!=0 || o.number("trim",0,0,1)!=0 || o.number("turn",0,0,3)!=0
                    || !o.get("mask","any").equals("any") || !o.get("source","any").equals("any")
                    || !o.get("offset","0,0,0").equals("0,0,0") || !o.get("origin","0,0,0").equals("0,0,0")
                    || !o.get("crop","0,0,0;0,0,0").equals("0,0,0;0,0,0")) return true;
            return !Platform.read(tool,"BGEWorkshop1_"+mode.serializedName()+"_anchor").isEmpty();
        } catch(IllegalArgumentException malformed) { return !draft.isBlank(); }
    }

    /** Never fall through to an unrelated native operation when a planned click is rejected. */
    public static boolean usePlan(net.minecraft.world.entity.player.Player player) {
        if (!planned(player.getMainHandItem(),"")) return false;
        if (player instanceof ServerPlayer server) {
            try {
                new Workshop(server).review("place",null);
            } catch (IllegalArgumentException | ArithmeticException failure) {
                server.sendSystemMessage(Component.literal("Multitool: "+failure.getMessage()));
            }
        }
        return true;
    }

    private Workshop(ServerPlayer p) {
        player=p;
        world=(ServerLevel)p.level();
        tool=p.getMainHandItem();
        if (!(tool.getItem() instanceof BuildersMultitool) || player.isSpectator() || !player.mayBuild())
            throw new IllegalArgumentException("Hold a Builder's Multitool in your main hand in survival or creative");
        mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.CUT_PASTE) throw new IllegalArgumentException("Cut ownership is locked. Switch profiles.");
        prefix="BGEWorkshop1_"+mode.serializedName()+"_";
        dimension=world.dimension().toString();
        var profiles=sessions.computeIfAbsent(player,k->new LinkedHashMap<>(16,0.75f,true));
        session=profiles.computeIfAbsent(new Key(GadgetNBT.getUUID(tool),mode,dimension),k->new Session());
        if(profiles.size()>8) profiles.remove(profiles.keySet().iterator().next());
        options=effectiveSettings(p,tool);
        blueprint=new Blueprint(player,tool,options);
    }

    private static WorkshopOptions effectiveSettings(ServerPlayer player,ItemStack tool) {
        try {
            var loaded=new WorkshopOptions(configured(tool));
            if (storedSettings(tool).isEmpty()) {
                new Materials(loaded,player,tool);
                loaded.geometry(ExtraConfig.PLAN_LIMIT.get());
                loaded.number("export",0,0,1);
            }
            return loaded;
        } catch (IllegalArgumentException invalid) {
            player.sendSystemMessage(Component.literal("Multitool: Invalid workshop defaults or saved settings. Using built-in defaults."));
            return new WorkshopOptions("");
        }
    }

    /** Export only the derived states. Never move tile data to a different block. */
    public static ArrayList<StatePos> export(ServerPlayer player,ItemStack stack,ArrayList<StatePos> source) {
        if (!(stack.getItem() instanceof BuildersMultitool) || MultitoolState.getActiveMode(stack)!=MultitoolMode.COPY_PASTE
                || ExtraConfig.PLAN_LIMIT.get()==0) return source;
        WorkshopOptions settings=effectiveSettings(player,stack);
        if (settings.number("export",0,0,1)==0) return source;
        if (source.size()>ExtraConfig.maxCopyVolume()) throw new IllegalArgumentException("Template exceeds server limit");
        Materials rules=new Materials(settings,player,stack);
        ArrayList<StatePos> result=new ArrayList<>(source.size());
        for (StatePos entry:source) {
            var state=entry.state.isAir()?entry.state:rules.resolve(entry.state,entry.pos);
            if (state!=entry.state && (entry.state.hasBlockEntity() || state.hasBlockEntity()))
                throw new IllegalArgumentException("Cannot remap block entities");
            result.add(new StatePos(state,entry.pos));
        }
        return result;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root=Commands.literal("bge").executes(c -> {
            c.getSource().getPlayerOrException().sendSystemMessage(Component.literal(
                "Copy "+ExtraConfig.maxCopyVolume()+" • Cut "+ExtraConfig.maxCutVolume()+" • Native range "+ExtraConfig.NATIVE_RANGE.get()
                +" • Multitool range "+ExtraConfig.multitoolMaxRange()+" • "+Platform.CONFIG_PATH+" • Workshop "+ExtraConfig.PLAN_LIMIT.get()+" • /bge set shape=cone size=7,5,7 → /bge preview → /bge confirm"));
            return 1;
        });
        for (String name:List.of("apply","review","accept","show","reset","set","save","load","anchor","clear","preview","confirm","undo","redo","finish")) {
            var node=Commands.literal(name).executes(c->run(c.getSource().getPlayerOrException(),name,""));
            if (Set.of("apply","review","accept","set","save","load","anchor").contains(name))
                node.then(Commands.argument("options",StringArgumentType.greedyString()).executes(c ->
                        run(c.getSource().getPlayerOrException(),name,StringArgumentType.getString(c,"options"))));
            root.then(node);
        }
        root.then(Commands.literal("uploads").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            player.sendSystemMessage(Component.literal(StructureUploadPolicy.current().status(
                    player.getUUID(), NativeStructureBridge.isUploadOperator(player))));
            return 1;
        }).then(Commands.literal("reload").requires(NativeStructureBridge::canManageUploads).executes(context -> {
            String result = StructureUploadPolicy.reload();
            if (!StructureUploadPolicy.current().loaded()) throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    Component.literal(result)).create();
            context.getSource().sendSuccess(() -> Component.literal(result), false);
            return 1;
        })).then(Commands.literal("check").requires(NativeStructureBridge::canManageUploads)
                .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player()).executes(context -> {
                    var target = net.minecraft.commands.arguments.EntityArgument.getPlayer(context, "player");
                    String result = target.getScoreboardName() + " " + StructureUploadPolicy.current().status(
                            target.getUUID(), NativeStructureBridge.isUploadOperator(target));
                    context.getSource().sendSuccess(() -> Component.literal(result), false);
                    return 1;
                }))));
        dispatcher.register(root);
    }

    static int run(ServerPlayer p,String name,String args) {
        try {
            if (ExtraConfig.PLAN_LIMIT.get()==0) throw new IllegalArgumentException("Workshop disabled");
            if (name.equals("reset") && p.getMainHandItem().getItem() instanceof BuildersMultitool) {
                var stack=p.getMainHandItem();
                String key="BGEWorkshop1_"+MultitoolState.getActiveMode(stack).serializedName()+"_";
                Platform.write(stack,key+"settings","");
                Platform.write(stack,key+"anchor","");
            }
            new Workshop(p).execute(name,args);
            return 1;
        } catch (IllegalArgumentException | ArithmeticException error) {
            if (name.equals("apply") && args.matches("[0-9a-f]{12} .+")) {
                String id=args.substring(0,12);
                p.sendSystemMessage(Component.literal("Save failed: "+error.getMessage())
                        .withStyle(s -> s.withInsertion("bge.apply."+id+".error")));
            } else if (name.equals("review") && args.matches("[0-9a-f]{32} .*")) {
                String id=args.substring(0,32);
                p.sendSystemMessage(Component.literal("Multitool: "+error.getMessage())
                        .withStyle(s -> s.withInsertion("bge.review."+id+".error")));
            } else p.sendSystemMessage(Component.literal("Workshop: "+error.getMessage()));
            return 0;
        }
    }

    private void respond(String state,String text) {
        player.sendSystemMessage(Component.literal(text).withStyle(s -> s.withInsertion("bge.review."+receipt+"."+state)));
    }

    private void say(String text) { player.sendSystemMessage(Component.literal(text)); }
    private String read(String key) { return Platform.read(tool,prefix+key); }
    private void write(String key,String value) { Platform.write(tool,prefix+key,value); session.pending=null; }

    // A review never commits. Bind the on-screen confirmation to this exact request
    // so a delayed click cannot accept a newer plan, even after changing screens.
    private void execute(String action,String args) {
        if (action.equals("apply")) {
            if (!args.matches("[0-9a-f]{12} .+")) throw new IllegalArgumentException("Invalid save request");
            receipt=args.substring(0,12);
            execute("set",args.substring(13));
            player.sendSystemMessage(Component.literal("Saved").withStyle(s -> s.withInsertion("bge.apply."+receipt+".saved")));
            return;
        }
        if (action.equals("review")) {
            String[] parts=args.split(" ",3);
            if (parts.length<2 || !parts[0].matches("[0-9a-f]{32}") ||
                    !Set.of("preview","undo","redo","finish").contains(parts[1]))
                throw new IllegalArgumentException("Invalid review");
            receipt=parts[0];
            session.pending=null;
            if (parts.length==3) {
                if (!parts[1].equals("preview")) throw new IllegalArgumentException("Apply changes first");
                execute("set",parts[2]);
            }
            Workshop active=parts.length==3 ? new Workshop(player) : this;
            active.receipt=receipt;
            active.review(parts[1],null);
            return;
        }
        if (action.equals("accept")) {
            if (session.pending==null || args.isBlank() || !args.equals(session.pending.receipt()))
                throw new IllegalArgumentException("Preview again");
            action="confirm";
        }
        switch(action) {
            case "set","load" -> {
                if (action.equals("set") && args.isBlank()) throw new IllegalArgumentException("Provide one or more key=value options");
                String value=action.equals("set")?options.encode()+" "+args:read("preset"+WorkshopOptions.bounded(args,1,8));
                if (value.isEmpty()) throw new IllegalArgumentException("Empty preset");
                WorkshopOptions next=new WorkshopOptions(value);
                new Materials(next,player,tool);
                if(mode!=MultitoolMode.COPY_PASTE) next.geometry(ExtraConfig.PLAN_LIMIT.get());
                if(action.equals("load")) restoreTools("preset"+Integer.parseInt(args));
                write("settings",next.encode());
                if (receipt.isEmpty()) say(next.encode());
            }
            case "reset","show" -> say(options.encode()+" • anchor "+read("anchor")+" • undo "+session.undo.size()+" • redo "+session.redo.size());
            case "save" -> {
                String slot="preset"+WorkshopOptions.bounded(args,1,8);
                var modifiers=MultitoolState.getLiveModifiers(tool);
                StringJoiner values=new StringJoiner(",");
                for(int i=0;i<LiveModifiers.FIELDS;i++) values.add(Integer.toString(modifiers.value(i)));
                write(slot+"mods",values.toString());
                write(slot+"mode",GadgetNBT.getMode(tool).getId().toString());
                write(slot+"range",Integer.toString(GadgetNBT.getToolRange(tool)));
                write(slot+"mirrors",(MultitoolState.isLiveMirrorHorizontal(tool)?"1":"0")+(MultitoolState.isLiveMirrorVertical(tool)?"1":"0"));
                write(slot,options.encode());
                say("Saved "+mode+" preset "+args);
            }
            case "anchor" -> {
                BlockPos pos=args.isEmpty()?target():BlockPos.containing(player.getEyePosition().add(
                        player.getLookAngle().scale(WorkshopOptions.bounded(args,1,128))));
                if(!blueprint.available(pos)) throw new IllegalArgumentException("Anchor unavailable");
                write("anchor",dimension+";"+(mode==MultitoolMode.COPY_PASTE?"base:":"")+pos.getX()+","+pos.getY()+","+pos.getZ());
                say("Anchor "+pos);
            }
            case "clear" -> { write("anchor",""); say("Anchor cleared"); }
            case "confirm" -> {
                Preview pending=session.pending;
                if (pending!=null && pending.receipt().isEmpty()) show(List.of(),false);
                session.pending=null;
                if (pending==null || world.getGameTime()>pending.expiry() || !pending.settings().equals(options.encode())
                        || pending.offhand()!=player.getOffhandItem().getItem()) throw new IllegalArgumentException("Preview again");
                review(pending.action(),pending);
            }
            default -> review(action,null);
        }
    }

    private void restoreTools(String slot) {
        if (read(slot+"mods").isEmpty()) return;
        String encoded=read(slot+"mods");
        if (encoded.length()>100) throw new IllegalArgumentException("Invalid modifier preset");
        LiveModifiers modifiers=LiveModifiers.from(Arrays.stream(encoded.split(",")).mapToInt(Integer::parseInt).toArray());
        int range=WorkshopOptions.bounded(read(slot+"range"),1,com.nstut.buildinggadgetsextra.common.MultitoolRangePolicy.HARD_MAX_RANGE);
        String mirrors=read(slot+"mirrors");
        if (!mirrors.matches("[01]{2}")) throw new IllegalArgumentException("Invalid mirror preset");
        BuildersMultitool item=(BuildersMultitool)tool.getItem();
        GadgetModes.INSTANCE.getModesForGadget(item.target(tool)).stream()
                .filter(m->m.getId().toString().equals(read(slot+"mode"))).findFirst()
                .ifPresent(m->item.selectGadgetMode(tool,m.getId()));
        GadgetNBT.setToolRange(tool,Math.min(range,ExtraConfig.multitoolMaxRange()));
        MultitoolState.setLiveModifiers(tool,modifiers);
        if (MultitoolState.isLiveMirrorHorizontal(tool)!=(mirrors.charAt(0)=='1')) MultitoolState.toggleLiveMirror(tool,false);
        if (MultitoolState.isLiveMirrorVertical(tool)!=(mirrors.charAt(1)=='1')) MultitoolState.toggleLiveMirror(tool,true);
    }

    private static BlockPos target(net.minecraft.world.entity.player.Player player, ItemStack tool,
                                   MultitoolMode mode,WorkshopOptions settings) {
        var hit=VectorHelper.getLookingAt(player,tool);
        BlockPos anchor=GadgetNBT.getAnchorPos(tool);
        if(anchor.equals(GadgetNBT.nullPos)) {
            if(hit.getType()!=HitResult.Type.BLOCK) throw new IllegalArgumentException("Aim at a block or pin a target");
            anchor=hit.getBlockPos();
        }
        if(mode==MultitoolMode.COPY_PASTE) return anchor.above();
        if(mode==MultitoolMode.BUILD && !settings.get("shape","").isEmpty())
            return anchor.relative(GadgetNBT.getAnchorPos(tool).equals(GadgetNBT.nullPos) || GadgetNBT.getAnchorSide(tool)==null
                    ?hit.getDirection():GadgetNBT.getAnchorSide(tool));
        return anchor;
    }

    private BlockPos target() { return target(player,tool,mode,options); }

    private BlockPos origin(boolean finish) {
        String saved=read("anchor");
        BlockPos anchor;
        if (saved.isEmpty()) {
            if (finish) {
                var hit=VectorHelper.getLookingAt(player,tool);
                if (hit.getType()!=HitResult.Type.BLOCK) throw new IllegalArgumentException("Aim at the surface to finish");
                anchor=hit.getBlockPos();
            } else anchor=target();
        }
        else {
            anchor=pin(saved,dimension,tool);
        }
        BlockPos result=finish?align(anchor,options):placementOrigin(anchor,options,tool);
        if(!blueprint.available(result)) throw new IllegalArgumentException("Origin unavailable or outside reach");
        return result;
    }

    private static BlockPos pin(String saved,String dimension,ItemStack tool) {
        if (!saved.startsWith(dimension+";")) throw new IllegalArgumentException("Different dimension. Clear anchor.");
        String coordinates=saved.substring(dimension.length()+1);
        if (coordinates.startsWith("base:")) coordinates=coordinates.substring(5);
        else if (MultitoolState.getActiveMode(tool)==MultitoolMode.COPY_PASTE
                && !GadgetNBT.getRelativePaste(tool).equals(BlockPos.ZERO))
            // Old Pin hit included an unknown offset, while Air +5 did not. Never silently double it.
            throw new IllegalArgumentException("Pin the paste anchor again to use offsets");
        return Blueprint.block(WorkshopOptions.vector(coordinates,-30000000,30000000));
    }

    // Pins store the base point. Resolve the current paste vector once, for both ray hits and pins.
    static BlockPos placementOrigin(BlockPos anchor,WorkshopOptions options,ItemStack tool) {
        BlockPos aligned=align(anchor,options);
        return MultitoolState.getActiveMode(tool)==MultitoolMode.COPY_PASTE
                ?aligned.offset(GadgetNBT.getRelativePaste(tool)):aligned;
    }

    private static BlockPos align(BlockPos anchor,WorkshopOptions options) {
        int grid=options.number("grid",1,1,128);
        BlockPos base=options.number("relative",0,0,1)==1?anchor:BlockPos.ZERO;
        BlockPos shifted=anchor.offset(Blueprint.block(WorkshopOptions.vector(options.get("offset","0,0,0"),-128,128)));
        String locks=options.get("lock","");
        if (!locks.matches("[xyz]{0,3}")) throw new IllegalArgumentException("Lock x, y and/or z");
        return new BlockPos(locks.contains("x")?anchor.getX():Geometry.snap(shifted.getX(),base.getX(),grid),
                locks.contains("y")?anchor.getY():Geometry.snap(shifted.getY(),base.getY(),grid),
                locks.contains("z")?anchor.getZ():Geometry.snap(shifted.getZ(),base.getZ(),grid));
    }

    /** Geometry for the BG2 renderer. The server rechecks every cell on use. */
    public static List<Cell> sketch(net.minecraft.world.entity.player.Player player,ItemStack tool,String draft,List<com.direwolf20.buildinggadgets2.util.datatypes.StatePos> template) {
        var mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.CUT_PASTE) return List.of();
        var settings=new WorkshopOptions(configured(tool)+" "+draft);
        String saved=Platform.read(tool,"BGEWorkshop1_"+mode.serializedName()+"_anchor");
        BlockPos anchor;
        if (saved.isEmpty()) {
            anchor=target(player,tool,mode,settings);
        } else {
            anchor=pin(saved,player.level().dimension().toString(),tool);
        }
        BlockPos origin=placementOrigin(anchor,settings,tool);
        return Blueprint.sketch(player,tool,settings,origin,template);
    }

    private void review(String action,Preview pending) {
        if (ServerTickHandler.gadgetWorking(GadgetNBT.getUUID(tool))) throw new IllegalArgumentException("Wait for the previous job");
        boolean live=action.equals("place");
        boolean finish=action.equals("finish"),undo=action.equals("undo"),redo=action.equals("redo");
        if (pending==null) {
            if(session.lastPreview>=0 && world.getGameTime()-session.lastPreview<5) throw new IllegalArgumentException("Wait a moment");
            session.lastPreview=world.getGameTime();
            session.pending=null;
        }
        List<Change> changes;
        if (undo || redo) {
            var history=undo?session.undo:session.redo;
            if (history.isEmpty()) throw new IllegalArgumentException("Empty "+action+" history");
            changes=undo?history.peek().stream().map(Change::reverse).toList():history.peek();
            for(Change c:changes) if(!blueprint.available(c.pos()) || world.getBlockState(c.pos())!=c.before()
                    || !GadgetUtils.isValidBlockState(c.before(),world,c.pos())
                    || (!c.after().isAir() && !GadgetUtils.isValidBlockState(c.after(),world,c.pos())))
                throw new IllegalArgumentException("History conflict at "+c.pos());
        } else changes=blueprint.plan(origin(finish),finish);
        if (changes.size()>ExtraConfig.PLAN_LIMIT.get() || (finish && changes.size()>ExtraConfig.BULK_LIMIT.get()))
            throw new IllegalArgumentException("Reduce selection to fit server limit");
        if (pending!=null && (!Objects.equals(pending.paste(),PasteState.read(tool)) || !changes.equals(pending.changes()))) throw new IllegalArgumentException("Plan changed. Preview again.");
        boolean guarded=live && (mode==MultitoolMode.DESTRUCTION || changes.size()>ExtraConfig.CONFIRM_LIMIT.get());
        boolean reviewing=pending==null && (!live || guarded);
        if (reviewing) {
            blueprint.filtered.stream().limit(32).forEach(p->markers.add(new Cell(p,FILTERED)));
            blueprint.conflicts.stream().limit(32).filter(blueprint::available).forEach(p->markers.add(new Cell(p,CONFLICT)));
            if (receipt.isEmpty()) say(action+" • "+changes.size()+" affected • "+blueprint.filtered.size()+" filtered • "+blueprint.conflicts.size()+" conflicts");
        }
        String shortage=changes.isEmpty() || finish ? null : resources(changes,reviewing);
        if (reviewing && !live) show(changes,finish);
        if (changes.isEmpty()) throw new IllegalArgumentException("No targets. Check material, profile and mask.");
        if (shortage!=null) throw new IllegalArgumentException(shortage);
        if (reviewing) {
            session.pending=new Preview(PasteState.read(tool),action,changes,world.getGameTime()+400,player.getOffhandItem().getItem(),options.encode(),receipt);
            if (receipt.isEmpty()) say("Confirm within 20 seconds with /bge confirm");
            else respond("ready",changes.size()+" blocks  /  "+(finish?"Offhand tool":previewEnergy+" FE")
                    +"  /  "+blueprint.conflicts.size()+" conflicts");
            return;
        }
        if (finish) {
            say("Used offhand tool at "+Finishing.run(player,changes)+" positions");
            return;
        }
        Session owner=session;
        UUID id=submit(world,player,tool,changes);
        if (live) GadgetNBT.clearAnchorPos(tool);
        WorkshopQueue.track(id,changes,completed->record(owner,undo,redo,completed));
        if (!live) say("Queued "+action+" - "+changes.size()+" positions");
    }

    private static void record(Session owner,boolean undo,boolean redo,List<Change> completed) {
        Deque<List<Change>> from=undo?owner.undo:owner.redo;
        Deque<List<Change>> to=undo?owner.redo:owner.undo;
        if (undo || redo) {
            Set<BlockPos> done=new HashSet<>();
            for (Change c:completed) done.add(c.pos());
            List<Change> skipped=from.pop().stream().filter(c->!done.contains(c.pos())).toList();
            if (!skipped.isEmpty()) from.push(skipped);
        } else owner.redo.clear();
        to.push(undo?completed.stream().map(Change::reverse).toList():completed);
        int cells=0;
        for(var batch:to) cells+=batch.size();
        while(to.size()>ExtraConfig.HISTORY_DEPTH.get() || cells>65536) cells-=to.removeLast().size();
    }

    private String resources(List<Change> changes,boolean show) {
        WorkshopStock stock=player.isCreative()?null:new WorkshopStock(player);
        long energy=player.isCreative()?0:(long)BuildingUtils.getEnergyCost(tool)*changes.size();
        Map<Item,Integer> counts=new LinkedHashMap<>();
        Map<Item,Integer> availableCounts=new HashMap<>();
        Set<BlockPos> shortfall=new LinkedHashSet<>();
        for(Change c:changes) if(!c.after().isAir()) {
            List<ItemStack> cost=GadgetUtils.getDropsForBlockState(world,c.pos(),c.after(),player);
            if(!player.isCreative() && (cost.isEmpty() || cost.stream().anyMatch(ItemStack::isEmpty)))
                throw new IllegalArgumentException("Unsupported survival material at "+c.pos());
            for(ItemStack item:cost) {
                if (stock!=null) stock.require(item);
                Item type=item.getItem();
                int required=counts.merge(type,item.getCount(),Math::addExact);
                if (show && !player.isCreative() && shortfall.size()<32
                        && required>availableCounts.computeIfAbsent(type,player.getInventory()::countItem))
                    shortfall.add(c.pos());
            }
        }
        if (counts.size()>128) throw new IllegalArgumentException("At most 128 material types");
        if (show) {
            previewEnergy=energy;
            if (receipt.isEmpty()) say(energy+" FE • "+counts.size()+" material types");
            counts.forEach((item,count)->{
                int carried=player.getInventory().countItem(item);
                if (receipt.isEmpty() || !player.isCreative() && carried<count)
                    player.sendSystemMessage(Component.literal(count+" × ").append(new ItemStack(item).getHoverName())
                            .append(" ("+BuiltInRegistries.ITEM.getKey(item)+")")
                            .append(player.isCreative() || carried>=count?"":" (short "+(count-carried)+" in inventory)"));
            });
        }
        if (show && !receipt.isEmpty()) {
            var cost=Component.empty();
            int index=0;
            for (var entry:counts.entrySet()) {
                if (index==3) break;
                if (index++>0) cost.append("  /  ");
                cost.append(entry.getValue()+" x ").append(new ItemStack(entry.getKey()).getHoverName());
            }
            if (counts.size()>3) cost.append(" +"+(counts.size()-3)+" more");
            if (!blueprint.filtered.isEmpty()) cost.append("  /  "+blueprint.filtered.size()+" skipped");
            player.sendSystemMessage(cost.withStyle(s->s.withInsertion("bge.review."+receipt+".detail")));
        }
        if (stock==null) return null;
        var bound=GadgetNBT.getBoundPos(tool);
        int side=bound==null?-1:Platform.boundSide(tool);
        if(side < -1 || side>=Direction.values().length) throw new IllegalArgumentException("Invalid inventory binding");
        boolean stocked=stock.available(tool,side<0?null:Direction.values()[side]);
        if (show && !stocked) {
            shortfall.forEach(pos->markers.add(new Cell(pos,SHORT)));
            say("Red boxes mark inventory shortfalls before linked storage");
        }
        int stored=BuildingUtils.getEnergyStored(tool);
        if (energy>stored)
            return (stocked?"Insufficient charge":"Missing materials and insufficient charge")
                    +": need "+energy+" FE, have "+stored+" FE";
        return stocked?null:"Missing materials. Check the material list and linked storage.";
    }

    static UUID submit(ServerLevel world,net.minecraft.world.entity.player.Player player,
                       ItemStack tool,List<Change> changes) {
        // Absolute positions and zero origin keep both protection queries and the tick queue on the same cell.
        ArrayList<StatePos> states=new ArrayList<>();
        for(Change c:changes) states.add(new StatePos(c.after(),c.pos()));
        // A replacement paste (and its inverse) can mix occupied and empty cells.
        if(changes.stream().allMatch(c->c.after().isAir())) return BuildingUtils.removeTickHandler(world,player,
                changes.stream().map(Change::pos).toList(),!player.isCreative(),false,tool);
        if(changes.stream().allMatch(c->c.before().isAir())) return BuildingUtils.build(world,player,states,BlockPos.ZERO,tool,true);
        return BuildingUtils.exchange(world,player,states,BlockPos.ZERO,tool,true,
                MultitoolState.getActiveMode(tool)!=MultitoolMode.COPY_PASTE);
    }
}
