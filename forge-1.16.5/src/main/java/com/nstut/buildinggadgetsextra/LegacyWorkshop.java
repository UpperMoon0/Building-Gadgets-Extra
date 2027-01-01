package com.nstut.buildinggadgetsextra;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.StructureUploadPolicy;
import com.nstut.buildinggadgetsextra.structure.NativeStructureBridge;
import com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import net.minecraft.command.Commands;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class LegacyWorkshop {
    public static String key(ItemStack stack) {
        return "BGEWorkshop1_"+MultitoolState.getActiveMode(stack).serializedName()+"_";
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bge").then(
            Commands.literal("uploads").executes(context -> {
                net.minecraft.entity.player.ServerPlayerEntity player = context.getSource().getPlayerOrException();
                player.displayClientMessage(new StringTextComponent(StructureUploadPolicy.current().status(
                        player.getUUID(), NativeStructureBridge.isUploadOperator(player))), false);
                return 1;
            }).then(Commands.literal("reload").requires(source -> source.hasPermission(2)).executes(context -> {
                String result = StructureUploadPolicy.reload();
                if (!StructureUploadPolicy.current().loaded()) throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                        new StringTextComponent(result)).create();
                context.getSource().sendSuccess(new StringTextComponent(result), false);
                return 1;
            })).then(Commands.literal("check").requires(source -> source.hasPermission(2))
                    .then(Commands.argument("player", net.minecraft.command.arguments.EntityArgument.player()).executes(context -> {
                        net.minecraft.entity.player.ServerPlayerEntity target =
                                net.minecraft.command.arguments.EntityArgument.getPlayer(context, "player");
                        context.getSource().sendSuccess(new StringTextComponent(target.getScoreboardName() + " " +
                                StructureUploadPolicy.current().status(target.getUUID(), NativeStructureBridge.isUploadOperator(target))), false);
                        return 1;
                    })))).then(
            Commands.argument("settings",StringArgumentType.greedyString()).executes(context->{
                net.minecraft.entity.player.ServerPlayerEntity player=context.getSource().getPlayerOrException();
                ItemStack stack=player.getMainHandItem();
                if (!(stack.getItem() instanceof BuildersMultitool)) return 0;
                MultitoolMode mode=MultitoolState.getActiveMode(stack);
                if (mode!=MultitoolMode.BUILD && mode!=MultitoolMode.EXCHANGING) return 0;
                String args=StringArgumentType.getString(context,"settings");
                String receipt=args.matches("apply [0-9a-f]{12} .+")?args.substring(6,18):"";
                if(!receipt.isEmpty()) args="set "+args.substring(19);
                String key=key(stack);
                String previous=stack.getOrCreateTag().getString(key);
                try {
                    if(args.equals("reset")) stack.getOrCreateTag().remove(key);
                    else if(args.startsWith("save ")) {
                        int slot=WorkshopOptions.bounded(args.substring(5),1,8);
                        stack.getOrCreateTag().putString(key+slot,previous);
                    } else if(!args.equals("show")) {
                        String text;
                        if (args.startsWith("load ")) {
                            text=stack.getOrCreateTag().getString(key+WorkshopOptions.bounded(args.substring(5),1,8));
                            if(text.isEmpty()) throw new IllegalArgumentException("Preset empty");
                        } else {
                            if (!args.startsWith("set ")) throw new IllegalArgumentException("Use set, save, load, show or reset");
                            text=previous+" "+args.substring(4);
                        }
                        WorkshopOptions options=new WorkshopOptions(text);
                        options.requireLegacyOptions();
                        options.geometry(ExtraConfig.PLAN_LIMIT.get());
                        stack.getOrCreateTag().putString(key,options.encode());
                    }
                    if(!receipt.isEmpty()) player.displayClientMessage(new StringTextComponent("Saved").withStyle(s->s.withInsertion("bge.apply."+receipt+".saved")),false);
                    else player.displayClientMessage(new StringTextComponent("Workshop "+stack.getOrCreateTag().getString(key)),false);
                    return 1;
                } catch (IllegalArgumentException | ArithmeticException error) {
                    if(!receipt.isEmpty()) player.displayClientMessage(new StringTextComponent("Save failed: "+error.getMessage()).withStyle(s->s.withInsertion("bge.apply."+receipt+".error")),false);
                    else
                    player.displayClientMessage(new StringTextComponent(error.getMessage()),false);
                    return 0;
                }
            })));
    }
}
