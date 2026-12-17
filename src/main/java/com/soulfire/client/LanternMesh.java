package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Lantern geometry in model pixels. Side and cap UVs have one texel per pixel. */
record LanternMesh(PoseStack.Pose pose, VertexConsumer vertices, int atlasSize, int light) {
    void box(int x, int y, int z, int width, int height, int depth,
             int sideU, int sideV, int capU, int capV) {
        float x0 = x, y0 = y, z0 = z;
        float x1 = x + width, y1 = y + height, z1 = z + depth;
        float u = uv(sideU), v = uv(sideV), bottom = uv(sideV + height);
        float endX = uv(sideU + width), endZ = uv(sideU + depth);
        float cu = uv(capU), cv = uv(capV), cu1 = uv(capU + width), cv1 = uv(capV + depth);
        quad(pose, vertices, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, bottom, endX, v, 0, 0, -1, light);
        quad(pose, vertices, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, bottom, endX, v, 0, 0, 1, light);
        quad(pose, vertices, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, bottom, endZ, v, -1, 0, 0, light);
        quad(pose, vertices, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, bottom, endZ, v, 1, 0, 0, light);
        quad(pose, vertices, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, cu, cv1, cu1, cv, 0, 1, 0, light);
        quad(pose, vertices, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, cu, cv1, cu1, cv, 0, -1, 0, light);
    }

    void flame(int x0, int z0, int x1, int z1) {
        quad(pose, vertices, x0, -7, z0, x1, -7, z1, x1, 7, z1, x0, 7, z0,
                uv(48), uv(14), uv(56), uv(0), (z1-z0)/8F, 0, (x0-x1)/8F, light);
    }

    private float uv(int pixel) {
        return (float) pixel / atlasSize;
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float vBot, float u1, float vTop,
                             float nx, float ny, float nz, int light) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
