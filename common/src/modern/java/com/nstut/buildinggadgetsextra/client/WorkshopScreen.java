package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.client.ui.WorkshopView;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.minecraft.UiScreen;

public final class WorkshopScreen extends UiScreen {
    private final WorkshopView view = new WorkshopView(false, this::refresh, this::onClose, this::send,
            ClientStructureFiles.root(), ClientStructureFiles::loadLibrary,
            ClientStructureFiles::chooseLoad, ClientStructureFiles::chooseSave);

    WorkshopScreen() {
        super(net.minecraft.network.chat.Component.literal("Multitool"));
        view.catalog(()->{
            var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            for (var block:registry) {
                view.register(registry.getKey(block).toString(),()->com.nstut.openui.controls.IconWidget.of(
                        new net.minecraft.world.item.ItemStack(block.asItem())));
                block.builtInRegistryHolder().tags().forEach(tag->view.tag(tag.location().toString()));
            }
        });
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player!=null) {
            var inventory=player.getInventory();
            for (int i=0;i<inventory.getContainerSize();i++) {
                var stack=inventory.getItem(i);
                if (stack.getItem() instanceof net.minecraft.world.item.BlockItem block) addMaterial(block);
            }
            for (var block:java.util.List.of(net.minecraft.world.item.Items.STONE, net.minecraft.world.item.Items.ANDESITE,
                    net.minecraft.world.item.Items.OAK_PLANKS,net.minecraft.world.item.Items.GLASS,
                    net.minecraft.world.item.Items.BRICKS,net.minecraft.world.item.Items.COBBLESTONE))
                addMaterial((net.minecraft.world.item.BlockItem)block);
        }
        if (player != null) view.profile(com.nstut.buildinggadgetsextra.item.MultitoolState.getActiveMode(player.getMainHandItem()));
        if (player != null) {
            String stored=com.nstut.buildinggadgetsextra.workshop.Workshop.storedSettings(player.getMainHandItem());
            view.restore(stored.isEmpty()?com.nstut.buildinggadgetsextra.setup.ExtraConfig.WORKSHOP_DEFAULTS.get():stored);
        }
    }

    public String pendingOptions() { return view.draft(); }

    WorkshopScreen library() {
        view.libraryTab();
        return this;
    }

    private void addMaterial(net.minecraft.world.item.BlockItem block) {
        String id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString();
        view.material(id,com.nstut.openui.controls.IconWidget.of(new net.minecraft.world.item.ItemStack(block)));
    }

    private void refresh() {
        if (uiRuntime()!=null) uiRuntime().setViewport(uiLeft(),uiTop(),uiWidth(),uiHeight());
        rebuildUI();
    }

    public boolean response(net.minecraft.network.chat.Component message) {
        return view.response(message.getStyle().getInsertion(),message.getString());
    }

    private int frames;
    private String previous;
    private java.util.List<net.minecraft.core.BlockPos> sample=java.util.List.of();

    @Override public void tick() {
        super.tick();
        view.tick();
        if (minecraft.player==null || minecraft.level==null || view.reviewing()) return;
        var tool=minecraft.player.getMainHandItem();
        if (!(tool.getItem() instanceof com.nstut.buildinggadgetsextra.item.BuildersMultitool)) { onClose(); return; }
        if (++frames%4!=0) return;
        var draft=view.draft();
        String key=com.nstut.buildinggadgetsextra.workshop.Workshop.storedSettings(tool)+" "+draft;
        if (!key.equals(previous) || frames%20==0) {
            previous=key;
            try {
                sample=com.nstut.buildinggadgetsextra.workshop.Workshop.sketch(minecraft.player,tool,draft);
            } catch (IllegalArgumentException | ArithmeticException incomplete) { sample=java.util.List.of(); }
        }
        for (var pos:sample) minecraft.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5,0,0,0);
    }

    WorkshopScreen start(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action action) {
        view.start(action);
        return this;
    }

    private void send(String action) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null) connection.sendCommand(action.isEmpty() ? "bge" : "bge " + action);
    }

    @Override protected int uiWidth() { return Math.min(width - 8, view.reviewing()?300:WorkshopView.panelWidth(width)); }
    @Override protected int uiHeight() { return view.reviewing()?70:Math.min(height - 8, 364); }
    @Override protected int uiLeft() { return view.reviewing()?(width-uiWidth())/2:width-uiWidth()-4; }
    @Override protected int uiTop() { return view.reviewing()?8:(height-uiHeight())/2; }
    @Override protected UIComponent buildUI() { return view.build(uiWidth(), uiHeight()); }
    @Override public boolean isPauseScreen() { return false; }
}
