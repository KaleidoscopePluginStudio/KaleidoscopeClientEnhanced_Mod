package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.CreativeGuide;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The search header has room for a collection switcher to the right of the native edit box. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeGuideMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private EditBox searchBox;
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;
    @Shadow protected abstract void refreshSearchResults();
    @Unique private final CreativeGuide kaleido$guide = new CreativeGuide();
    @Unique private Button kaleido$cycle;

    private CreativeGuideMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void kaleido$init(CallbackInfo ci) {
        kaleido$cycle = addRenderableWidget(Button.builder(Component.literal("»"), button -> {
            searchBox.setValue(kaleido$guide.next(searchBox.getValue()));
            refreshSearchResults();
            setFocused(searchBox);
        }).bounds(leftPos + 169, topPos + 3, 19, 14).build());
        kaleido$visibility();
    }

    @Inject(method = "selectTab", at = @At("RETURN"))
    private void kaleido$onTab(CreativeModeTab tab, CallbackInfo ci) { kaleido$visibility(); }

    @Unique private void kaleido$visibility() {
        if (kaleido$cycle == null) return;
        boolean search = selectedTab.getType() == CreativeModeTab.Type.SEARCH;
        if (search) kaleido$guide.refresh();
        kaleido$cycle.visible = search && kaleido$guide.available();
        if (kaleido$cycle.visible) kaleido$cycle.setTooltip(Tooltip.create(kaleido$guide.nextLabel(searchBox.getValue())));
    }

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void kaleido$refresh(CallbackInfo ci) {
        if (selectedTab.getType() == CreativeModeTab.Type.SEARCH && kaleido$guide.refresh()) refreshSearchResults();
    }

    @Inject(method = "refreshSearchResults", at = @At("RETURN"))
    private void kaleido$results(CallbackInfo ci) {
        if (selectedTab.getType() != CreativeModeTab.Type.SEARCH) return;
        kaleido$guide.refresh();
        kaleido$visibility();
        if (!kaleido$guide.available()) return;
        kaleido$guide.append(getMenu().items, searchBox.getValue());
        scrollOffs = 0;
        getMenu().scrollTo(0);
    }
}
