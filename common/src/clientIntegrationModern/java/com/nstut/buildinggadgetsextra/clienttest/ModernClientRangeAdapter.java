package com.nstut.buildinggadgetsextra.clienttest;

import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.client.screen.CopyGUI;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.client.screen.widgets.GuiIncrementer;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.nstut.buildinggadgetsextra.client.MultitoolRadialScreen;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Shared client driver for BG2-based ports (1.20.1+). */
public final class ModernClientRangeAdapter implements ClientRangeRoundTripScenario.Adapter {
    @FunctionalInterface
    public interface ScreenClicker {
        void click(Screen screen, double x, double y);
    }

    private final ScreenClicker clicker;
    private static ScreenClicker generalClicker;
    static void clickGeneral(Screen screen,double x,double y) { generalClicker.click(screen,x,y); }
    private final ModifierScreenRoundTrip modifierRoundTrip = new ModifierScreenRoundTrip();
    private String pendingPassDetail;
    private int copyTransportTicks;
    private boolean copyTransportVerified;
    private boolean nativeCopyGuiProofWritten;

    /** Called even after the UI scenario is DONE so a missing/truncated delivery cannot pass. */
    public void tickCopyTransport() {
        try {
            if (!copyTransportVerified) {
                copyTransportTicks++;
                ArrayList<StatePos> received = BG2DataClient.getLookupFromUUID(ModernCopyTransportFixture.GADGET_UUID);
                if (received != null) {
                    if (!ModernCopyTransportFixture.COPY_UUID.equals(
                            BG2DataClient.getCopyUUID(ModernCopyTransportFixture.GADGET_UUID))) {
                        throw new IllegalStateException("copy transport cache UUID mismatch");
                    }
                    if (received.size() != ModernCopyTransportFixture.POSITION_COUNT) {
                        throw new IllegalStateException("copy transport position count=" + received.size());
                    }
                    // Check every coordinate and alternating air/stone entry, including both corners.
                    // This also rejects duplicate positions, missing air, reordered chunks and bad bounds.
                    for (int index = 0; index < received.size(); index++) {
                        StatePos entry = received.get(index);
                        if (entry.pos.getX() != index % 100
                                || entry.pos.getY() != (index / 100) % 100
                                || entry.pos.getZ() != index / 10_000
                                || !entry.state.equals((index % 2 == 0 ? Blocks.AIR : Blocks.STONE).defaultBlockState())) {
                            throw new IllegalStateException("copy transport content mismatch at index=" + index);
                        }
                    }
                    copyTransportVerified = true;
                    System.out.println("[BGE client integration] million-position upstream copy delivery verified");
                } else if (copyTransportTicks > ClientRangeRoundTripScenario.TIMEOUT_TICKS) {
                    throw new IllegalStateException("timeout waiting for million-position upstream copy delivery");
                }
            }
            if (copyTransportVerified && pendingPassDetail != null) {
                verifyNativeGadgetImmediateChange();
                finish("client-pass.txt", pendingPassDetail
                        + "; million-position upstream copy delivery verified (UUIDs, count, air, bounds)"
                        + "; native BG2 gadget incrementer immediate-change behavior verified", null, 0);
            }
        } catch (Throwable error) {
            fail("million-position upstream copy delivery failed", error);
        }
    }

    public ModernClientRangeAdapter(ScreenClicker clicker) {
        this.clicker = clicker; generalClicker=clicker;
    }

