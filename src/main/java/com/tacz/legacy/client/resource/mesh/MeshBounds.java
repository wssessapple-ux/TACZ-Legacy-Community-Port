package com.tacz.legacy.client.resource.mesh;

import javax.annotation.Nonnull;

/**
 * One-time geometric normalization for a decoded static mesh.
 *
 * <p>DCC exports arrive in inconsistent units and anchor points: a model may be
 * tiny, huge, or offset so its origin sits at a corner instead of its center.
 * This utility rewrites the mesh's position arrays so its bounding box can be
 * centered on the origin and scaled to a standard size, before the per-vertex
 * {@code scale / 16} transform runs.
 *
 * <p>The operation is isotropic (uniform X/Y/Z scale) so proportions are kept;
 * normals are unaffected by translation and stay valid under uniform scaling.
 * It runs once on the parsed data — it does not belong in the per-vertex render
 * transform, and existing bedrock / glTF meshes are left untouched by not calling it.
 */
public final class MeshBounds {

    private MeshBounds() {
    }

    /**
     * Center the mesh on the origin and/or scale it so its largest bounding-box
     * edge equals {@code targetSize}.
     *
     * @param data        mesh to normalize in place
     * @param center      when true, translate the bounding-box center to the origin
     * @param normalize   when true, uniformly scale to {@code targetSize} on the
     *                    largest axis; ignored when the mesh is degenerate (flat/point)
     * @param targetSize  target length of the largest bounding-box edge, in model units
     */
    public static void centerAndNormalize(@Nonnull StaticMeshData data,
                                          boolean center, boolean normalize, float targetSize) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        boolean any = false;

        for (MeshGroup group : data.getGroups()) {
            float[] pos = group.getPositions();
            for (int i = 0; i + 2 < pos.length; i += 3) {
                float x = pos[i], y = pos[i + 1], z = pos[i + 2];
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (z < minZ) minZ = z;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
                if (z > maxZ) maxZ = z;
                any = true;
            }
        }
        if (!any) {
            return;
        }

        float cx = (minX + maxX) * 0.5F;
        float cy = (minY + maxY) * 0.5F;
        float cz = (minZ + maxZ) * 0.5F;

        float extentX = maxX - minX;
        float extentY = maxY - minY;
        float extentZ = maxZ - minZ;
        float maxExtent = Math.max(extentX, Math.max(extentY, extentZ));

        float scale = 1.0F;
        if (normalize && maxExtent > 1.0E-6F) {
            scale = targetSize / maxExtent;
        }

        float offX = center ? cx : 0.0F;
        float offY = center ? cy : 0.0F;
        float offZ = center ? cz : 0.0F;

        for (MeshGroup group : data.getGroups()) {
            float[] pos = group.getPositions();
            for (int i = 0; i + 2 < pos.length; i += 3) {
                pos[i] = (pos[i] - offX) * scale;
                pos[i + 1] = (pos[i + 1] - offY) * scale;
                pos[i + 2] = (pos[i + 2] - offZ) * scale;
            }
        }
    }
}
