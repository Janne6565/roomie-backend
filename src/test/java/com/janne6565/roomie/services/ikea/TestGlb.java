package com.janne6565.roomie.services.ikea;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** A GLB with only a JSON chunk: enough for bounds, which never read the binary chunk. */
final class TestGlb {

    private TestGlb() {}

    static byte[] of(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        int padded = (body.length + 3) & ~3;
        ByteBuffer buffer = ByteBuffer.allocate(12 + 8 + padded).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0x46546C67).putInt(2).putInt(12 + 8 + padded);
        buffer.putInt(padded).putInt(0x4E4F534A).put(body);
        while (buffer.hasRemaining()) {
            buffer.put((byte) ' ');
        }
        return buffer.array();
    }

    /** One mesh of the given box in metres, under a node with the given extra JSON (transforms). */
    static byte[] box(double[] min, double[] max, String nodeExtras) {
        return of("""
                {"asset":{"version":"2.0"},"scene":0,"scenes":[{"nodes":[0]}],
                 "nodes":[{"mesh":0%s}],
                 "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}],
                 "accessors":[{"min":[%s,%s,%s],"max":[%s,%s,%s]}]}
                """.formatted(nodeExtras.isEmpty() ? "" : "," + nodeExtras,
                min[0], min[1], min[2], max[0], max[1], max[2]));
    }
}
