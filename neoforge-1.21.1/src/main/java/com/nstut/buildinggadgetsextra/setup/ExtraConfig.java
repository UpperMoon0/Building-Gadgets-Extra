package com.nstut.buildinggadgetsextra.setup;

import com.nstut.buildinggadgetsextra.common.MultitoolRangePolicy;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ExtraConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> WORKSHOP_DEFAULTS, FAMILIES;
    public static final ModConfigSpec.IntValue MAX_COPY_VOLUME, MAX_CUT_VOLUME, NATIVE_RANGE, PLAN_LIMIT, CONFIRM_LIMIT, HISTORY_DEPTH, BULK_LIMIT;
    public static final ModConfigSpec.IntValue MULTITOOL_MAX_RANGE;
    public static final ModConfigSpec.DoubleValue MULTITOOL_RANGE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue DEBUG_INSTRUMENTATION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        WORKSHOP_DEFAULTS = builder.comment("Space-separated starting options for new or reset workshop profiles. Empty uses built-in defaults.")
                .define("workshopDefaults", "", value -> value instanceof String s && s.length() <= 1024);
        FAMILIES = builder.comment("Explicit base/variant mappings, e.g. pack:marble/stairs=pack:marble_stairs. Separate with commas.")
                .define("blockFamilies", "", value -> value instanceof String s && s.length() <= 8192);
        MAX_COPY_VOLUME = builder
                .comment("Maximum Copy/Paste selection and native structure import volume, including air. Applies to native BG2 gadgets and the Builder's Multitool.")
                .comment("Forge 1.16.5 world copying uses Building Gadgets' own Max Copy Dimensions setting. Cut/Paste follows this unless maxCutVolume is positive.")
                .comment("Dense templates can exhaust memory well below the integer limit. Existing byte budgets still apply.")
                .defineInRange("maxCopyVolume", (int) ExtraConstants.MAX_STRUCTURE_BLOCKS, 1, ExtraConstants.HARD_MAX_COPY_VOLUME);
        MAX_CUT_VOLUME = builder.comment("Cut selection cap. Zero inherits maxCopyVolume. Lower this for busy servers.")
                .defineInRange("maxCutVolume", 0, 0, ExtraConstants.HARD_MAX_COPY_VOLUME);
        NATIVE_RANGE = builder.comment("Build and Exchange slider and key cycle for ordinary BG2 tools.")
                .defineInRange("nativeMaxRange", 15, 1, 64);
        PLAN_LIMIT = builder.comment("Maximum positions per workshop action. Zero disables the workshop.")
                .defineInRange("workshopLimit", 4096, 0, 65536);
        CONFIRM_LIMIT = builder.comment("Require confirmation above this many planned blocks. Zero confirms every plan. Remove always requires confirmation.")
                .defineInRange("workshopConfirmAbove",1024,0,65536);
        HISTORY_DEPTH = builder.comment("Undo entries per workshop profile.")
                .defineInRange("historyDepth", 10, 0, 32);
        BULK_LIMIT = builder.comment("Maximum finishing actions per batch. Zero disables finishing.")
                .defineInRange("bulkLimit", 64, 0, 256);
        MULTITOOL_MAX_RANGE = builder
                .comment("Maximum Build/Exchange range for the Builder's Multitool. Native tools use nativeMaxRange.")
                .comment("0 follows multitoolRangeMultiplier. Values 1-4096 override Build/Exchange. Large planes can exhaust memory.")
                .defineInRange("multitoolMaxRange", MultitoolRangePolicy.DEFAULT_MAX_RANGE, 0, MultitoolRangePolicy.HARD_MAX_RANGE);
        MULTITOOL_RANGE_MULTIPLIER = builder
                .comment("Multitool range multiplier for targeting (all profiles), Build To Me, Build/Exchange and destruction dimensions. Template size and transfer limits are separate.")
                .defineInRange("multitoolRangeMultiplier", MultitoolRangePolicy.DEFAULT_RANGE_MULTIPLIER, 1.0, 4.0);
        DEBUG_INSTRUMENTATION = builder
                .comment("Emit detailed, rate-limited Builder's Multitool diagnostic instrumentation. Disabled by default.")
                .define("debugInstrumentation", false);
        SPEC = builder.build();
    }

    private ExtraConfig() {}

    public static int maxCopyVolume() {
        return Math.max(1, Math.min(ExtraConstants.HARD_MAX_COPY_VOLUME, MAX_COPY_VOLUME.get()));
    }

    public static int maxCutVolume() {
        int cut = MAX_CUT_VOLUME.get();
        return cut == 0 ? maxCopyVolume() : cut;
    }

    public static int multitoolMaxRange() {
        int override = MULTITOOL_MAX_RANGE.get();
        int nativeRange = 15;
        return MultitoolRangePolicy.clamp(override > 0 ? override
                : MultitoolRangePolicy.scaledLimit(nativeRange, MULTITOOL_RANGE_MULTIPLIER.get()),
                MultitoolRangePolicy.HARD_MAX_RANGE);
    }

    public static double multitoolReach(double nativeReach) {
        return MultitoolRangePolicy.scaledReach(nativeReach, MULTITOOL_RANGE_MULTIPLIER.get());
    }

    public static int multitoolDestructionSide() {
        return MultitoolRangePolicy.scaledLimit(16,
                MULTITOOL_RANGE_MULTIPLIER.get());
    }

    public static int multitoolDestructionSpan() {
        return MultitoolRangePolicy.scaledLimit(32, MULTITOOL_RANGE_MULTIPLIER.get());
    }

    public static boolean debugInstrumentation() {
        return DEBUG_INSTRUMENTATION.get();
    }
}
