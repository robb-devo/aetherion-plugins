#ifndef AE_TAA
#define AE_TAA 1
/*  Temporal anti-aliasing: every frame the whole picture is shifted by a sub-pixel amount (8-step Halton pattern);
    composite_taa blends it with the reprojected history. Smooth edges, calm foliage, and the noise of soft shadows,
    ambient occlusion and fog resolves over a few frames.                                                         */

const vec2 HALTON8[8] = vec2[8](vec2(0.5, 0.333333), vec2(0.25, 0.666667), vec2(0.75, 0.111111), vec2(0.125, 0.444444),
                               vec2(0.625, 0.777778), vec2(0.375, 0.222222), vec2(0.875, 0.555556), vec2(0.0625, 0.888889));

/* offset in clip space (multiply by w) */
vec2 taaOffset() {
    #if AA_MODE == 2
        return (HALTON8[frameCounter & 7] - 0.5) * 2.0 / vec2(viewWidth, viewHeight);
    #else
        return vec2(0.0);
    #endif
}

#endif
