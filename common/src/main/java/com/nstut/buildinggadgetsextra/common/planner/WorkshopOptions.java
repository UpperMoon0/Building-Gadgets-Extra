package com.nstut.buildinggadgetsextra.common.planner;

import java.util.*;

/** Versioned, bounded settings. No item data, ownership, world or energy fields are serialized. */
public final class WorkshopOptions {
    private static final Set<String> KEYS = new HashSet<>(Arrays.asList(
        "shape","size","axis","shell","points","palette","seed","mask","source","grid","lock",
        "offset","origin","trim","crop","remap","variant","properties","connected","repeat","step","relative","turn","export"));
    private final Map<String,String> values = new TreeMap<>();

    public WorkshopOptions(String input) {
        if (input.length()>2048) throw new IllegalArgumentException("Settings too long");
        for (String token : input.trim().split(" +")) {
            if (token.isEmpty() || token.equals("v1")) continue;
            String[] kv=token.split("=",2);
            if (kv.length!=2 || !KEYS.contains(kv[0]) || kv[1].length()>512 || kv[1].isEmpty())
                throw new IllegalArgumentException("Unknown or malformed option: "+token);
            if ("-".equals(kv[1])) values.remove(kv[0]);
            else values.put(kv[0],kv[1]);
        }
        // Reject invalid defaults and presets before writing them to the stack.
        number("grid",1,1,128);
        number("turn",0,0,3);
        number("repeat",1,1,32);
        for (String key:Arrays.asList("connected","relative","trim","export")) number(key,0,0,1);
        for (String key:Arrays.asList("step","offset"))
            if (values.containsKey(key)) vector(values.get(key),-128,128);
        if (!get("lock","").matches("[xyz]{0,3}")) throw new IllegalArgumentException("Lock x, y and/or z");
        String pivot=get("origin","min");
        if (!pivot.equals("min")) vector(pivot,-1024,1024);
        if (values.containsKey("crop")) {
            String[] faces=values.get("crop").split(";",-1);
            if (faces.length!=2) throw new IllegalArgumentException("Expected crop=lowX,lowY,lowZ;highX,highY,highZ");
            for (String face:faces) vector(face,0,1024);
        }
        if (encode().length()>2048) throw new IllegalArgumentException("Encoded settings too long");
    }

    public void requireLegacyOptions() {
        for (String key:values.keySet()) {
            if (!Arrays.asList("shape","size","axis","shell","points","offset","grid").contains(key))
                throw new IllegalArgumentException(key+" requires Building Gadgets 2");
        }
    }

    public String get(String key,String fallback) { return values.getOrDefault(key,fallback); }
    public int number(String key,int fallback,int min,int max) {
        return bounded(get(key,String.valueOf(fallback)),min,max);
    }
    public static int bounded(String s,int min,int max) {
        int v=Integer.parseInt(s);
        if (v<min || v>max) throw new IllegalArgumentException("Expected "+min+".."+max);
        return v;
    }
    public static PlanPos vector(String s,int min,int max) {
        String[] parts=s.split(",",-1);
        if(parts.length!=3) throw new IllegalArgumentException("Expected x,y,z");
        return new PlanPos(bounded(parts[0],min,max),bounded(parts[1],min,max),bounded(parts[2],min,max));
    }
    public List<PlanPos> geometry(int limit) {
        PlanPos size=vector(get("size","1,1,1"),1,128);
        List<PlanPos> points=new ArrayList<>();
        if(values.containsKey("points")) for(String point:values.get("points").split(";"))
            points.add(vector(point,-128,128));
        return Geometry.generate(Geometry.Shape.valueOf(get("shape","line").toUpperCase(Locale.ROOT)),
            size.x(),size.y(),size.z(),number("shell",0,0,64),
            MirrorAxis.valueOf(get("axis","y").toUpperCase(Locale.ROOT)),points,limit);
    }
    public String encode() {
        StringBuilder out=new StringBuilder("v1");
        values.forEach((k,v)->out.append(' ').append(k).append('=').append(v));
        return out.toString();
    }

    public static final class Palette<T> {
        private final List<T> states=new ArrayList<>();
        private final int[] ends=new int[16];
        private int sum;
        public void add(T state,int weight) {
            if(weight<1 || weight>10000 || states.size()==16) throw new IllegalArgumentException("Up to 16 weights of 1..10000");
            ends[states.size()]=sum+=weight;
            states.add(state);
        }
        public T at(long seed,int x,int y,int z,T fallback) {
            if(sum==0) return fallback;
            long v=seed ^ x*0x9e3779b97f4a7c15L ^ y*0xbf58476d1ce4e5b9L ^ z*0x94d049bb133111ebL;
            v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;
            v=(v^(v>>>27))*0x94d049bb133111ebL;
            int pick=(int)Math.floorMod(v^(v>>>31),(long)sum);
            for(int i=0;i<states.size();i++) if(pick<ends[i]) return states.get(i);
            throw new AssertionError();
        }
    }
}
