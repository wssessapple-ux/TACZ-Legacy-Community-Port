package com.tacz.legacy.client.resource.gltf;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacz.legacy.client.resource.mesh.MeshGroup;
import com.tacz.legacy.client.resource.mesh.StaticMeshData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal glTF 2.0 static mesh parser for Blockbench-exported models. Decodes
 * POSITION / NORMAL / TEXCOORD_0 attributes and triangle indices, grouping
 * primitives by their {@code material} into {@link MeshGroup material groups}.
 *
 * <p>Supported subset:
 * <ul>
 *   <li>node hierarchy: per-node translation / rotation / scale are composed
 *       into a world matrix and applied to both positions and normals</li>
 *   <li>buffer: inline base64 {@code data:} URI or sidecar file resolved by the caller</li>
 *   <li>accessor component types: FLOAT for attributes; UNSIGNED_BYTE / SHORT / INT for indices</li>
 *   <li>primitive modes: TRIANGLES, TRIANGLE_STRIP, TRIANGLE_FAN (strip/fan are triangulated)</li>
 *   <li>sparse accessors: base data read first, sparse overrides applied; out-of-range
 *       sparse indices are skipped instead of aborting the mesh</li>
 *   <li>missing normals are computed per-face (flat) by cross product</li>
 *   <li>material diffuse texture: {@code pbrMetallicRoughness.baseColorTexture} ->
 *       texture -> image URI captured as a {@link MeshGroup#getTextureHint()} hint</li>
 * </ul>
 * Skins, morph targets, texture pixel decoding and node skeletal animation are not handled.
 */
public final class GltfMeshParser {

    private static final int GL_FLOAT = 5126;
    private static final int GL_UNSIGNED_BYTE = 5121;
    private static final int GL_UNSIGNED_SHORT = 5123;
    private static final int GL_UNSIGNED_INT = 5125;

    private static final int MODE_TRIANGLES = 4;
    private static final int MODE_TRIANGLE_STRIP = 5;
    private static final int MODE_TRIANGLE_FAN = 6;

    private GltfMeshParser() {
    }

    public interface BufferResolver {
        @Nullable
        byte[] resolve(String uri) throws IOException;
    }

    public static StaticMeshData parse(String json, @Nullable BufferResolver resolver) {
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        JsonArray meshesArray = getArray(root, "meshes");
        JsonArray accessorsArray = getArray(root, "accessors");
        JsonArray bufferViewsArray = getArray(root, "bufferViews");
        JsonArray buffersArray = getArray(root, "buffers");
        JsonArray materialsArray = getArray(root, "materials");
        JsonArray texturesArray = getArray(root, "textures");
        JsonArray imagesArray = getArray(root, "images");
        JsonArray nodesArray = getArray(root, "nodes");

        List<byte[]> buffers = new ArrayList<>(buffersArray.size());
        for (JsonElement element : buffersArray) {
            buffers.add(decodeBuffer(element.getAsJsonObject(), resolver));
        }

        Map<Integer, String> materialHints = resolveMaterialHints(materialsArray, texturesArray, imagesArray);
        GroupCollector collector = new GroupCollector();

        if (nodesArray.size() > 0) {
            // Walk the scene node tree so per-node TRS composes correctly.
            List<Integer> roots = sceneRootNodes(root, nodesArray);
            Matrix4f identity = new Matrix4f();
            for (Integer nodeIndex : roots) {
                walkNode(nodeIndex, identity, nodesArray, meshesArray, collector,
                        accessorsArray, bufferViewsArray, buffers, materialsArray, materialHints);
            }
        } else {
            // No node hierarchy: fall back to the flat mesh traversal (identity transform).
            Matrix4f identity = new Matrix4f();
            for (JsonElement meshElement : meshesArray) {
                collectMesh(meshElement.getAsJsonObject(), identity, collector,
                        accessorsArray, bufferViewsArray, buffers, materialsArray, materialHints);
            }
        }

        return new StaticMeshData(collector.toGroups());
    }

    // ---------------------------------------------------------------------
    // node hierarchy
    // ---------------------------------------------------------------------

    /** Root node indices: the active scene's nodes, or every node when no scene is declared. */
    private static List<Integer> sceneRootNodes(JsonObject root, JsonArray nodesArray) {
        List<Integer> roots = new ArrayList<>();
        JsonArray scenes = getArray(root, "scenes");
        if (scenes.size() > 0) {
            int sceneIndex = optionalInt(root, "scene", 0);
            if (sceneIndex < 0 || sceneIndex >= scenes.size()) {
                sceneIndex = 0;
            }
            JsonObject scene = scenes.get(sceneIndex).getAsJsonObject();
            JsonArray sceneNodes = getArray(scene, "nodes");
            for (JsonElement n : sceneNodes) {
                roots.add(n.getAsInt());
            }
        }
        if (roots.isEmpty()) {
            for (int i = 0; i < nodesArray.size(); i++) {
                roots.add(i);
            }
        }
        return roots;
    }

    private static void walkNode(int nodeIndex, Matrix4f parentWorld, JsonArray nodesArray,
                                  JsonArray meshesArray, GroupCollector collector,
                                  JsonArray accessorsArray, JsonArray bufferViewsArray,
                                  List<byte[]> buffers, JsonArray materialsArray,
                                  Map<Integer, String> materialHints) {
        if (nodeIndex < 0 || nodeIndex >= nodesArray.size()) {
            return;
        }
        JsonObject node = nodesArray.get(nodeIndex).getAsJsonObject();

        Matrix4f local = nodeLocalMatrix(node);
        Matrix4f world = new Matrix4f(parentWorld).mul(local);

        if (node.has("mesh")) {
            int meshIndex = node.get("mesh").getAsInt();
            if (meshIndex >= 0 && meshIndex < meshesArray.size()) {
                collectMesh(meshesArray.get(meshIndex).getAsJsonObject(), world, collector,
                        accessorsArray, bufferViewsArray, buffers, materialsArray, materialHints);
            }
        }

        JsonArray children = getArray(node, "children");
        for (JsonElement child : children) {
            walkNode(child.getAsInt(), world, nodesArray, meshesArray, collector,
                    accessorsArray, bufferViewsArray, buffers, materialsArray, materialHints);
        }
    }

    /** Compose T * R * S from the node's optional translation / rotation / scale. */
    private static Matrix4f nodeLocalMatrix(JsonObject node) {
        Vector3f translation = readVec3(node, "translation", 0.0F);
        Quaternionf rotation = readQuaternion(node);
        Vector3f scale = readVec3(node, "scale", 1.0F);
        return new Matrix4f()
                .translate(translation)
                .rotate(rotation)
                .scale(scale);
    }

    // ---------------------------------------------------------------------
    // primitive collection
    // ---------------------------------------------------------------------

    private static void collectMesh(JsonObject mesh, Matrix4f world, GroupCollector collector,
                                     JsonArray accessorsArray, JsonArray bufferViewsArray,
                                     List<byte[]> buffers, JsonArray materialsArray,
                                     Map<Integer, String> materialHints) {
        JsonArray primitives = getArray(mesh, "primitives");
        for (JsonElement primitiveElement : primitives) {
            JsonObject primitive = primitiveElement.getAsJsonObject();
            try {
                collectPrimitive(primitive, world, collector, accessorsArray, bufferViewsArray,
                        buffers, materialsArray, materialHints);
            } catch (RuntimeException ignored) {
                // A single malformed primitive must not drop the whole mesh.
            }
        }
    }

    private static void collectPrimitive(JsonObject primitive, Matrix4f world, GroupCollector collector,
                                          JsonArray accessorsArray, JsonArray bufferViewsArray,
                                          List<byte[]> buffers, JsonArray materialsArray,
                                          Map<Integer, String> materialHints) {
        int mode = optionalInt(primitive, "mode", MODE_TRIANGLES);
        JsonObject attributes = primitive.getAsJsonObject("attributes");
        if (attributes == null || !attributes.has("POSITION")) {
            return;
        }

        float[] positions = readFloatAccessor(accessorsArray, bufferViewsArray, buffers,
                attributes.get("POSITION").getAsInt(), 3);
        int vertexCount = positions.length / 3;
        if (vertexCount == 0) {
            return;
        }

        float[] uvs = attributes.has("TEXCOORD_0")
                ? readFloatAccessor(accessorsArray, bufferViewsArray, buffers,
                        attributes.get("TEXCOORD_0").getAsInt(), 2)
                : new float[vertexCount * 2];

        boolean hasNormal = attributes.has("NORMAL");
        float[] normals = hasNormal
                ? readFloatAccessor(accessorsArray, bufferViewsArray, buffers,
                        attributes.get("NORMAL").getAsInt(), 3)
                : new float[vertexCount * 3];

        int[] rawIndices;
        if (primitive.has("indices")) {
            rawIndices = readIntAccessor(accessorsArray, bufferViewsArray, buffers,
                    primitive.get("indices").getAsInt());
        } else {
            rawIndices = new int[vertexCount];
            for (int i = 0; i < vertexCount; i++) {
                rawIndices[i] = i;
            }
        }

        int[] triangleIndices = triangulate(mode, rawIndices, vertexCount);
        if (triangleIndices.length == 0) {
            return;
        }

        // Apply the node world transform to positions and normals.
        transformPositions(positions, world);
        transformNormals(normals, world);
        sanitizePositions(positions);

        int materialIndex = primitive.has("material") ? primitive.get("material").getAsInt() : -1;
        String materialKey = materialKey(materialIndex, materialsArray);
        String textureHint = materialIndex >= 0 ? materialHints.get(materialIndex) : null;

        collector.add(materialKey, textureHint, positions, uvs, normals, triangleIndices, !hasNormal);
    }

    /** Expand STRIP / FAN primitives to a flat triangle index list; TRIANGLES pass through. */
    private static int[] triangulate(int mode, int[] rawIndices, int vertexCount) {
        List<Integer> triangles = new ArrayList<>();
        switch (mode) {
            case MODE_TRIANGLES:
                for (int i = 0; i + 2 < rawIndices.length; i += 3) {
                    addIndex(triangles, rawIndices[i], vertexCount);
                    addIndex(triangles, rawIndices[i + 1], vertexCount);
                    addIndex(triangles, rawIndices[i + 2], vertexCount);
                }
                break;
            case MODE_TRIANGLE_STRIP:
                for (int i = 0; i + 2 < rawIndices.length; i++) {
                    int a = rawIndices[i];
                    int b = rawIndices[i + 1];
                    int c = rawIndices[i + 2];
                    if (i % 2 == 0) {
                        stripAdd(triangles, a, b, c, vertexCount);
                    } else {
                        stripAdd(triangles, b, a, c, vertexCount);
                    }
                }
                break;
            case MODE_TRIANGLE_FAN:
                for (int i = 1; i + 1 < rawIndices.length; i++) {
                    addIndex(triangles, rawIndices[0], vertexCount);
                    addIndex(triangles, rawIndices[i], vertexCount);
                    addIndex(triangles, rawIndices[i + 1], vertexCount);
                }
                break;
            default:
                // Unsupported mode (points / lines / line strip / line fan): skip primitive.
                break;
        }
        int[] result = new int[triangles.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = triangles.get(i);
        }
        return result;
    }

    private static void stripAdd(List<Integer> out, int a, int b, int c, int vertexCount) {
        addIndex(out, a, vertexCount);
        addIndex(out, b, vertexCount);
        addIndex(out, c, vertexCount);
    }

    private static void addIndex(List<Integer> out, int index, int vertexCount) {
        if (index >= 0 && index < vertexCount) {
            out.add(index);
        }
    }

    private static void transformPositions(float[] positions, Matrix4f world) {
        Vector3f p = new Vector3f();
        for (int i = 0; i + 2 < positions.length; i += 3) {
            p.set(positions[i], positions[i + 1], positions[i + 2]);
            world.transformPosition(p);
            positions[i] = p.x;
            positions[i + 1] = p.y;
            positions[i + 2] = p.z;
        }
    }

    private static void transformNormals(float[] normals, Matrix4f world) {
        Vector3f n = new Vector3f();
        for (int i = 0; i + 2 < normals.length; i += 3) {
            n.set(normals[i], normals[i + 1], normals[i + 2]);
            world.transformDirection(n);
            if (n.lengthSquared() <= 1.0E-8F) {
                n.set(0.0F, 1.0F, 0.0F);
            } else {
                n.normalize();
            }
            normals[i] = n.x;
            normals[i + 1] = n.y;
            normals[i + 2] = n.z;
        }
    }

    /** Replace non-finite coordinates with zero so a broken vertex cannot corrupt the mesh. */
    private static void sanitizePositions(float[] positions) {
        for (int i = 0; i < positions.length; i++) {
            if (!Float.isFinite(positions[i])) {
                positions[i] = 0.0F;
            }
        }
    }

    // ---------------------------------------------------------------------
    // material -> texture hint
    // ---------------------------------------------------------------------

    /** Material key prefers the material's display name; falls back to a stable index key. */
    @Nullable
    private static String materialKey(int materialIndex, JsonArray materialsArray) {
        if (materialIndex < 0) {
            return null;
        }
        if (materialIndex >= materialsArray.size()) {
            return "material:" + materialIndex;
        }
        JsonObject material = materialsArray.get(materialIndex).getAsJsonObject();
        String name = optionalString(material, "name", "");
        return name.isEmpty() ? "material:" + materialIndex : name;
    }

    /** Map material index to the captured diffuse image URI (extension stripped), or null. */
    private static Map<Integer, String> resolveMaterialHints(JsonArray materialsArray,
                                                            JsonArray texturesArray,
                                                            JsonArray imagesArray) {
        Map<Integer, String> hints = new LinkedHashMap<>();
        for (int i = 0; i < materialsArray.size(); i++) {
            JsonObject material = materialsArray.get(i).getAsJsonObject();
            String hint = null;
            JsonObject pbr = getObject(material, "pbrMetallicRoughness");
            if (pbr != null && pbr.has("baseColorTexture")) {
                JsonObject textureRef = pbr.getAsJsonObject("baseColorTexture");
                int textureIndex = textureRef.has("index") ? textureRef.get("index").getAsInt() : -1;
                hint = imageUriHint(textureIndex, texturesArray, imagesArray);
            }
            if (hint != null) {
                hints.put(i, hint);
            }
        }
        return hints;
    }

    @Nullable
    private static String imageUriHint(int textureIndex, JsonArray texturesArray, JsonArray imagesArray) {
        if (textureIndex < 0 || textureIndex >= texturesArray.size()) {
            return null;
        }
        JsonObject texture = texturesArray.get(textureIndex).getAsJsonObject();
        if (!texture.has("source")) {
            return null;
        }
        int imageIndex = texture.get("source").getAsInt();
        if (imageIndex < 0 || imageIndex >= imagesArray.size()) {
            return null;
        }
        JsonObject image = imagesArray.get(imageIndex).getAsJsonObject();
        String uri = optionalString(image, "uri", "");
        return normalizeImageUri(uri);
    }

    /** Strip extension and normalize separators; inline data URIs cannot map to a file texture. */
    @Nullable
    private static String normalizeImageUri(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty() || s.startsWith("data:")) {
            return null;
        }
        s = s.replace('\\', '/');
        int query = s.indexOf('?');
        if (query >= 0) {
            s = s.substring(0, query);
        }
        int dot = s.lastIndexOf('.');
        int slash = s.lastIndexOf('/');
        if (dot > slash) {
            s = s.substring(0, dot);
        }
        return s.isEmpty() ? null : s;
    }

    // ---------------------------------------------------------------------
    // accessor decoding (sparse aware)
    // ---------------------------------------------------------------------

    private static byte[] decodeBuffer(JsonObject bufferObject, @Nullable BufferResolver resolver) {
        String uri = optionalString(bufferObject, "uri", "");
        if (uri.startsWith("data:")) {
            int commaIndex = uri.indexOf(',');
            if (commaIndex < 0) {
                throw new IllegalArgumentException("Invalid data URI in glTF buffer");
            }
            String metadata = uri.substring(0, commaIndex);
            String payload = uri.substring(commaIndex + 1);
            if (metadata.contains(";base64")) {
                return Base64.getDecoder().decode(payload);
            }
            return payload.getBytes(StandardCharsets.UTF_8);
        }
        if (resolver != null) {
            try {
                byte[] resolved = resolver.resolve(uri);
                if (resolved != null) {
                    return resolved;
                }
            } catch (IOException e) {
                throw new IllegalArgumentException("Failed to resolve glTF buffer URI: " + uri, e);
            }
        }
        throw new IllegalArgumentException("Unsupported glTF buffer URI: " + uri);
    }

    private static float[] readFloatAccessor(JsonArray accessorsArray, JsonArray bufferViewsArray,
                                              List<byte[]> buffers, int accessorIndex, int componentCount) {
        if (accessorIndex < 0 || accessorIndex >= accessorsArray.size()) {
            throw new IllegalArgumentException("glTF accessor index out of range: " + accessorIndex);
        }
        JsonObject accessor = accessorsArray.get(accessorIndex).getAsJsonObject();
        int componentType = accessor.get("componentType").getAsInt();
        if (componentType != GL_FLOAT) {
            throw new IllegalArgumentException("Unsupported glTF float component type: " + componentType);
        }
        int count = accessor.get("count").getAsInt();
        if (count < 0) {
            throw new IllegalArgumentException("glTF accessor count must be >= 0");
        }

        float[] result;
        if (!accessor.has("bufferView")) {
            result = new float[count * componentCount];
        } else {
            result = readViewFloats(bufferViewsArray, buffers, accessor.get("bufferView").getAsInt(),
                    optionalInt(accessor, "byteOffset", 0), count, componentCount);
        }
        applySparseFloat(accessor, bufferViewsArray, buffers, result, count, componentCount);
        return result;
    }

    private static float[] readViewFloats(JsonArray bufferViewsArray, List<byte[]> buffers,
                                          int viewIndex, int accessorOffset, int count, int componentCount) {
    JsonObject bufferView = meshView(bufferViewsArray, buffers, viewIndex);
        byte[] buffer = buffers.get(bufferView.get("buffer").getAsInt());
        int bufferViewOffset = optionalInt(bufferView, "byteOffset", 0);
        int elementSize = componentCount * 4;
        int stride = optionalInt(bufferView, "byteStride", elementSize);
        if (stride < elementSize) {
            stride = elementSize;
        }
        requireMeshRange(bufferView, bufferViewOffset, accessorOffset, count, stride, elementSize, buffer.length);

        ByteBuffer byteBuffer = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN);
        float[] result = new float[count * componentCount];
        for (int element = 0; element < count; element++) {
            int base = bufferViewOffset + accessorOffset + element * stride;
            for (int component = 0; component < componentCount; component++) {
                result[element * componentCount + component] = byteBuffer.getFloat(base + component * 4);
            }
        }
        return result;
    }

    /** Override base entries from a sparse accessor; missing/out-of-range sparse views are skipped, base data kept. */
    private static void applySparseFloat(JsonObject accessor, JsonArray bufferViewsArray, List<byte[]> buffers,
                                          float[] result, int count, int componentCount) {
        JsonElement sparseElement = accessor.get("sparse");
        if (sparseElement == null || !sparseElement.isJsonObject()) {
            return;
        }
        JsonObject sparse = sparseElement.getAsJsonObject();
        int sparseCount = optionalInt(sparse, "count", 0);
        if (sparseCount <= 0 || sparseCount > count) {
            return;
        }
        JsonObject indicesObject = getObject(sparse, "indices");
        JsonObject valuesObject = getObject(sparse, "values");
        if (indicesObject == null || valuesObject == null || !valuesObject.has("bufferView")) {
            return;
        }
        long[] sparseIndices = readSparseIndices(bufferViewsArray, buffers, indicesObject, sparseCount);
        float[] sparseValues;
        try {
            sparseValues = readViewFloats(bufferViewsArray, buffers,
                    valuesObject.get("bufferView").getAsInt(), optionalInt(valuesObject, "byteOffset", 0),
                    sparseCount, componentCount);
        } catch (RuntimeException ignored) {
            // Missing/out-of-range sparse view: keep base data, skip the override.
            sparseValues = new float[0];
        }
        for (int k = 0; k < sparseCount && k < sparseIndices.length && k < sparseValues.length; k++) {
            int index = (int) sparseIndices[k];
            if (index < 0 || index >= count) {
                continue;
            }
            System.arraycopy(sparseValues, k * componentCount, result, index * componentCount, componentCount);
        }
    }

    private static int[] readIntAccessor(JsonArray accessorsArray, JsonArray bufferViewsArray,
                                          List<byte[]> buffers, int accessorIndex) {
        if (accessorIndex < 0 || accessorIndex >= accessorsArray.size()) {
            throw new IllegalArgumentException("glTF accessor index out of range: " + accessorIndex);
        }
        JsonObject accessor = accessorsArray.get(accessorIndex).getAsJsonObject();
        int componentType = accessor.get("componentType").getAsInt();
        int count = accessor.get("count").getAsInt();
        if (count < 0) {
            throw new IllegalArgumentException("glTF accessor count must be >= 0");
        }

        int[] result;
        if (!accessor.has("bufferView")) {
            result = new int[count];
            for (int i = 0; i < count; i++) {
                result[i] = i;
            }
        } else {
            result = readViewInts(bufferViewsArray, buffers, accessor, count, componentType);
        }
        applySparseInt(accessor, bufferViewsArray, buffers, result, count);
        return result;
    }

    private static int[] readViewInts(JsonArray bufferViewsArray, List<byte[]> buffers,
                                       JsonObject accessor, int count, int componentType) {
        JsonObject bufferView = meshView(bufferViewsArray, buffers, accessor.get("bufferView").getAsInt());
        byte[] buffer = buffers.get(bufferView.get("buffer").getAsInt());
        int accessorOffset = optionalInt(accessor, "byteOffset", 0);
        int bufferViewOffset = optionalInt(bufferView, "byteOffset", 0);
        int stride;
        int bytesPerIndex;
        switch (componentType) {
            case GL_UNSIGNED_BYTE:
                bytesPerIndex = 1;
                stride = optionalInt(bufferView, "byteStride", 1);
                break;
            case GL_UNSIGNED_SHORT:
                bytesPerIndex = 2;
                stride = optionalInt(bufferView, "byteStride", 2);
                break;
            case GL_UNSIGNED_INT:
                bytesPerIndex = 4;
                stride = optionalInt(bufferView, "byteStride", 4);
                break;
            default:
                throw new IllegalArgumentException("Unsupported glTF index component type: " + componentType);
        }
        if (stride < bytesPerIndex) {
            stride = bytesPerIndex;
        }
        requireMeshRange(bufferView, bufferViewOffset, accessorOffset, count, stride, bytesPerIndex, buffer.length);

        ByteBuffer byteBuffer = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN);
        int[] result = new int[count];
        for (int i = 0; i < count; i++) {
            int base = bufferViewOffset + accessorOffset + i * stride;
            switch (componentType) {
                case GL_UNSIGNED_BYTE:
                    result[i] = byteBuffer.get(base) & 0xFF;
                    break;
                case GL_UNSIGNED_SHORT:
                    result[i] = byteBuffer.getShort(base) & 0xFFFF;
                    break;
                default:
                    result[i] = byteBuffer.getInt(base);
                    break;
            }
        }
        return result;
    }

    private static void applySparseInt(JsonObject accessor, JsonArray bufferViewsArray, List<byte[]> buffers,
                                        int[] result, int count) {
        JsonElement sparseElement = accessor.get("sparse");
        if (sparseElement == null || !sparseElement.isJsonObject()) {
            return;
        }
        JsonObject sparse = sparseElement.getAsJsonObject();
        int sparseCount = optionalInt(sparse, "count", 0);
        if (sparseCount <= 0 || sparseCount > count) {
            return;
        }
        JsonObject indicesObject = getObject(sparse, "indices");
        JsonObject valuesObject = getObject(sparse, "values");
        if (indicesObject == null || valuesObject == null) {
            return;
        }
        long[] sparseIndices = readSparseIndices(bufferViewsArray, buffers, indicesObject, sparseCount);
        int valuesType = valuesObject.has("componentType") ? valuesObject.get("componentType").getAsInt() : GL_UNSIGNED_INT;
        int[] sparseValues;
        try {
            sparseValues = readViewInts(bufferViewsArray, buffers, valuesObject, sparseCount, valuesType);
        } catch (RuntimeException ignored) {
            sparseValues = new int[0];
        }
        for (int k = 0; k < sparseCount && k < sparseIndices.length && k < sparseValues.length; k++) {
            int index = (int) sparseIndices[k];
            if (index >= 0 && index < result.length) {
                result[index] = sparseValues[k];
            }
        }
    }

    private static long[] readSparseIndices(JsonArray bufferViewsArray, List<byte[]> buffers,
                                             JsonObject indicesObject, int count) {
        if (!indicesObject.has("componentType") || !indicesObject.has("bufferView")) {
            return new long[0];
        }
        int indicesType = indicesObject.get("componentType").getAsInt();
        int indexSize;
        switch (indicesType) {
            case GL_UNSIGNED_BYTE:
                indexSize = 1;
                break;
            case GL_UNSIGNED_SHORT:
                indexSize = 2;
                break;
            case GL_UNSIGNED_INT:
                indexSize = 4;
                break;
            default:
                throw new IllegalArgumentException("Unsupported glTF sparse index component type: " + indicesType);
        }
        int viewIndex = indicesObject.get("bufferView").getAsInt();
        int offset = optionalInt(indicesObject, "byteOffset", 0);
        if (viewIndex < 0 || viewIndex >= bufferViewsArray.size()) {
            return new long[0];
        }
        JsonObject view = bufferViewsArray.get(viewIndex).getAsJsonObject();
        int bufferIndex = view.get("buffer").getAsInt();
        if (bufferIndex < 0 || bufferIndex >= buffers.size()) {
            return new long[0];
        }
        byte[] buffer = buffers.get(bufferIndex);
        int viewOffset = optionalInt(view, "byteOffset", 0);
        int length = count * indexSize;
        if (viewOffset + offset + length > buffer.length) {
            return new long[0];
        }
        ByteBuffer bytes = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN);
        long[] indices = new long[count];
        int base = viewOffset + offset;
        for (int i = 0; i < count; i++) {
            int elementBase = base + i * indexSize;
            switch (indexSize) {
                case 1:
                    indices[i] = bytes.get(elementBase) & 0xFFL;
                    break;
                case 2:
                    indices[i] = bytes.getShort(elementBase) & 0xFFFFL;
                    break;
                default:
                    indices[i] = bytes.getInt(elementBase) & 0xFFFFFFFFL;
                    break;
            }
        }
        return indices;
    }

    // ---------------------------------------------------------------------
    // bufferView / range helpers
    // ---------------------------------------------------------------------

    private static JsonObject meshView(JsonArray bufferViewsArray, List<byte[]> buffers, int viewIndex) {
        if (viewIndex < 0 || viewIndex >= bufferViewsArray.size()) {
            throw new IllegalArgumentException("glTF accessor references missing bufferView: " + viewIndex);
        }
        JsonObject bufferView = bufferViewsArray.get(viewIndex).getAsJsonObject();
        int bufferIndex = bufferView.get("buffer").getAsInt();
        if (bufferIndex < 0 || bufferIndex >= buffers.size()) {
            throw new IllegalArgumentException("glTF bufferView references missing buffer: " + bufferIndex);
        }
        return bufferView;
    }

    /** Validate accessor byte range against both the buffer and the bufferView byteLength. */
    private static void requireMeshRange(JsonObject bufferView, int viewOffset, int accessorOffset,
                                          int count, int stride, int elementSize, int bufferLength) {
        if (viewOffset < 0 || accessorOffset < 0) {
            throw new IllegalArgumentException("glTF accessor byteOffset must be >= 0");
        }
        if (count > 0) {
            long lastEnd = (long) viewOffset + accessorOffset + (long) (count - 1) * stride + elementSize;
            if (lastEnd > bufferLength) {
                throw new IllegalArgumentException("glTF accessor reads past buffer end");
            }
            if (bufferView.has("byteLength")) {
                int viewLength = bufferView.get("byteLength").getAsInt();
                long viewEnd = (long) accessorOffset + (long) (count - 1) * stride + elementSize;
                if (viewEnd > viewLength) {
                    throw new IllegalArgumentException("glTF accessor reads past bufferView byteLength");
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // small accessors
    // ---------------------------------------------------------------------

    private static JsonArray getArray(JsonObject object, String key) {
        JsonArray array = object.getAsJsonArray(key);
        return array == null ? new JsonArray() : array;
    }

    @Nullable
    private static JsonObject getObject(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element == null || element.isJsonNull() ? null : element.getAsJsonObject();
    }

    private static String optionalString(JsonObject object, String key, String fallback) {
        JsonElement element = object.get(key);
        return element == null || element.isJsonNull() ? fallback : element.getAsString();
    }

    private static int optionalInt(JsonObject object, String key, int fallback) {
        JsonElement element = object.get(key);
        return element == null || element.isJsonNull() ? fallback : element.getAsInt();
    }

    private static Vector3f readVec3(JsonObject node, String key, float defaultValue) {
        JsonArray array = node.getAsJsonArray(key);
        if (array == null || array.size() < 3) {
            return new Vector3f(defaultValue, defaultValue, defaultValue);
        }
        return new Vector3f(safeFloat(array.get(0)), safeFloat(array.get(1)), safeFloat(array.get(2)));
    }

    private static Quaternionf readQuaternion(JsonObject node) {
        JsonArray array = node.getAsJsonArray("rotation");
        if (array == null || array.size() < 4) {
            return new Quaternionf(0.0F, 0.0F, 0.0F, 1.0F);
        }
        Quaternionf q = new Quaternionf(safeFloat(array.get(0)), safeFloat(array.get(1)),
                safeFloat(array.get(2)), safeFloat(array.get(3)));
        if (q.lengthSquared() <= 1.0E-8F) {
            return new Quaternionf(0.0F, 0.0F, 0.0F, 1.0F);
        }
        return q.normalize();
    }

    private static float safeFloat(JsonElement element) {
        try {
            return element.getAsFloat();
        } catch (RuntimeException e) {
            return 0.0F;
        }
    }

    // ---------------------------------------------------------------------
    // group accumulation
    // ---------------------------------------------------------------------

    /** Per-material-group accumulated primitive segments. */
    private static final class GroupCollector {
        private final Map<String, GroupBuilder> groups = new LinkedHashMap<>();

        void add(@Nullable String materialKey, @Nullable String textureHint,
                 float[] positions, float[] uvs, float[] normals, int[] indices, boolean needsNormal) {
            String key = materialKey == null ? "\u0000default" : materialKey;
            GroupBuilder group = groups.computeIfAbsent(key, k -> new GroupBuilder(materialKey, textureHint));
            group.partsPos.add(positions);
            group.partsUv.add(uvs);
            group.partsNormal.add(normals);
            group.partsIndex.add(indices);
            group.needsNormal.add(needsNormal);
            group.vertexOffset += positions.length / 3;
        }

        List<MeshGroup> toGroups() {
            List<MeshGroup> result = new ArrayList<>();
            for (GroupBuilder group : groups.values()) {
                if (group.partsIndex.isEmpty()) {
                    continue;
                }
                float[] mergedPositions = concatFloat(group.partsPos, 3 * group.vertexOffset);
                float[] mergedUvs = concatFloat(group.partsUv, 2 * group.vertexOffset);
                float[] mergedNormals = concatFloat(group.partsNormal, 3 * group.vertexOffset);
                int[] mergedIndices = concatInt(group.partsIndex);
                fillFlatNormals(mergedPositions, mergedNormals, group.partsIndex, group.needsNormal);
                result.add(new MeshGroup(group.key, group.textureHint,
                        mergedPositions, mergedUvs, mergedNormals, mergedIndices));
            }
            return result;
        }
    }

    /** Per-material-group accumulated primitive segments. */
    private static final class GroupBuilder {
        @Nullable
        private final String key;
        @Nullable
        private final String textureHint;
        private final List<float[]> partsPos = new ArrayList<>();
        private final List<float[]> partsUv = new ArrayList<>();
        private final List<float[]> partsNormal = new ArrayList<>();
        private final List<int[]> partsIndex = new ArrayList<>();
        private final List<Boolean> needsNormal = new ArrayList<>();
        private int vertexOffset = 0;

        private GroupBuilder(@Nullable String key, @Nullable String textureHint) {
            this.key = key;
            this.textureHint = textureHint;
        }
    }

    /** Compute a face normal per triangle and write it to the three vertices when the source lacked normals. */
    private static void fillFlatNormals(float[] positions, float[] normals,
                                        List<int[]> segments, List<Boolean> needsNormals) {
        for (int s = 0; s < segments.size(); s++) {
            if (!Boolean.TRUE.equals(needsNormals.get(s))) {
                continue;
            }
            int[] indices = segments.get(s);
            for (int i = 0; i + 2 < indices.length; i += 3) {
                int a = indices[i];
                int b = indices[i + 1];
                int c = indices[i + 2];

                float ax = positions[a * 3], ay = positions[a * 3 + 1], az = positions[a * 3 + 2];
                float bx = positions[b * 3], by = positions[b * 3 + 1], bz = positions[b * 3 + 2];
                float cx = positions[c * 3], cy = positions[c * 3 + 1], cz = positions[c * 3 + 2];

                float ux = bx - ax, uy = by - ay, uz = bz - az;
                float vx = cx - ax, vy = cy - ay, vz = cz - az;

                float nx = uy * vz - uz * vy;
                float ny = uz * vx - ux * vz;
                float nz = ux * vy - uy * vx;
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (len <= 1.0E-6F) {
                    nx = 0; ny = 1; nz = 0;
                } else {
                    nx /= len; ny /= len; nz /= len;
                }

                for (int v : new int[]{a, b, c}) {
                    normals[v * 3] = nx;
                    normals[v * 3 + 1] = ny;
                    normals[v * 3 + 2] = nz;
                }
            }
        }
    }

    private static float[] concatFloat(List<float[]> parts, int totalLength) {
        float[] result = new float[totalLength];
        int offset = 0;
        for (float[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }

    private static int[] concatInt(List<int[]> parts) {
        int total = 0;
        for (int[] part : parts) {
            total += part.length;
        }
        int[] result = new int[total];
        int offset = 0;
        for (int[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }
}
