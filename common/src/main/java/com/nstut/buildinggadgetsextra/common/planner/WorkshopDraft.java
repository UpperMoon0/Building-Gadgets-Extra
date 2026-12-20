package com.nstut.buildinggadgetsextra.common.planner;

import java.util.LinkedHashMap;
import java.util.Map;

/** Merge quick controls with typed options without discarding other edits or explicit removals. */
public final class WorkshopDraft {
    public static final int MAX_LENGTH = 230;

    private WorkshopDraft() {}

    private static Map<String,String> parse(String text) {
        Map<String,String> options = new LinkedHashMap<>();
        for (String part : text.trim().split(" +")) {
            if (part.isEmpty() || part.equals("v1")) continue;
            int at = part.indexOf('=');
            if (at <= 0 || at == part.length()-1) throw new IllegalArgumentException("Finish the option first");
            options.put(part.substring(0,at),part.substring(at+1));
        }
        return options;
    }

    public static String merge(String draft, String patch) {
        Map<String,String> options = parse(draft);
        options.putAll(parse(patch));
        StringBuilder next = new StringBuilder();
        options.forEach((key,value) -> {
            if (next.length()>0) next.append(' ');
            next.append(key).append('=').append(value);
        });
        if (next.length()>MAX_LENGTH) throw new IllegalArgumentException("Apply this group first");
        return next.toString();
    }

    public static String option(String draft, String key, String fallback) {
        try {
            return parse(draft).getOrDefault(key,fallback);
        } catch (IllegalArgumentException incomplete) {
            return fallback;
        }
    }

    public static String shape(Geometry.Shape shape, String draft) {
        return shape(shape,draft,"");
    }

    public static String shape(Geometry.Shape shape, String draft, String savedSize) {
        boolean curve = shape==Geometry.Shape.PATH || shape==Geometry.Shape.BEZIER;
        String name=shape.name().toLowerCase(java.util.Locale.ROOT);
        String points=curve ? "0,0,0;3,6,0;6,0,0" : "-";
        String patch="shape="+name+" points="+points;
        if (curve) patch+=" size=1,1,1";
        else if (option(draft,"size",savedSize).isEmpty()) patch+=" size="+(shape==Geometry.Shape.LINE ? "5,1,1" : "5,3,5");
        return merge(draft,patch);
    }
}
