package ict.minesunshineone.kaleido.enhanced;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.ScissorState;
import com.mojang.blaze3d.textures.GpuTextureView;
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
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

/** Treasure Sense X-ray renderer for MC 1.21.10 (lazy RenderPipeline + try/finally cleanup). */
public final class TreasureSenseClientEffect {
    private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f ZERO = new Vector3f();
    private static final Supplier<String> PASS_LABEL = () -> "kaleido_treasure_sense_lines";
    private static RenderPipeline xrayPipeline;

    private TreasureSenseClientEffect() { }

    private static RenderPipeline pipeline() {
        if (xrayPipeline == null) {
            xrayPipeline = RenderPipeline.builder()
                    .withLocation(ResourceLocation.fromNamespaceAndPath("kaleidoscope_client_enhanced", "pipeline/treasure_sense_lines"))
                    .withVertexShader("core/rendertype_lines")
                    .withFragmentShader("core/rendertype_lines")
                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                    .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                    .withUniform("Globals", UniformType.UNIFORM_BUFFER)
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
            PoseStack.Pose pose = poseStack.last();
            for (BlockPos pos : blocks) {
                ShapeRenderer.renderLineBox(pose, builder,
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
        try (mesh) {
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms().writeTransform(
                    RenderSystem.getModelViewMatrix(),
                    WHITE,
                    ZERO,
                    RenderSystem.getTextureMatrix(),
                    2.0F
            );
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
            GpuTextureView colorView = RenderSystem.outputColorTextureOverride != null
                    ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
            GpuTextureView depthView = target.useDepth
                    ? (RenderSystem.outputDepthTextureOverride != null
                    ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView()) : null;
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    PASS_LABEL, colorView, OptionalInt.empty(), depthView, OptionalDouble.empty())) {
                pass.setPipeline(pipe);
                ScissorState scissor = RenderSystem.getScissorStateForRenderTypeDraws();
                if (scissor.enabled()) {
                    pass.enableScissor(scissor.x(), scissor.y(), scissor.width(), scissor.height());
                }
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", dynamicTransforms);
                pass.setVertexBuffer(0, vertexBuffer);
                pass.setIndexBuffer(indexBuffer, indexType);
                pass.drawIndexed(0, 0, mesh.drawState().indexCount(), 1);
            }
        }
    }

    public static boolean isTreasureMinecart(Entity entity) {
        return entity instanceof AbstractMinecartContainer && TreasureSenseState.isTreasureMinecart(entity);
    }
}
