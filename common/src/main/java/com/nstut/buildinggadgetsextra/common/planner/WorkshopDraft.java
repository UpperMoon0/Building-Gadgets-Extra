package com.nstut.buildinggadgetsextra.common.planner;

import java.util.LinkedHashMap;
import java.util.Map;

/** Merge quick controls with typed options without discarding other edits or explicit removals. */
public final class WorkshopDraft {
    public static final int MAX_LENGTH = 230;

    public static final java.util.List<String> VARIANTS=java.util.Collections.unmodifiableList(
            java.util.Arrays.asList("stairs","slab","wall","fence","fence_gate","button","pressure_plate"));

    /** Check structure without generating geometry or resolving a server's block registry. */
    public static String checked(String saved,String pending,boolean legacy) {
        String text=merge("",pending);
        WorkshopOptions o=new WorkshopOptions(saved+" "+text);
        if (legacy) o.requireLegacyOptions();
        WorkshopOptions.vector(o.get("size","1,1,1"),1,128);
        o.number("shell",0,0,64);
        o.number("seed",0,Integer.MIN_VALUE,Integer.MAX_VALUE);
        if (!o.get("axis","y").matches("[xyz]")) throw new IllegalArgumentException("Use axis=x, y or z");
        Geometry.Shape shape=Geometry.Shape.valueOf(o.get("shape","line").toUpperCase(java.util.Locale.ROOT));
        String points=o.get("points","");
        int count=points.isEmpty()?0:points.split(";",-1).length;
        if (count>16 || (shape==Geometry.Shape.BEZIER && (count<3 || count>4))
                || (shape==Geometry.Shape.PATH && count<2) || count==1)
            throw new IllegalArgumentException("Check control point count");
        if (count>0) for (String point:points.split(";",-1)) WorkshopOptions.vector(point,-128,128);
        for (String key:new String[]{"source","mask"}) new ConditionRules(o.get(key,""));
        if (!VARIANTS.contains(o.get("variant","stairs"))) throw new IllegalArgumentException("Unknown variant");
        for (String key:new String[]{"palette","remap","properties"}) {
            String value=o.get(key,"");
            if (value.isEmpty()) continue;
            String[] entries=value.split(",",-1);
            if (entries.length>16) throw new IllegalArgumentException("Too many "+key+" entries");
            for (String entry:entries) {
                if (key.equals("properties")) {
                    if (!entry.matches("(axis|facing|half|type):[a-z0-9_]+") || entry.endsWith(":double"))
                        throw new IllegalArgumentException("Check state properties");
                } else if (key.equals("remap")) {
                    String[] pair=entry.split(">",-1);
                    if (pair.length!=2 || !ConditionRules.id(pair[0]) || !ConditionRules.id(pair[1]))
                        throw new IllegalArgumentException("Use remap=from>to");
                } else {
                    String[] pair=entry.split("[*]",-1);
                    if (pair.length>2 || !ConditionRules.id(pair[0])) throw new IllegalArgumentException("Use block*weight");
                    if (pair.length==2) WorkshopOptions.bounded(pair[1],1,10000);
                }
            }
        }
        return text;
    }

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

    /** Shorten generated edits without changing namespaced mod IDs or built-in mask predicates. */
    public static String compactEdit(String patch) {
        int eq=patch.indexOf('=');
        if (eq<1 || patch.indexOf(' ')>=0) return patch;
        String key=patch.substring(0,eq), value=patch.substring(eq+1);
        if (key.equals("palette") || key.equals("remap")) {
            value=value.replaceAll("(^|[,>])minecraft:","$1");
            if (key.equals("palette")) value=value.replaceAll("[*]1(?=,|$)","");
        } else if (key.equals("mask") || key.equals("source")) {
            value=value.replaceAll("(^|[&|])(!?#?)minecraft:(?!(?:any|air|replaceable|solid|selected|exact|offhand)(?:[&|]|$))","$1$2");
        }
        return key+"="+value;
    }

    public static String merge(String draft, String patch) {
        Map<String,String> options = parse(draft);
        options.putAll(parse(patch));
        StringBuilder next = new StringBuilder();
        options.forEach((key,value) -> {
            if (key.length()+1+value.length()>MAX_LENGTH)
                throw new IllegalArgumentException("Shorten "+key+" to "+MAX_LENGTH+" characters including its name.");
            if (next.length()>0) next.append(' ');
            next.append(key).append('=').append(value);
        });
        if (next.length()>MAX_LENGTH) throw new IllegalArgumentException("Too many changes at once. Wait for autosave.");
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
