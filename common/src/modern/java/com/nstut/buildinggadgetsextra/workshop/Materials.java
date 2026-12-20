package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.*;
import java.util.function.Predicate;

final class Materials {
    private final WorkshopOptions.Palette<BlockState> palette = new WorkshopOptions.Palette<>();
    private final Map<Block,Block> remaps = new HashMap<>();
    private final int seed;
    private final String properties, variant;
    private final Predicate<BlockState> destination, source;
    private final BlockState selected;
    private final Block offhand;

    Materials(WorkshopOptions options, ServerPlayer player, ItemStack stack) {
        selected = GadgetNBT.getGadgetBlockState(stack);
        offhand = Block.byItem(player.getOffhandItem().getItem());
        seed = options.number("seed",0,Integer.MIN_VALUE,Integer.MAX_VALUE);
        properties = options.get("properties","");
        variant = options.get("variant","");
        destination = mask(options.get("mask","any"));
        source = mask(options.get("source","any"));
        String entries = options.get("palette","");
        if (!entries.isEmpty()) for (String entry : entries.split(",",-1)) {
            String[] parts = entry.split("\\*",-1);
            if (parts.length>2) throw new IllegalArgumentException("Expected block*weight");
            palette.add(Platform.block(parts[0]).defaultBlockState(),parts.length==1?1:Integer.parseInt(parts[1]));
        }
        String rules = options.get("remap","");
        if (!rules.isEmpty()) for (String rule : rules.split(",",-1)) {
            String[] pair = rule.split(">",-1);
            if (pair.length!=2 || remaps.size()>=16) throw new IllegalArgumentException("Expected up to 16 from>to pairs");
            remaps.put(Platform.block(pair[0]),Platform.block(pair[1]));
        }
    }

    boolean accepts(BlockState from,BlockState to) {
        return source.test(from) && destination.test(to);
    }

    private Predicate<BlockState> mask(String expression) {
        Predicate<BlockState> any = s -> false;
        int leaves=0;
        for (String group:expression.split("\\|",-1)) {
            Predicate<BlockState> all = s -> true;
            for (String term:group.split("&",-1)) {
                if (++leaves>16) throw new IllegalArgumentException("At most 16 mask terms");
                boolean invert=term.startsWith("!");
                Predicate<BlockState> predicate=atom(invert?term.substring(1):term);
                all=all.and(invert?predicate.negate():predicate);
            }
            any=any.or(all);
        }
        return any;
    }

    private Predicate<BlockState> atom(String token) {
        return switch(token) {
            case "any" -> s -> true;
            case "air" -> BlockState::isAir;
            case "replaceable" -> BlockState::canBeReplaced;
            case "solid" -> s -> !s.isAir();
            case "selected" -> s -> s.is(selected.getBlock());
            case "exact" -> selected::equals;
            case "offhand" -> s -> s.is(offhand);
            default -> {
                if (token.startsWith("#")) {
                    var tag=Platform.tag(token.substring(1));
                    yield s -> s.is(tag);
                }
                if (token.contains(":") && token.startsWith("state:")) {
                    String[] kv=token.substring(6).split("=",-1);
                    if (kv.length!=2) throw new IllegalArgumentException("Expected state:name=value");
                    yield s -> s.getProperties().stream().anyMatch(k -> k.getName().equals(kv[0])
                            && s.getValue(k).toString().equals(kv[1]));
                }
                Block block = Platform.block(token);
                yield s -> s.is(block);
            }
        };
    }

    private static final Set<String> SAFE = Set.of("axis","facing","half","shape","type","waterlogged",
            "north","south","east","west","up","rotation");
    private static final Map<String,String> FAMILIES = Map.ofEntries(
        Map.entry("oak_planks","oak"),Map.entry("spruce_planks","spruce"),Map.entry("birch_planks","birch"),
        Map.entry("jungle_planks","jungle"),Map.entry("acacia_planks","acacia"),Map.entry("dark_oak_planks","dark_oak"),
        Map.entry("cherry_planks","cherry"),Map.entry("mangrove_planks","mangrove"),Map.entry("bamboo_planks","bamboo"),
        Map.entry("warped_planks","warped"),Map.entry("crimson_planks","crimson"),Map.entry("stone","stone"),
        Map.entry("stone_bricks","stone_brick"),Map.entry("cobblestone","cobblestone"),Map.entry("bricks","brick"),
        Map.entry("sandstone","sandstone"),Map.entry("deepslate_bricks","deepslate_brick"));

    private Block family(Block block) {
        if (variant.isEmpty()) return block;
        if (!Set.of("stairs","slab","wall","fence","fence_gate","button","pressure_plate").contains(variant))
            throw new IllegalArgumentException("Unknown variant");
        var key=BuiltInRegistries.BLOCK.getKey(block);
        String prefix=key+"/"+variant+"=";
        for (String entry:com.nstut.buildinggadgetsextra.setup.ExtraConfig.FAMILIES.get().split(",")) {
            if (entry.trim().startsWith(prefix)) return Platform.block(entry.trim().substring(prefix.length()));
        }
        String base=key.getNamespace().equals("minecraft")?FAMILIES.get(key.getPath()):null;
        if (base==null) throw new IllegalArgumentException("No known family for "+key+"; use an explicit remap");
        return Platform.block("minecraft:"+base+"_"+variant);
    }

    private final Map<Block,Block> variants=new HashMap<>();

    BlockState resolve(BlockState input,BlockPos pos) {
        BlockState state=palette.at(seed,pos.getX(),pos.getY(),pos.getZ(),input);
        if (state.isAir()) return state;
        Block target=variants.computeIfAbsent(remaps.getOrDefault(state.getBlock(),state.getBlock()),this::family);
        if (target!=state.getBlock()) {
            BlockState next=target.defaultBlockState();
            for (Property<?> property:state.getProperties())
                if (SAFE.contains(property.getName()) && next.hasProperty(property))
                    next=transfer(state,next,property);
            state=next;
        }
        if (!properties.isEmpty()) for(String part:properties.split(",")) {
            String[] kv=part.split(":",-1);
            if (kv.length!=2 || !Set.of("axis","facing","half","type").contains(kv[0]) || kv[1].equals("double"))
                throw new IllegalArgumentException("Expected axis/facing/half/type:value");
            Property<?> property=target.getStateDefinition().getProperty(kv[0]);
            if (property==null) throw new IllegalArgumentException("Missing property "+kv[0]);
            state=apply(state,property,kv[1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState transfer(BlockState old,BlockState next,Property<T> key) {
        return next.setValue(key,old.getValue(key));
    }
    private static <T extends Comparable<T>> BlockState apply(BlockState state,Property<T> key,String value) {
        return state.setValue(key,key.getValue(value).orElseThrow(() -> new IllegalArgumentException("Invalid "+key.getName())));
    }
}
