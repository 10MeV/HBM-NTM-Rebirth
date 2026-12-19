// Waterfall Plumes for Forge. SPDX-License-Identifier: CC-BY-NC-SA-4.0
// -1 = saved opaque depth, 0 = hardware depth, 1 = Fabulous, 2 = vanilla alpha, 3 = shader transmission, 4 = depth change only.
uniform vec4 CaptureRect;
uniform float OccluderMode;
uniform sampler2D OccluderAlpha;
uniform sampler2D OccluderDepth;
uniform sampler2D BehindDepth;
ivec2 maskPixel() {
    return ivec2(gl_FragCoord.xy - CaptureRect.xy);
}

bool inCapturedArea() {
    return all(greaterThanEqual(gl_FragCoord.xy, CaptureRect.xy)) && all(lessThan(gl_FragCoord.xy, CaptureRect.zw));
}

float worldDepth(vec2 uv) {
    if (HasTransparencyLayers < 1.5) return texture(SceneDepth, uv).r;
    // Captured paths use the destination depth to retain occluders added after glass.
    float late = texture(CloudDepth, uv).r;
    if (!inCapturedArea() || late + 1.0e-7 < texture(TranslucentDepth, uv).r) return late;
    return texture(SceneDepth, uv).r;
}

float solidDepth(vec2 uv) {
    float solid = worldDepth(uv);
    if (OccluderMode > 1.5 && inCapturedArea()) {
        // Only an exact match to a depth-writing translucent face can replace the depth.
        // In particular, never punch through an opaque body in front of (or behind) a window.
        ivec2 pixel = maskPixel();
        float face = texelFetch(OccluderDepth, pixel, 0).r;
        if (abs(solid - face) < 2.0e-7 && texelFetch(OccluderAlpha, pixel, 0).r > 0.5)
            solid = texelFetch(BehindDepth, pixel, 0).r;
    }
    return solid;
}

vec3 terrainVisibility(vec2 uv, float depth) {
    if (HasTransparencyLayers < 0.5 || (HasTransparencyLayers > 1.5 && !inCapturedArea())) return vec3(1.0);
    float glass = texture(TranslucentDepth, uv).r;
    vec3 visibility = vec3(1.0);
    if (glass + 1.0e-6 < depth) {
        if (HasTransparencyLayers > 2.5) {
            // Never attenuate a fragment on the near side or one with no intervening translucent surface.
            if (glass + 1.0e-6 >= texture(SceneDepth, uv).r) return visibility;
            if (HasTransparencyLayers > 3.5) return vec3(0.5);
            // Linear transmission is applied to post-composite, display-referred emission.
            return sqrt(clamp(1.0 - texture(TranslucentColor, uv).rgb, 0.0, 1.0));
        }
        visibility *= 1.0 - texture(TranslucentColor, uv).a;
    }
    if (HasTransparencyLayers < 1.5 && texture(CloudDepth, uv).r + 1.0e-6 < depth) {
        visibility *= 1.0 - texture(CloudColor, uv).a;
    }
    return visibility;
}

vec3 transparentVisibility(vec2 uv, float depth) {
    vec3 transmission = terrainVisibility(uv, depth);
    if (OccluderMode > 0.5 && inCapturedArea()) {
        ivec2 pixel = maskPixel();
        if (texelFetch(OccluderDepth, pixel, 0).r + 1.0e-6 < depth)
            transmission *= 1.0 - texelFetch(OccluderAlpha, pixel, 0).a;
    }
    return transmission;
}

float transmittedStrength(vec2 uv, float depth) {
    return dot(transparentVisibility(uv, depth), vec3(0.2126, 0.7152, 0.0722));
}
