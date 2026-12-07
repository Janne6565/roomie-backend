package com.janne6565.roomie.services.ikea;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The size of a binary glTF model, read from its JSON chunk alone: glTF requires every POSITION
 * accessor to carry min/max, so the bounding box needs no mesh decoding (IKEA's meshes are Draco
 * compressed). Each primitive's box is carried through its node transforms into scene space.
 * IKEA models are in metres with Y up, so x is width, y height and z depth.
 */
final class GlbBounds {

    /** Centimetres, as the rest of the IKEA API answers. */
    record Size(double widthCm, double depthCm, double heightCm) {}

    private static final int GLB_MAGIC = 0x46546C67; // "glTF"
    private static final int JSON_CHUNK = 0x4E4F534A; // "JSON"
    private static final int HEADER_BYTES = 12;
    private static final int CHUNK_HEADER_BYTES = 8;
    private static final int MAX_DEPTH = 64;
    private static final double CM_PER_M = 100.0;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private GlbBounds() {}

    /** Empty when the file is not a GLB or names no positions to measure. */
    static Optional<Size> of(byte[] glb) {
        if (glb == null || glb.length < HEADER_BYTES + CHUNK_HEADER_BYTES) {
            return Optional.empty();
        }
        ByteBuffer buffer = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
        int jsonLength = buffer.getInt(HEADER_BYTES);
        if (buffer.getInt(0) != GLB_MAGIC || buffer.getInt(HEADER_BYTES + 4) != JSON_CHUNK
                || jsonLength <= 0 || jsonLength > glb.length - HEADER_BYTES - CHUNK_HEADER_BYTES) {
            return Optional.empty();
        }
        try {
            JsonNode gltf = JSON.readTree(new String(glb, HEADER_BYTES + CHUNK_HEADER_BYTES, jsonLength, StandardCharsets.UTF_8));
            Box box = new Box();
            JsonNode scenes = gltf.path("scenes");
            JsonNode scene = scenes.path(gltf.path("scene").asInt(0));
            JsonNode roots = scene.path("nodes");
            for (int i = 0; i < roots.size(); i++) {
                visit(gltf, roots.get(i).asInt(-1), Matrix.IDENTITY, box, 0);
            }
            return box.isEmpty() ? Optional.empty() : Optional.of(box.size());
        } catch (JacksonException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static void visit(JsonNode gltf, int index, double[] parent, Box box, int depth) {
        JsonNode node = gltf.path("nodes").path(index);
        if (index < 0 || node.isMissingNode() || depth > MAX_DEPTH) {
            return;
        }
        double[] world = Matrix.multiply(parent, Matrix.local(node));
        if (node.has("mesh")) {
            JsonNode primitives = gltf.path("meshes").path(node.path("mesh").asInt(-1)).path("primitives");
            for (int p = 0; p < primitives.size(); p++) {
                JsonNode position = primitives.get(p).path("attributes").path("POSITION");
                JsonNode accessor = gltf.path("accessors").path(position.asInt(-1));
                addCorners(accessor.path("min"), accessor.path("max"), world, box);
            }
        }
        JsonNode children = node.path("children");
        for (int c = 0; c < children.size(); c++) {
            visit(gltf, children.get(c).asInt(-1), world, box, depth + 1);
        }
    }

    private static void addCorners(JsonNode min, JsonNode max, double[] world, Box box) {
        if (min.size() < 3 || max.size() < 3) {
            return;
        }
        for (int corner = 0; corner < 8; corner++) {
            double x = ((corner & 1) == 0 ? min : max).get(0).asDouble();
            double y = ((corner & 2) == 0 ? min : max).get(1).asDouble();
            double z = ((corner & 4) == 0 ? min : max).get(2).asDouble();
            box.add(Matrix.apply(world, x, y, z));
        }
    }

    private static final class Box {
        private final double[] min = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        private final double[] max = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};

        void add(double[] point) {
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = Math.min(min[axis], point[axis]);
                max[axis] = Math.max(max[axis], point[axis]);
            }
        }

        boolean isEmpty() {
            for (int axis = 0; axis < 3; axis++) {
                if (!Double.isFinite(max[axis] - min[axis]) || max[axis] - min[axis] <= 0) {
                    return true;
                }
            }
            return false;
        }

        Size size() {
            return new Size((max[0] - min[0]) * CM_PER_M, (max[2] - min[2]) * CM_PER_M, (max[1] - min[1]) * CM_PER_M);
        }
    }

    /** 4x4 matrices, column-major as glTF stores them. */
    static final class Matrix {
        static final double[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

        private Matrix() {}

        /** A node's own transform: its matrix, or translation x rotation x scale. */
        static double[] local(JsonNode node) {
            JsonNode matrix = node.path("matrix");
            if (matrix.size() == 16) {
                double[] m = new double[16];
                for (int i = 0; i < 16; i++) {
                    m[i] = matrix.get(i).asDouble();
                }
                return m;
            }
            double[] t = vector(node.path("translation"), 3, 0);
            double[] r = vector(node.path("rotation"), 4, 0);
            if (!node.has("rotation")) {
                r[3] = 1;
            }
            double[] s = vector(node.path("scale"), 3, 1);
            double x = r[0];
            double y = r[1];
            double z = r[2];
            double w = r[3];
            return new double[] {
                (1 - 2 * (y * y + z * z)) * s[0], 2 * (x * y + z * w) * s[0], 2 * (x * z - y * w) * s[0], 0,
                2 * (x * y - z * w) * s[1], (1 - 2 * (x * x + z * z)) * s[1], 2 * (y * z + x * w) * s[1], 0,
                2 * (x * z + y * w) * s[2], 2 * (y * z - x * w) * s[2], (1 - 2 * (x * x + y * y)) * s[2], 0,
                t[0], t[1], t[2], 1,
            };
        }

        static double[] multiply(double[] a, double[] b) {
            double[] out = new double[16];
            for (int col = 0; col < 4; col++) {
                for (int row = 0; row < 4; row++) {
                    double sum = 0;
                    for (int k = 0; k < 4; k++) {
                        sum += a[k * 4 + row] * b[col * 4 + k];
                    }
                    out[col * 4 + row] = sum;
                }
            }
            return out;
        }

        static double[] apply(double[] m, double x, double y, double z) {
            return new double[] {
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14],
            };
        }

        private static double[] vector(JsonNode values, int length, double fallback) {
            double[] v = new double[length];
            for (int i = 0; i < length; i++) {
                v[i] = values.size() == length ? values.get(i).asDouble() : fallback;
            }
            return v;
        }
    }
}
