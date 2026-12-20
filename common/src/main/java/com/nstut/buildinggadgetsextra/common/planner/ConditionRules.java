package com.nstut.buildinggadgetsextra.common.planner;

import java.util.*;

/** Editable disjunction of conjunctions. A row owns the connector BEFORE it. */
public final class ConditionRules {
    private final List<String> rows=new ArrayList<>();
    private final List<Boolean> alternative=new ArrayList<>();

    public ConditionRules(String expression) {
        if (expression.isEmpty() || expression.equals("-")) return;
        int start=0;
        for (String term:expression.split("[&|]",-1)) {
            add(term,start>0 && expression.charAt(start-1)=='|');
            start+=term.length()+1;
        }
    }

    public int size() { return rows.size(); }
    public boolean excluded(int i) { return rows.get(i).startsWith("!"); }
    public String token(int i) { return rows.get(i).substring(excluded(i)?1:0); }
    public boolean alternative(int i) { return alternative.get(i); }
    public boolean mixed() { return alternative.contains(true) && alternative.subList(1,size()).contains(false); }
    public boolean any() { return size()>1 && !alternative.subList(1,size()).contains(false); }

    public static boolean id(String value) {
        return value.matches("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");
    }
    private static void check(String term) {
        String atom=term.startsWith("!")?term.substring(1):term;
        if (atom.startsWith("state:") ? !atom.matches("state:[a-z0-9_]+=[a-z0-9_.-]+")
                : !id(atom.startsWith("#")?atom.substring(1):atom))
            throw new IllegalArgumentException("Invalid block, tag or state");
    }
    public void add(String term,boolean or) {
        check(term);
        if (size()>=16) throw new IllegalArgumentException("Maximum 16 conditions");
        alternative.add(size()!=0 && or);
        rows.add(term);
    }
    public void replace(int i,String atom) {
        if (atom.startsWith("!")) throw new IllegalArgumentException("Use Exclude");
        check(atom);
        rows.set(i,(excluded(i)?"!":"")+atom);
    }
    public void invert(int i) { rows.set(i,(excluded(i)?"":"!")+token(i)); }
    public void remove(int i) {
        boolean startsGroup=alternative.remove(i);
        rows.remove(i);
        if (i<size() && (i==0 || startsGroup)) alternative.set(i,i!=0);
    }
    public void join(boolean or) {
        for (int i=1;i<size();i++) alternative.set(i,or);
    }
    public void toggleJoin(int i) {
        if (i>0) alternative.set(i,!alternative.get(i));
    }
    public String encode() {
        if (rows.isEmpty()) return "-";
        StringBuilder out=new StringBuilder();
        for (int i=0;i<size();i++) {
            if (i>0) out.append(alternative(i)?'|':'&');
            out.append(rows.get(i));
        }
        return out.toString();
    }

    /** Warn only about contradictions that do not depend on the world or tag contents. */
    public String warning() {
        Set<String> seen=new HashSet<>();
        Map<String,String> states=new HashMap<>();
        for (int i=0;i<size();i++) {
            if (alternative(i)) { seen.clear(); states.clear(); }
            String t=token(i);
            boolean negative=excluded(i);
            if ("solid".equals(t)) { t="air"; negative=!negative; }
            if (seen.contains((negative?"":"!")+t) || (negative && "any".equals(t)))
                return "Conflict at condition "+(i+1);
            seen.add((negative?"!":"")+t);
            if (seen.contains("exact") && seen.contains("!selected")) return "Exact needs selected";
            if (!negative && t.startsWith("state:")) {
                String key=t.substring(6,t.indexOf('='));
                String prev=states.put(key,t);
                if (prev!=null && !prev.equals(t)) return "Conflicting "+key+" values";
            }
        }
        return "";
    }
}
