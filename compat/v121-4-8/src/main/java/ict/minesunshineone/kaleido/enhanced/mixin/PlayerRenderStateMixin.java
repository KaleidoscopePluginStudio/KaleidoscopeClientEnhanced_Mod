package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.GrassStealthRenderState;
import ict.minesunshineone.kaleido.enhanced.OilPressClient;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerRenderState.class)
abstract class PlayerRenderStateMixin implements GrassStealthRenderState, OilPressClient.Frame {
    @Unique private boolean kaleido$grassHidden;
    @Unique private float kaleido$pressFrameTime = -1.0f;
    @Unique private final ItemStackRenderState kaleido$pressFrameModel = new ItemStackRenderState();

    @Override
    public boolean kaleido$grassHidden() {
        return this.kaleido$grassHidden;
    }

    @Override
    public void kaleido$grassHidden(boolean hidden) {
        this.kaleido$grassHidden = hidden;
    }

    @Override
    public float kaleido$pressTime() {
        return this.kaleido$pressFrameTime;
    }

    @Override
    public void kaleido$pressTime(float time) {
        this.kaleido$pressFrameTime = time;
    }

    @Override
    public ItemStackRenderState kaleido$pressModel() {
        return this.kaleido$pressFrameModel;
    }
}
