package ict.minesunshineone.kaleido.enhanced;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;

import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Treasure Sense X-ray renderer for MC 1.21.5 (lazy RenderPipeline + try/finally cleanup). */
public final class TreasureSenseClientEffect {
    private static RenderPipeline xrayPipeline;

    private TreasureSenseClientEffect() { }

    private static RenderPipeline pipeline() {
        if (xrayPipeline == null) {
            xrayPipeline = RenderPipeline.builder()
                    .withLocation(ResourceLocation.fromNamespaceAndPath("kaleidoscope_client_enhanced", "pipeline/treasure_sense_lines"))
                    .withVertexShader("core/rendertype_lines")
                    .withFragmentShader("core/rendertype_lines")
                    .withUniform("ModelViewMat", UniformType.MATRIX4X4)
                    .withUniform("ProjMat", UniformType.MATRIX4X4)
                    .withUniform("ColorModulator", UniformType.VEC4)
                    .withUniform("FogStart", UniformType.FLOAT)
                    .withUniform("FogEnd", UniformType.FLOAT)
                    .withUniform("FogShape", UniformType.INT)
                    .withUniform("FogColor", UniformType.VEC4)
                    .withUniform("LineWidth", UniformType.FLOAT)
                    .withUniform("ScreenSize", UniformType.VEC2)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES)
                    .build();
        }
        return xrayPipeline;
    }

    public static void renderWireframes(PoseStack poseStack, double camX, double camY, double camZ) {
        List<BlockPos> blocks = TreasureSenseState.blocks();
        if (blocks.isEmpty()) {
            return;
        }
        BufferBuilder builder;
        poseStack.pushPose();
        try {
            poseStack.translate(-camX, -camY, -camZ);
            builder = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
            for (BlockPos pos : blocks) {
                ShapeRenderer.renderLineBox(poseStack, builder,
                        pos.getX(), pos.getY(), pos.getZ(),
                        pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0,
                        1.0F, 0.843F, 0.0F, 1.0F);
            }
        } finally {
            poseStack.popPose();
        }

        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        RenderPipeline pipe = pipeline();
        float prevLineWidth = RenderSystem.getShaderLineWidth();
        RenderSystem.lineWidth(2.0F);
        try (mesh) {
            GpuBuffer vertexBuffer = pipe.getVertexFormat().uploadImmediateVertexBuffer(mesh.vertexBuffer());
            GpuBuffer indexBuffer;
            VertexFormat.IndexType indexType;
            if (mesh.indexBuffer() == null) {
                RenderSystem.AutoStorageIndexBuffer autoIndices = RenderSystem.getSequentialBuffer(mesh.drawState().mode());
                indexBuffer = autoIndices.getBuffer(mesh.drawState().indexCount());
                indexType = autoIndices.type();
            } else {
                indexBuffer = pipe.getVertexFormat().uploadImmediateIndexBuffer(mesh.indexBuffer());
                indexType = mesh.drawState().indexType();
            }
            RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    target.getColorTexture(), OptionalInt.empty(),
                    target.useDepth ? target.getDepthTexture() : null, OptionalDouble.empty())) {
                pass.setPipeline(pipe);
                pass.setVertexBuffer(0, vertexBuffer);
                if (RenderSystem.SCISSOR_STATE.isEnabled()) {
                    pass.enableScissor(RenderSystem.SCISSOR_STATE);
                }
                pass.setIndexBuffer(indexBuffer, indexType);
                pass.drawIndexed(0, mesh.drawState().indexCount());
            }
        } finally {
            RenderSystem.lineWidth(prevLineWidth);
        }
    }

    public static boolean isTreasureMinecart(Entity entity) {
        return entity instanceof AbstractMinecartContainer && TreasureSenseState.isTreasureMinecart(entity);
    }
}
