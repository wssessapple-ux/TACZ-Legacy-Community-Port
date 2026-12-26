package com.tacz.legacy.client.resource.obj;

import com.tacz.legacy.client.resource.mesh.MeshGroup;
import com.tacz.legacy.client.resource.mesh.StaticMeshData;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Wavefront OBJ static mesh parser. Decodes {@code v} / {@code vt} / {@code vn} /
 * {@code f} and produces the same {@link StaticMeshData} the glTF parser emits, so the
 * shared mesh render wrapper draws both formats unchanged.
 *
 * <p>Supported subset:
 * <ul>
 *   <li>face references {@code v}, {@code v/vt}, {@code v/vt/vn}, {@code v//vn};
 *       1-based and negative (relative-to-end) indices</li>
 *   <li>polygon faces triangulated by fan split ({@code 0, k, k+1})</li>
 *   <li>missing normals are computed per-face (flat) by cross product</li>
 *   <li>missing texture coordinates default to (0, 0)</li>
 *   <li>{@code usemtl} directives split faces into material groups; the material
 *       name is carried as {@link MeshGroup#getMaterialKey()}</li>
 *   <li>{@code mtllib} sidecar material libraries are read through an optional
 *       {@link ObjTextResolver}; {@code newmtl} / {@code map_Kd} / {@code Kd} records
 *       are parsed so material names are normalized and the diffuse texture path is
 *       captured for a later texture resolver</li>
 * </ul>
 * Ignored: {@code o} / {@code g} groups, smoothing groups {@code s}, lines and points,
 * and mtl records other than the diffuse albedo above ({@code Ns} / {@code Ks} /
 * {@code Tr} / {@code illum} / bump maps ...).
 *
 * <p>Robustness: dirty numeric tokens, short coordinate lines and out-of-range indices
 * are skipped instead of aborting the whole model; explicit normals are normalized
 * and degenerate (duplicate / collinear) triangles are dropped.
 */
public final class ObjMeshParser {

    /**
     * Reads a sidecar text asset (a {@code .mtl} library) relative to the OBJ file's
     * own directory. Returning {@code null} means the library could not be opened; the
 * parser continues without it.
     */
    public interface ObjTextResolver {
        @Nullable
        String resolve(@Nonnull String relativePath);
    }

    private ObjMeshParser() {
    }

    /** Parse an OBJ without any sidecar resource lookup (no {@code .mtl} support). */
    public static StaticMeshData parse(@Nonnull String objText) {
        return parse(objText, null);
    }

    /**
     * Parse an OBJ, optionally resolving {@code mtllib} sidecar libraries through the
     * supplied resolver.
     *
     * @param objText  raw OBJ file content
     * @param resolver sidecar text lookup; may be {@code null}
     */
    public static StaticMeshData parse(@Nonnull String objText, @Nullable ObjTextResolver resolver) {
        List<float[]> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();

        Map<String, GroupBuilder> groups = new LinkedHashMap<>();
        GroupBuilder current = new GroupBuilder(null, null);
        groups.put(null, current);

        // Normalized material name -> captured material record (from .mtl libraries).
        Map<String, ObjMaterial> materials = new LinkedHashMap<>();

        for (String rawLine : objText.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String tag = parts[0].toLowerCase();
            switch (tag) {
                case "v":
                    if (parts.length > 1) {
                        positions.add(readCoord(parts, 3));
                    }
                    break;
                case "vt":
                    if (parts.length > 1) {
                        uvs.add(readCoord(parts, 2));
                    }
                    break;
                case "vn":
                    if (parts.length > 1) {
                        normals.add(readNormal(parts));
                    }
                    break;
                case "mtllib":
                    loadMaterialLibrary(normalizeName(joinFrom(parts, 1)), resolver, materials);
                    break;
                case "usemtl": {
                    String norm = normalizeName(joinFrom(parts, 1));
                    ObjMaterial mat = norm == null ? null : materials.get(norm);
                    String hint = mat == null ? null : mat.mapKd;
                    current = groups.computeIfAbsent(norm, k -> new GroupBuilder(k, hint));
                    break;
                }
                case "f":
                    addFace(parts, positions, uvs, normals, current);
                    break;
                default:
                    // o, g, s, l, bevel, curv and other directives are ignored.
                    break;
            }
        }

        boolean hasExplicitNormals = !normals.isEmpty();
        List<MeshGroup> result = new ArrayList<>();
        for (GroupBuilder group : groups.values()) {
            if (group.outIndices.isEmpty()) {
                continue;
            }
            if (!hasExplicitNormals) {
                fillFlatNormals(group.outPos, group.outNormal, group.outIndices);
            }
            result.add(new MeshGroup(
                    group.key,
                    group.textureHint,
                    toFloatArray(group.outPos, 3),
                    toFloatArray(group.outUv, 2),
                    toFloatArray(group.outNormal, 3),
                    toIntArray(group.outIndices)));
        }
        return new StaticMeshData(result);
    }

    // ---------------------------------------------------------------------
    // mtl material library
    // ---------------------------------------------------------------------

    /** Read and parse one {@code .mtl} library referenced by the OBJ, if possible. */
    private static void loadMaterialLibrary(@Nullable String fileName,
                                            @Nullable ObjTextResolver resolver,
                                            Map<String, ObjMaterial> materials) {
        if (resolver == null || fileName == null || fileName.isEmpty()) {
            return;
        }
        String mtlText = resolver.resolve(fileName);
        if (mtlText == null) {
            return;
        }
        ObjMaterial current = null;
        for (String rawLine : mtlText.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String tag = parts[0].toLowerCase();
            switch (tag) {
                case "newmtl": {
                    String name = normalizeName(joinFrom(parts, 1));
                    current = name == null ? null : materials.computeIfAbsent(name, ObjMaterial::new);
                    break;
                }
                case "map_kd": {
                    if (current != null) {
                        current.mapKd = normalizeTexturePath(firstNonOptionToken(parts));
                    }
                    break;
                }
                case "kd": {
                    if (current != null && parts.length >= 4) {
                        current.kd = new float[]{
                                safeFloat(parts[1], 0F), safeFloat(parts[2], 0F), safeFloat(parts[3], 0F)};
                    }
                    break;
                }
                default:
                    // Other mtl records are not consumed by the fixed-pipeline renderer.
                    break;
            }
        }
    }

    // ---------------------------------------------------------------------
    // coordinate / normal parsing
    // ---------------------------------------------------------------------

    /** Read {@code count} numeric components from a {@code v}/{@code vt} line; missing/non-finite ones default to 0. */
    private static float[] readCoord(String[] parts, int count) {
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = finite(parts.length > i + 1 ? safeFloat(parts[i + 1], 0.0F) : 0.0F, 0.0F);
        }
        return out;
    }

    /** Read an explicit normal, normalize it; a zero/non-finite vector becomes an up-axis placeholder. */
    private static float[] readNormal(String[] parts) {
        float x = finite(parts.length > 1 ? safeFloat(parts[1], 0.0F) : 0.0F, 0.0F);
        float y = finite(parts.length > 2 ? safeFloat(parts[2], 0.0F) : 0.0F, 0.0F);
        float z = finite(parts.length > 3 ? safeFloat(parts[3], 0.0F) : 0.0F, 0.0F);
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len > 1.0E-6F) {
            return new float[]{x / len, y / len, z / len};
        }
        // Degenerate normal: do not feed a zero vector to the renderer; use +Y as a placeholder.
        return new float[]{0.0F, 1.0F, 0.0F};
    }

    /** Keep a non-finite (NaN / ±Inf) coordinate out of the mesh, falling back to {@code fallback}. */
    private static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    // ---------------------------------------------------------------------
    // face handling
    // ---------------------------------------------------------------------

    private static void addFace(String[] parts, List<float[]> positions, List<float[]> uvs,
                                List<float[]> normals, GroupBuilder group) {
        int faceCount = parts.length - 1;
        if (faceCount < 3) {
            return;
        }

        int[][] refs = new int[faceCount][3];
        for (int i = 0; i < faceCount; i++) {
            String[] segs = parts[i + 1].split("/", -1);
            int pi = parseIndex(segs[0], positions.size());
            int ti = segs.length > 1 ? parseIndex(segs[1], uvs.size()) : -1;
            int ni = segs.length > 2 ? parseIndex(segs[2], normals.size()) : -1;
            if (pi < 0 || pi >= positions.size()) {
                return; // face references an out-of-range position index; skip it
            }
            // Out-of-range uv/normal references fall back to the default instead of aborting.
            if (ti >= uvs.size()) {
                ti = -1;
            }
            if (ni >= normals.size()) {
                ni = -1;
            }
            refs[i] = new int[]{pi, ti, ni};
        }

        // Fan triangulation: (0, 1, 2), (0, 2, 3), ... dropping degenerate triangles.
        for (int k = 1; k + 1 < faceCount; k++) {
            int[] r0 = refs[0];
            int[] rk = refs[k];
            int[] rk1 = refs[k + 1];
            if (isDegenerate(r0, rk, rk1, positions)) {
                continue;
            }
            group.outIndices.add(mergeVertex(r0, positions, uvs, normals, group));
            group.outIndices.add(mergeVertex(rk, positions, uvs, normals, group));
            group.outIndices.add(mergeVertex(rk1, positions, uvs, normals, group));
        }
    }

    /** A triangle is degenerate when two positions coincide or the three points are collinear. */
    private static boolean isDegenerate(int[] a, int[] b, int[] c, List<float[]> positions) {
        if (a[0] == b[0] || b[0] == c[0] || a[0] == c[0]) {
            return true;
        }
        float[] pa = positions.get(a[0]);
        float[] pb = positions.get(b[0]);
        float[] pc = positions.get(c[0]);
        float ux = pb[0] - pa[0];
        float uy = pb[1] - pa[1];
        float uz = pb[2] - pa[2];
        float vx = pc[0] - pa[0];
        float vy = pc[1] - pa[1];
        float vz = pc[2] - pa[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        return nx * nx + ny * ny + nz * nz <= 1.0E-12F;
    }

    private static int mergeVertex(int[] ref, List<float[]> positions, List<float[]> uvs,
                                   List<float[]> normals, GroupBuilder group) {
        int pi = ref[0];
        int ti = ref[1];
        int ni = ref[2];

        // ti / ni are -1 when absent; offset by one so the key stays non-negative.
        long key = ((long) pi << 40) | ((long) (ti + 1) << 20) | (ni + 1);
        Integer existing = group.vertexMap.get(key);
        if (existing != null) {
            return existing;
        }

        float[] p = positions.get(pi);
        group.outPos.add(p[0]);
        group.outPos.add(p[1]);
        group.outPos.add(p[2]);

        float[] uv = ti >= 0 && ti < uvs.size() ? uvs.get(ti) : new float[]{0.0F, 0.0F};
        group.outUv.add(uv[0]);
        group.outUv.add(uv[1]);

        float[] n = ni >= 0 && ni < normals.size() ? normals.get(ni) : new float[]{0.0F, 1.0F, 0.0F};
        group.outNormal.add(n[0]);
        group.outNormal.add(n[1]);
        group.outNormal.add(n[2]);

        int index = group.outPos.size() / 3 - 1;
        group.vertexMap.put(key, index);
        return index;
    }

    /** Resolve a 1-based OBJ index; negative values count back from the end. Bad tokens yield -1. */
    private static int parseIndex(String token, int count) {
        if (token == null || token.trim().isEmpty()) {
            return -1;
        }
        int value;
        try {
            value = Integer.parseInt(token.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
        if (count == 0) {
            return -1;
        }
        return value < 0 ? count + value : value - 1;
    }

    /** Compute a face normal per triangle and write it to the three vertices. */
    private static void fillFlatNormals(List<Float> pos, List<Float> normal, List<Integer> indices) {
        for (int i = 0; i + 2 < indices.size(); i += 3) {
            int a = indices.get(i);
            int b = indices.get(i + 1);
            int c = indices.get(i + 2);

            float ax = pos.get(a * 3), ay = pos.get(a * 3 + 1), az = pos.get(a * 3 + 2);
            float bx = pos.get(b * 3), by = pos.get(b * 3 + 1), bz = pos.get(b * 3 + 2);
            float cx = pos.get(c * 3), cy = pos.get(c * 3 + 1), cz = pos.get(c * 3 + 2);

            float ux = bx - ax, uy = by - ay, uz = bz - az;
            float vx = cx - ax, vy = cy - ay, vz = cz - az;

            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len <= 1.0E-6F) {
                nx = 0;
                ny = 1;
                nz = 0;
            } else {
                nx /= len;
                ny /= len;
                nz /= len;
            }

            for (int v : new int[]{a, b, c}) {
                normal.set(v * 3, nx);
                normal.set(v * 3 + 1, ny);
                normal.set(v * 3 + 2, nz);
            }
        }
    }

    // ---------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------

    /** Per-material-group accumulated vertices, indices and local vertex de-duplication. */
    private static final class GroupBuilder {
        @Nullable
        private final String key;
        @Nullable
        private String textureHint;
        private final List<Float> outPos = new ArrayList<>();
        private final List<Float> outUv = new ArrayList<>();
        private final List<Float> outNormal = new ArrayList<>();
        private final List<Integer> outIndices = new ArrayList<>();
        private final Map<Long, Integer> vertexMap = new HashMap<>();

        private GroupBuilder(@Nullable String key, @Nullable String textureHint) {
            this.key = key;
            this.textureHint = textureHint;
        }
    }

    /** Captured diffuse record for one {@code newmtl} material; consumed by a later texture resolver. */
    private static final class ObjMaterial {
        @Nonnull
        private final String name;
        @Nullable
        private String mapKd;
        @Nullable
        private float[] kd;

        private ObjMaterial(@Nonnull String name) {
            this.name = name;
        }
    }

    @Nullable
    private static String normalizeName(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (s.length() >= 2
                && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        s = s.replaceAll("\\s+", " ");
        return s.isEmpty() ? null : s;
    }

    /** Join the command arguments back into one string (material names may contain spaces). */
    @Nullable
    private static String joinFrom(String[] parts, int from) {
        if (parts.length <= from) {
            return null;
        }
        return String.join(" ", Arrays.copyOfRange(parts, from, parts.length));
    }

    /** Last token that is not a leading dash-prefixed map option; the texture name sits at the end. */
    @Nullable
    private static String firstNonOptionToken(String[] parts) {
        for (int i = parts.length - 1; i >= 1; i--) {
            if (!parts[i].startsWith("-")) {
                return parts[i];
            }
        }
        return null;
    }

    /** Normalize a diffuse texture reference: strip quotes/extension, unify slashes. */
    @Nullable
    private static String normalizeTexturePath(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (s.length() >= 2
                && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        s = s.replace('\\', '/');
        int dot = s.lastIndexOf('.');
        if (dot > 0) {
            s = s.substring(0, dot);
        }
        return s.isEmpty() ? null : s;
    }

    private static float safeFloat(String token, float fallback) {
        if (token == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(token.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static float[] toFloatArray(List<Float> list, int stride) {
        float[] result = new float[list.size()];
        for (int i = 0; i < list.size(); i++) {
            result[i] = list.get(i);
        }
        // stride is retained for symmetry with the glTF parser; vertex count = length / stride.
        if (stride != 0 && result.length % stride != 0) {
            throw new IllegalStateException("Mesh float array length not a multiple of stride " + stride);
        }
        return result;
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] result = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            result[i] = list.get(i);
        }
        return result;
    }
}
