package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.client.ui.WorkshopView;
import com.nstut.openui.api.UIComponent;

public final class WorkshopScreen extends EditorScreen {
    final WorkshopView view = new WorkshopView(false, this::refresh, this::closeEditor, this::send,
            ClientStructureFiles.root(), ClientStructureFiles::loadLibrary,
            ClientStructureFiles::chooseLoad, ClientStructureFiles::chooseSave);

    @Override void exitToWorld() { view.exitEditor(); }
    private void closeEditor() { super.onClose(); }
    @Override public void onClose() { view.back(); }

    WorkshopScreen(MultitoolRadialScreen parent) {
        super(net.minecraft.network.chat.Component.literal("Multitool"));
        view.catalog(()->{
            var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            var seenTags=new java.util.HashSet<String>();
            for (var block:registry) {
                String id=registry.getKey(block).toString();
                String name=block.getName().getString();
                if (name.equals(block.getDescriptionId())) {
                    var item=new net.minecraft.world.item.ItemStack(block.asItem());
                    name=item.isEmpty()?fallback(id):item.getHoverName().getString();
                    if(name.equals(item.getItem().getDescriptionId())) name=fallback(id);
                }
                view.register(id,name,()->block.asItem()==net.minecraft.world.item.Items.AIR?
                        WorkshopView.icon(block==net.minecraft.world.level.block.Blocks.AIR?"air":"cube",14):
                        com.nstut.openui.controls.IconWidget.of(new net.minecraft.world.item.ItemStack(block.asItem())));
                block.builtInRegistryHolder().tags().forEach(tag->{
                    String tagId=tag.location().toString();
                    if (!seenTags.add(tagId)) return;
                    String key="tag.block."+tagId.replace(':','.').replace('/','.');
                    String label=net.minecraft.network.chat.Component.translatable(key).getString();
                    view.tag(tagId,"#"+(label.equals(key)?fallback(tagId):label));
                });
            }
        });
        view.nativeModes(parent::nativeModes);
        view.tools(parent::showTools);
        view.modes(()->net.minecraft.client.Minecraft.getInstance().setScreen(parent));
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) view.profile(com.nstut.buildinggadgetsextra.item.MultitoolState.getActiveMode(player.getMainHandItem()));
        if (player != null) {
            String stored=com.nstut.buildinggadgetsextra.workshop.Workshop.storedSettings(player.getMainHandItem());
            view.restore(stored.isEmpty()?com.nstut.buildinggadgetsextra.setup.ExtraConfig.WORKSHOP_DEFAULTS.get():stored);
        }
    }

    public String pendingOptions() { return view.draft(); }

    private static String fallback(String id) {
        String path=id.substring(id.indexOf(':')+1).replace('_',' ');
        return Character.toUpperCase(path.charAt(0))+path.substring(1);
    }

    private void refresh() {
        if (uiRuntime()!=null) uiRuntime().setViewport(uiLeft(),uiTop(),uiWidth(),uiHeight());
        rebuildUI();
    }

    public boolean response(net.minecraft.network.chat.Component message) {
        return view.response(message.getStyle().getInsertion(),message.getString());
    }

    final WorkshopPreview preview=new WorkshopPreview();

    void describeControls(net.minecraft.world.item.ItemStack held,com.nstut.buildinggadgetsextra.common.MultitoolMode mode) {
        if (!(held.getItem() instanceof com.nstut.buildinggadgetsextra.item.BuildersMultitool)
                || com.nstut.buildinggadgetsextra.item.MultitoolState.getActiveMode(held)!=mode) return;
        var live=WorkshopPreview.active(held);
        if (live!=null) live.describe(view.previewBar(),held);
        else {
            preview.edit(held,"");
            preview.describe(view.previewBar(),held);
        }
    }
    String request() { return view.request(); }

    @Override public void tick() {
        super.tick();
        view.tick();
        if (minecraft.player==null || minecraft.level==null || view.reviewing()) return;
        var tool=minecraft.player.getMainHandItem();
        if (!(tool.getItem() instanceof com.nstut.buildinggadgetsextra.item.BuildersMultitool)) { closeEditor(); return; }
        preview.edit(tool,view.draft());
        preview.describe(view.previewBar(),tool);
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
    @Override protected int uiLeft() { return view.reviewing()?(width-uiWidth())/2:WorkshopView.centered()?(width-uiWidth())/2:width-uiWidth()-4; }
    @Override protected int uiTop() { return view.reviewing()?8:(height-uiHeight())/2; }
    @Override protected UIComponent buildUI() { return view.build(uiWidth(), uiHeight()); }
    @Override public boolean isPauseScreen() { return false; }
}
