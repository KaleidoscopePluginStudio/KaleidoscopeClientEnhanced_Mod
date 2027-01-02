package ict.minesunshineone.kaleido.enhanced;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.List;

/** Treasure Sense X-ray renderer for MC 1.21.1 (try/finally GL state restoration). */
public final class TreasureSenseClientEffect {
    private TreasureSenseClientEffect() { }

    public static void renderWireframes(PoseStack poseStack, Camera camera) {
        List<BlockPos> blocks = TreasureSenseState.blocks();
        if (blocks.isEmpty()) {
            return;
        }
        Vec3 cam = camera.getPosition();
        poseStack.pushPose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.depthMask(false);
        RenderSystem.lineWidth(2.0f);
        try {
            poseStack.translate(-cam.x, -cam.y, -cam.z);
            Matrix4f matrix = poseStack.last().pose();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
            for (BlockPos pos : blocks) {
                addBoxEdges(builder, matrix, pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0f, pos.getY() + 1.0f, pos.getZ() + 1.0f);
            }
            MeshData mesh = builder.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.lineWidth(1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
    }

    private static void addBoxEdges(BufferBuilder builder, Matrix4f m,
                                    float x0, float y0, float z0, float x1, float y1, float z1) {
        edge(builder, m, x0, y0, z0, x1, y0, z0);
        edge(builder, m, x1, y0, z0, x1, y0, z1);
        edge(builder, m, x1, y0, z1, x0, y0, z1);
        edge(builder, m, x0, y0, z1, x0, y0, z0);
        edge(builder, m, x0, y1, z0, x1, y1, z0);
        edge(builder, m, x1, y1, z0, x1, y1, z1);
        edge(builder, m, x1, y1, z1, x0, y1, z1);
        edge(builder, m, x0, y1, z1, x0, y1, z0);
        edge(builder, m, x0, y0, z0, x0, y1, z0);
        edge(builder, m, x1, y0, z0, x1, y1, z0);
        edge(builder, m, x1, y0, z1, x1, y1, z1);
        edge(builder, m, x0, y0, z1, x0, y1, z1);
    }

    private static void edge(BufferBuilder b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1) {
        b.addVertex(m, x0, y0, z0).setColor(255, 215, 0, 255);
        b.addVertex(m, x1, y1, z1).setColor(255, 215, 0, 255);
    }

    public static boolean isTreasureMinecart(Entity entity) {
        return entity instanceof AbstractMinecartContainer && TreasureSenseState.isTreasureMinecart(entity);
    }
}
