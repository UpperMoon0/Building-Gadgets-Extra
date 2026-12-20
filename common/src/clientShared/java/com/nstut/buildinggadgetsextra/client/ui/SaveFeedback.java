package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.openui.api.TextWidget;
import java.util.function.BooleanSupplier;

/** Auto-save feedback is based on the synchronized held tool. Never infer success from sending. */
final class SaveFeedback {
    private BooleanSupplier confirmed;
    private long deadline;
    private boolean failed;

    void watch(BooleanSupplier check) {
        confirmed=check;
        failed=false;
        deadline=System.nanoTime()+10000000000L;
    }

    String message() {
        long now=System.nanoTime();
        if (confirmed!=null) {
            if (confirmed.getAsBoolean()) {
                confirmed=null;
                deadline=now+2000000000L;
            } else if (now>=deadline) {
                confirmed=null;
                failed=true;
            } else return "Saving...";
        }
        return failed?"Save not confirmed":deadline>now?"Saved":"";
    }

    private static int priority(String text) {
        switch(text) {
            case "": return 0;
            case "Saved": return 2;
            case "Saving...": return 3;
            case "Unsaved": return 4;
            default: return text.startsWith("Size: ") || text.equals("No selection")?1:5;
        }
    }

    static void show(TextWidget target,String... messages) {
        String best="";
        for (String message:messages) if(priority(message)>priority(best)) best=message;
        if (!target.getText().getString().equals(best)) target.setText(best);
        int[] colors={0xFFB8BEC8,0xFFB8BEC8,0xFF86F5D6,0xFF90CCFF,0xFFFFBA63,0xFFFF8888};
        target.color(colors[priority(best)]);
    }
}