    /** The upstream gadget must still send on incrementer changes; only the multitool defers. */
    private void verifyNativeGadgetImmediateChange() throws IOException {
        ItemStack nativeGadget = new ItemStack(Registration.CopyPaste_Gadget.get());
        GadgetNBT.setCopyStartPos(nativeGadget, BlockPos.ZERO);
        GadgetNBT.setCopyEndPos(nativeGadget, new BlockPos(2, 2, 2));
        minecraft().setScreen(new CopyGUI(nativeGadget));
        try {
            List<GuiIncrementer> fields = copyGuiFields();
            fields.get(0).setValue(1); // upstream onChange -> sendPacket -> relative Start X resets
            if (fields.get(0).getValue() != 0)
                throw new IllegalStateException("native BG2 gadget no longer commits incrementer changes immediately");
            Path dir = Paths.get(System.getProperty("bge.clientIntegrationResultDir", "build/client-integration"));
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("copy-gui-native-pass.txt"),
                    "native BG2 Copy/Paste gadget immediately committed Start X incrementer change\\n");
        } finally {
            minecraft().setScreen(null);
        }
    }


    private Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    private ItemStack held() {
        return minecraft().player == null ? ItemStack.EMPTY : BaseGadget.getGadget(minecraft().player);
    }

    @Override
    public boolean hasReadyMultitool() {
        return held().getItem() instanceof BuildersMultitool && modifierRoundTrip.tick(held());
    }

    @Override
    public int clientRange() {
        return GadgetNBT.getToolRange(held());
    }

    @Override
    public void openMultitoolScreen() {
        minecraft().setScreen(new MultitoolRadialScreen(held()));
    }

    @Override
    public boolean isMultitoolScreenOpen() {
        return minecraft().screen instanceof MultitoolRadialScreen;
    }

    @Override
    public int visibleScreenRange() {
        com.nstut.openui.api.UIComponent root=profileRoot();
        com.nstut.openui.api.TextWidget label=findRange(root);
        return label==null?-1:Integer.parseInt(label.getText().getString().substring("Range: ".length()));
    }

    @Override
    public void enterBuildSubmenu() {
        Screen screen = radialScreen();
        clicker.click(screen, screen.width / 2.0, screen.height / 2.0 - 68.0);
    }

    @Override
    public void clickRangePlus() {
        MultitoolRadialScreen screen=(MultitoolRadialScreen)radialScreen();
        com.nstut.openui.api.ButtonWidget plus=findButton(profileRoot(), "+");
        if(plus==null) throw new IllegalStateException("OpenUI range step missing");
        // Server echo can rebuild the screen during a tick before the next render on slow CI GPUs.
        screen.uiRuntime().root().layoutTree(minecraft().font,0,0,screen.width,screen.height);
        plus.requestFocus();
        screen.uiRuntime().root().layoutTree(minecraft().font,0,0,screen.width,screen.height);
        clicker.click(screen,plus.getX()+plus.getWidth()/2.0,plus.getY()+plus.getHeight()/2.0);
    }

    @Override
    public boolean supportsExtendedStateRoundTrip() {
        return true;
    }

    @Override
    public int clientActiveToolOrdinal() {
        return MultitoolState.getActiveMode(held()).ordinal();
    }

    @Override
    public void switchToBuildSubmenu() {
        switchToTool(MultitoolMode.BUILD);
    }

    @Override
    public void switchToExchangeSubmenu() {
        switchToTool(MultitoolMode.EXCHANGING);
    }

    @Override
    public void switchToCopySubmenu() {
        switchToTool(MultitoolMode.COPY_PASTE);
    }

    @Override
    public void switchToDestructionSubmenu() {
        switchToTool(MultitoolMode.DESTRUCTION);
    }

    private com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel toolEditor(String kind) {
        MultitoolRadialScreen screen=(MultitoolRadialScreen)radialScreen();
        if(screen.toolSettings()==null || !screen.toolSettings().kind().equals(kind)) throw new IllegalStateException("inline "+kind+" settings missing");
        return screen.toolSettings();
    }
    @Override public boolean isCopyScreenOpen() { return minecraft().screen instanceof MultitoolRadialScreen && ((MultitoolRadialScreen)minecraft().screen).toolSettings()!=null && ((MultitoolRadialScreen)minecraft().screen).toolSettings().kind().equals("copy"); }
    @Override public void openCopyConfig() { toolEditor("copy"); captureInline("copy-settings.png"); }
    @Override public int visibleCopyStartX() { return Integer.parseInt(toolEditor("copy").field(0).getValue()); }
    @Override public void clickCopyStartXPlus() { var editor=toolEditor("copy");editor.field(0).setValue(Integer.toString(visibleCopyStartX()+1));if(!editor.flush()) throw new IllegalStateException("copy edit rejected"); }
    @Override public void confirmCopyConfig() { if(!toolEditor("copy").flush()) throw new IllegalStateException("copy commit rejected");closeScreen(); }

    @Override
    public int clientCopyStartX() {
        return GadgetNBT.getCopyStartPos(held()).getX();
    }

    // Exercise the upstream entry point. Ordinary gadgets retain their native screen.
    @Override public void openNativeCopyGui() {
        minecraft().setScreen(new CopyGUI(held()));
        if (GadgetNBT.getCopyStartPos(held()).getX()!=1 || !isCopyScreenOpen())
            throw new IllegalStateException("Adjust selection did not open the current OpenUI profile");
    }
    private CopyGUI requireCopyGui() {
        if (!(minecraft().screen instanceof CopyGUI screen))
            throw new IllegalStateException("BG2 CopyGUI not open");
        return screen;
    }
    private List<GuiIncrementer> copyGuiFields() {
        List<GuiIncrementer> result = new ArrayList<>();
        for (GuiEventListener child : requireCopyGui().children())
            if (child instanceof GuiIncrementer incrementer) result.add(incrementer);
        if (result.size() != 6) throw new IllegalStateException("expected six BG2 CopyGUI incrementers; got " + result.size());
        return result;
    }
    private void switchCoordinates() {
        for (var child:toolEditor("copy").content().children())
            if (child instanceof com.nstut.openui.api.ButtonWidget button && button.getLabel().getString().startsWith("Coordinates")) {
                if (!button.keyPressed(257,0,0)) throw new IllegalStateException("Coordinates switch disabled");
                return;
            }
        throw new IllegalStateException("Missing coordinates switch");
    }
    @Override public void editNativeCopyGuiFields() {
        switchCoordinates();
        var panel=toolEditor("copy");
        int[] indices={0,1,3,5};
        String[] values={"3","-2","5","7"};
        for(int i=0;i<indices.length;i++) panel.field(indices[i]).setValue(values[i]);
        panel.field(4).setValue("-");
        if(panel.flush() || !panel.field(4).getValue().equals("-"))
            throw new IllegalStateException("Incomplete negative coordinate accepted or lost");
        panel.field(4).setValue("2");
        for(int i=0;i<indices.length;i++) if(!panel.field(indices[i]).getValue().equals(values[i]))
            throw new IllegalStateException("Lost typed corner");
    }
    @Override public void toggleNativeCopyGuiModeAndCheck(boolean absolute) {
        // Capture after a full UI tick so the synchronized profile footer has refreshed.
        if(!absolute) captureInline("adjust-selection.png");
        switchCoordinates();
        // The editor commits on a mode switch. Relative offsets now use the committed start.
        int[] expected=absolute?new int[]{4,-2,0,9,0,7}:new int[]{0,0,0,5,2,7};
        for(int i=0;i<6;i++) if(!toolEditor("copy").field(i).getValue().equals(Integer.toString(expected[i])))
            throw new IllegalStateException("Wrong coordinate "+i+" after mode switch, got "+toolEditor("copy").field(i).getValue()+" expected "+expected[i]);
    }
    @Override public void confirmNativeCopyGui() {
        radialScreen().onClose();
        if (isCopyScreenOpen()) throw new IllegalStateException("Selection panel did not close");
    }
    @Override public boolean nativeCopyGuiServerResultObserved() {
        boolean observed = GadgetNBT.getCopyStartPos(held()).equals(new BlockPos(4, -2, 0))
                && GadgetNBT.getCopyEndPos(held()).equals(new BlockPos(9, 0, 7));
        if (observed && !nativeCopyGuiProofWritten) {
            try {
                Path dir = Paths.get(System.getProperty("bge.clientIntegrationResultDir", "build/client-integration"));
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("copy-gui-client-pass.txt"),
                        "BG2 CopyGUI routed to OpenUI, typed four fields, switched coordinate modes and received server echo: start=(4,-2,0), end=(9,0,7)\\n");
                nativeCopyGuiProofWritten = true;
            } catch (IOException error) {
                throw new IllegalStateException("cannot write BG2 CopyGUI client proof", error);
            }
        }
        return observed;
    }

    @Override public boolean isDestructionScreenOpen() { return minecraft().screen instanceof MultitoolRadialScreen && ((MultitoolRadialScreen)minecraft().screen).toolSettings()!=null && ((MultitoolRadialScreen)minecraft().screen).toolSettings().kind().equals("destruction"); }
    @Override public void openDestructionConfig() { toolEditor("destruction");captureInline("destruction-settings.png"); }
    @Override public int visibleDestructionLeft() { return Integer.parseInt(toolEditor("destruction").field(0).getValue()); }
    @Override public int visibleDestructionDepth() { return Integer.parseInt(toolEditor("destruction").field(4).getValue()); }
    @Override public void clickDestructionLeftPlus() { incrementDestruction(0); }
    @Override public void clickDestructionDepthPlus() { incrementDestruction(4); }
    private void incrementDestruction(int index) { var editor=toolEditor("destruction");editor.field(index).setValue(Integer.toString(Integer.parseInt(editor.field(index).getValue())+1));if(!editor.flush()) throw new IllegalStateException("destruction edit rejected"); }
    private void captureInline(String name) {
        ModifierScreenRoundTrip.captureCurrent(name);
    }

    @Override
    public int clientDestructionLeft() {
        return GadgetNBT.getToolValue(held(), "left");
    }

    @Override
    public int clientDestructionDepth() {
        return GadgetNBT.getToolValue(held(), "depth");
    }

    @Override
    public void closeScreen() {
        minecraft().setScreen(null);
    }

    private Screen radialScreen() {
        Screen screen = minecraft().screen;
        if (!(screen instanceof MultitoolRadialScreen)) throw new IllegalStateException("multitool radial screen missing");
        return screen;
    }

    private void switchToTool(MultitoolMode tool) {
        // A server echo may have rebuilt the profile since the last rendered
        // frame. Lay out the current Tools button before reading its bounds.
        // Its click can replace the root or even the screen, so reacquire both.
        if (findButton(profileRoot(), "Tools") != null) clickProfileButton("Tools");
        clickProfileButton(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.name(tool));
    }

    private void clickProfileButton(String name) {
        MultitoolRadialScreen screen = (MultitoolRadialScreen) radialScreen();
        var button = findButton(profileRoot(), name);
        if (button == null) throw new IllegalStateException("Missing navigation button: " + name);
        screen.uiRuntime().requestLayout();
        screen.uiRuntime().mouseScrolled(-1, -1, 0);
        if (button.getWidth() <= 0 || button.getHeight() <= 0)
            throw new IllegalStateException("Navigation button has no bounds: " + name);
        double x = button.getX() + button.getWidth() / 2.0;
        double y = button.getY() + button.getHeight() / 2.0;
        System.out.println("[BGE client integration] click=" + name + " at=" + x + "," + y
                + " mode=" + MultitoolState.getActiveMode(held()) + " range=" + clientRange());
        clicker.click(screen, x, y);
    }

    private com.nstut.openui.api.UIComponent profileRoot() {
        if(!(minecraft().screen instanceof MultitoolRadialScreen screen) || screen.uiRuntime()==null) return null;
        return screen.uiRuntime().root();
    }
    private com.nstut.openui.api.TextWidget findRange(com.nstut.openui.api.UIComponent root) {
        if(root==null) return null;
        if(root instanceof com.nstut.openui.api.TextWidget text && text.getText().getString().startsWith("Range: ")) return text;
        for(com.nstut.openui.api.UIComponent child:root.children()) { com.nstut.openui.api.TextWidget found=findRange(child); if(found!=null) return found; }
        return null;
    }
    private com.nstut.openui.api.ButtonWidget findButton(com.nstut.openui.api.UIComponent root, String label) {
        if(root==null) return null;
        if(root instanceof com.nstut.openui.api.ButtonWidget button && button.getLabel().getString().equals(label)) return button;
        for(com.nstut.openui.api.UIComponent child:root.children()) { com.nstut.openui.api.ButtonWidget found=findButton(child, label); if(found!=null) return found; }
        return null;
    }

    @Override
    public void pass(String detail) {
        pendingPassDetail = detail;
    }

    @Override
    public void fail(String detail, Throwable error) {
        finish("client-fail.txt", detail, error, 1);
    }

    private void finish(String file, String detail, Throwable error, int code) {
        try {
            Path dir = Paths.get(System.getProperty("bge.clientIntegrationResultDir", "build/client-integration"));
            Files.createDirectories(dir);
            String text = detail + (error == null ? "" : "\n" + error.toString()) + "\n";
            Files.write(dir.resolve(file), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException io) {
            io.printStackTrace();
            code = 1;
        }
        System.out.println("[BGE client integration] " + detail);
        if (error != null) error.printStackTrace();
        if (code != 0) {
            System.exit(code);
            return;
        }
        // Leave the render loop normally so Minecraft releases native resources before JVM shutdown.
        pendingPassDetail = null;
        minecraft().stop();
    }
}
