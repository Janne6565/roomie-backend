package com.janne6565.roomie.services.ikea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GlbBoundsTest {

    @Test
    void readsWidthDepthHeightInCentimetresFromPositionBounds() {
        byte[] glb = TestGlb.box(new double[] {-0.9, 0, -0.4}, new double[] {0.9, 0.83, 0.4}, "");

        GlbBounds.Size size = GlbBounds.of(glb).orElseThrow();

        assertThat(size.widthCm()).isCloseTo(180, within(1e-6));
        assertThat(size.depthCm()).isCloseTo(80, within(1e-6));
        assertThat(size.heightCm()).isCloseTo(83, within(1e-6));
    }

    @Test
    void appliesNodeScaleAndRotation() {
        // Scaled x2, then turned 90 degrees about Y: the 1 m x 0.5 m footprint becomes 1 m wide, 2 m deep.
        double half = Math.sqrt(0.5);
        byte[] glb = TestGlb.box(new double[] {0, 0, 0}, new double[] {1, 1, 0.5},
                "\"rotation\":[0," + half + ",0," + half + "],\"scale\":[2,1,2]");

        GlbBounds.Size size = GlbBounds.of(glb).orElseThrow();

        assertThat(size.widthCm()).isCloseTo(100, within(1e-6));
        assertThat(size.depthCm()).isCloseTo(200, within(1e-6));
        assertThat(size.heightCm()).isCloseTo(100, within(1e-6));
    }

    @Test
    void combinesChildNodesWithTheirParentsTransforms() {
        byte[] glb = TestGlb.of("""
                {"scene":0,"scenes":[{"nodes":[0]}],
                 "nodes":[{"matrix":[1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1],"children":[1,2]},
                          {"mesh":0},{"mesh":0,"translation":[2,0,0]}],
                 "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}],
                 "accessors":[{"min":[0,0,0],"max":[1,1,1]}]}
                """);

        GlbBounds.Size size = GlbBounds.of(glb).orElseThrow();

        assertThat(size.widthCm()).isCloseTo(300, within(1e-6));
        assertThat(size.depthCm()).isCloseTo(100, within(1e-6));
    }

    @Test
    void isEmptyForAnythingThatIsNotAMeasurableGlb() {
        assertThat(GlbBounds.of(null)).isEmpty();
        assertThat(GlbBounds.of("not a model at all, just text".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(GlbBounds.of(TestGlb.of("{\"scenes\":[{\"nodes\":[]}]}"))).isEmpty();
        assertThat(GlbBounds.of(TestGlb.of("{broken"))).isEmpty();
        // A cycle in the node graph must end rather than overflow the stack.
        assertThat(GlbBounds.of(TestGlb.of("{\"scenes\":[{\"nodes\":[0]}],\"nodes\":[{\"children\":[0]}]}"))).isEmpty();
    }
}
