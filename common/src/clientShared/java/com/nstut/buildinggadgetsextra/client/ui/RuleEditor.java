package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.planner.ConditionRules;
import com.nstut.openui.api.*;
import com.nstut.openui.state.*;
import java.util.*;
import java.util.function.Consumer;

import static com.nstut.buildinggadgetsextra.client.ui.WorkshopView.*;

/** The editor changes only the pending mask or source option. */
final class RuleEditor {
    private final WorkshopView view;
    private boolean any,source;
    private final Signal<String> name=Signals.of(""),value=Signals.of("");
    private static final String[][] CHOICES={
        {"Block properties","air","Air","air"},{"","solid","Non-air","cube"},
        {"","replaceable","Replaceable","swap"},{"","any","Any block","grid"},
        {"Material","selected","Selected block","target"},{"","exact","Exact state","lock"},
        {"","offhand","Offhand block","tools"},{"Block tags","#logs","Logs","tag"}};

    RuleEditor(WorkshopView view) { this.view=view; }
    private String key() { return source?"source":"mask"; }
    private void save(ConditionRules rules) {
        if (view.edit(key()+"="+rules.encode())) {
            view.dismissPicker();
            view.redraw();
        }
    }
    private ButtonWidget condition(String token,Runnable change) {
        String tip="Change this condition / "+token;
        for (String[] c:CHOICES)
            if (c[1].equals(token)) return action(c[3],c[2],tip,change);
        if (token.startsWith("state:"))
            return action("limits",token.substring(6).replace("="," is "),tip,change);
        ButtonWidget block=view.blockButton(token,change);
        block.tooltip(tip);
        return block;
    }
    private void choose(ConditionRules rules,int index) {
        name.set(""); value.set("");
        view.pick("Choose condition",true,(list,term)->{
            Consumer<String> accept=token->{
                try {
                    ConditionRules edited=new ConditionRules(rules.encode());
                    if (index<0) edited.add(token,any); else edited.replace(index,token);
                    save(edited);
                } catch (IllegalArgumentException e) { view.status(e.getMessage()); }
            };
            String section="",shown="";
            for (String[] c:CHOICES) {
                if (!c[0].isEmpty()) section=c[0];
                if (!(section+" "+c[1]+" "+c[2]).toLowerCase(Locale.ROOT).contains(term)) continue;
                if (!shown.equals(section)) { list.child(heading(section)); shown=section; }
                list.child(action(c[3],c[2],"Match "+c[2],()->accept.accept(c[1])));
            }
            if (term.isEmpty() || "custom state properties".contains(term)) {
                list.child(heading("Custom state"));
                list.child(Ui.row(input(name,48,"Property").flex(),input(value,48,"Value").flex()).gap(4));
                list.child(action("limits","Use state","Example: half and top",
                        ()->accept.accept("state:"+name.get().trim()+"="+value.get().trim())));
            }
            view.registryChoices(list,term,true,accept);
        });
    }

    void build(VStack body,boolean template) {
        if (template) body.child(equal(
                choice("Destination","Blocks in the world",!source,()->{source=false;view.redraw();}),
                choice("Source","Original template blocks",source,()->{source=true;view.redraw();})));
        ConditionRules rules;
        try { rules=new ConditionRules(view.option(key(),"")); }
        catch (IllegalArgumentException bad) {
            body.child(heading("Use Raw configuration to edit"));
            body.child(button("Clear all","Remove this rule",22,()->save(new ConditionRules(""))));
            return;
        }
        if (rules.size()>1) any=rules.any();
        if (!rules.mixed()) {
            body.child(equal(choice("Match all","Every condition must hold",!any,()->{
                any=false; if (rules.size()>1) { rules.join(false); save(rules); } else view.redraw();
            }),choice("Match any","One condition is enough",any,()->{
                any=true; if (rules.size()>1) { rules.join(true); save(rules); } else view.redraw();
            })));
        } else body.child(heading("Match any group"));
        if (!rules.warning().isEmpty()) body.child(label(rules.warning()).color(0xFFFFB383));
        for (int i=0;i<rules.size();i++) {
            final int index=i;
            if (rules.mixed() && i>0) body.child(button(rules.alternative(i)?"Or another group":"And",
                    "Switch this connector",18,()->{rules.toggleJoin(index);save(rules);}));
            String token=rules.token(i);
            ButtonWidget sign=button(rules.excluded(i)?"Exclude":"Include",rules.excluded(i)?"Include matching blocks":"Exclude matching blocks",24,
                    ()->{rules.invert(index);save(rules);});
            if (rules.excluded(i)) sign.setColors(0xFF563644,0xFF874559);
            body.child(Ui.row(sign.width(54),condition(token,()->choose(rules,index)).flex(),
                    button("X","Remove condition "+(i+1),24,()->{rules.remove(index);save(rules);}).width(22)).gap(3));
        }
        body.child(equal(action("filter","Add condition","Search properties, blocks and tags",()->choose(rules,-1)).enabled(rules.size()<16),
                button("Clear all","Remove all conditions",24,()->{any=false;save(new ConditionRules(""));})));
        body.child(heading("Quick rules"));
        body.child(action("air","Only empty spaces","Replace conditions with air",()->save(new ConditionRules("air"))));
        body.child(action("tag","Exclude logs","Replace conditions with all except logs",()->save(new ConditionRules("!#logs"))));
        body.child(action("target","Match selected block","Match the gadget's block",()->save(new ConditionRules("selected"))));
    }
}
