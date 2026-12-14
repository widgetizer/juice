#include <metal_stdlib>
using namespace metal;

struct VertexOut {
    float4 position [[position]];
    float2 uv;
};

struct BubbleData {
    float2 pos;
    float radius;
    float opacity;
};

struct RippleData {
    float2 center;
    float radius;
    float alpha;
};

struct LiquidUniforms {
    float2 resolution;
    float2 downDir;
    float2 tiltParallax;
    float3 liquidColor;
    float planeOffset;
    float flatness;
    float waveAmplitude;
    float wavePhase;
    float fillFraction;
    float vesselHalfW;
    float vesselHalfH;
    float vesselRadius;
    int bubbleCount;
    int rippleCount;
    BubbleData bubbles[48];
    RippleData ripples[18];
};

vertex VertexOut liquidVertex(uint vertexID [[vertex_id]]) {
    float2 positions[4] = {
        float2(-1.0, -1.0),
        float2( 1.0, -1.0),
        float2(-1.0,  1.0),
        float2( 1.0,  1.0)
    };
    VertexOut out;
    out.position = float4(positions[vertexID], 0.0, 1.0);
    out.uv = positions[vertexID];
    return out;
}

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - (b - r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

fragment float4 liquidFragment(VertexOut in [[stage_in]],
                               constant LiquidUniforms &u [[buffer(0)]]) {
    // Aspect-corrected vessel coordinates where y in [-1, 1] roughly
    float aspect = u.resolution.x / max(1.0, u.resolution.y);
    float2 p = float2(in.uv.x * aspect, in.uv.y);

    // Slight perspective scale when flat (simmering pot)
    float2 halfExt = float2(u.vesselHalfW, u.vesselHalfH);
    float bodySD = sdRoundedBox(p, halfExt, u.vesselRadius);

    // Battery terminal cap at top
    float2 capCenter = float2(0.0, u.vesselHalfH + 0.042);
    float capSD = sdRoundedBox(p - capCenter, float2(0.13, 0.036), 0.022);

    // Background gradient
    float bgGrad = smoothstep(-1.1, 1.1, p.y);
    float3 bgColor = mix(float3(0.04, 0.05, 0.08), float3(0.09, 0.11, 0.16), bgGrad);

    // Soft ambient glow behind vessel tinted by liquid color
    float glowDist = max(0.0, bodySD);
    float3 backGlow = u.liquidColor * exp(-glowDist * 4.5) * (0.14 + 0.14 * u.fillFraction);
    float3 col = bgColor + backGlow;

    // Terminal cap glass
    if (capSD < 0.0) {
        float capHighlight = smoothstep(-0.02, 0.0, -abs(p.x + 0.04));
        col = mix(float3(0.28, 0.32, 0.38), float3(0.55, 0.60, 0.68), capHighlight * 0.6);
    }
    float capRim = exp(-abs(capSD) * 140.0) * 0.45;
    col += float3(0.75, 0.82, 0.90) * capRim;

    // Inside transparent battery vessel
    if (bodySD < 0.0) {
        // Interior glass cavity
        float3 cavity = float3(0.07, 0.09, 0.13);
        // Subtle 2.5D inner wall shading when flat
        float wallShadow = smoothstep(-0.08, 0.0, bodySD) * 0.35 * u.flatness;
        cavity *= (1.0 - wallShadow);
        col = mix(col, cavity, 0.92);

        // --- SIDE-VIEW LIQUID ---
        float2 perp = float2(-u.downDir.y, u.downDir.x);
        float alongPerp = dot(p, perp);
        float wave = sin(alongPerp * 9.5 + u.wavePhase) * u.waveAmplitude
                   + cos(alongPerp * 16.0 - u.wavePhase * 1.35) * (u.waveAmplitude * 0.42);
        float sideDepth = dot(p, u.downDir) - (u.planeOffset + wave);
        float sideMask = smoothstep(-0.008, 0.008, sideDepth);

        // --- TOP-DOWN SIMMERING POT LIQUID ---
        // Depth scale: at 100% fill, surface is near glass rim; at low fill, recessed inward
        float depthScale = mix(0.76, 0.97, u.fillFraction);
        float2 parallaxShift = u.tiltParallax * (1.0 - u.fillFraction) * 0.06;
        float2 potP = (p - parallaxShift) / depthScale;
        float potSD = sdRoundedBox(potP, halfExt, u.vesselRadius);
        float potWave = sin(length(p) * 18.0 - u.wavePhase * 1.2) * (u.waveAmplitude * 0.5);
        float potMask = smoothstep(0.008, -0.008, potSD + potWave);

        // Smoothly blend side-view and top-down liquid masks
        float liquidMask = mix(sideMask, potMask, u.flatness);

        if (liquidMask > 0.001) {
            // Rich 2.5D liquid shading
            float depthFactor = clamp(sideDepth * 0.85, 0.0, 1.0);
            float3 deepColor = u.liquidColor * 0.48;
            float3 midColor = u.liquidColor * 0.92;
            float3 brightColor = min(float3(1.0), u.liquidColor * 1.25 + float3(0.12));

            float3 liqCol = mix(midColor, deepColor, mix(depthFactor, 0.35, u.flatness));

            // Simmering caustics in top-down view
            if (u.flatness > 0.02) {
                float c1 = sin(p.x * 20.0 + u.wavePhase) * cos(p.y * 20.0 - u.wavePhase * 0.8);
                float c2 = sin((p.x + p.y) * 14.0 - u.wavePhase * 1.1);
                float caustic = smoothstep(0.3, 0.95, (c1 + c2) * 0.5 + 0.5);
                liqCol += u.liquidColor * caustic * 0.16 * u.flatness;
            }

            // Meniscus highlight along the liquid surface
            float sideMeniscus = exp(-abs(sideDepth) * 95.0) * (1.0 - u.flatness);
            float potMeniscus = exp(-abs(potSD + potWave) * 85.0) * u.flatness;
            float meniscus = sideMeniscus + potMeniscus;
            liqCol = mix(liqCol, brightColor, clamp(meniscus * 0.75, 0.0, 1.0));

            // Render bubbles strictly inside liquid
            for (int i = 0; i < u.bubbleCount && i < 48; ++i) {
                BubbleData b = u.bubbles[i];
                float d = length(p - b.pos);
                if (d < b.radius) {
                    float normD = d / max(0.0001, b.radius);
                    // 2.5D spherical rim + top-left specular dot
                    float rim = smoothstep(0.45, 0.98, normD);
                    float2 specOffset = (p - b.pos) / max(0.0001, b.radius) - float2(-0.35, 0.35);
                    float spec = exp(-dot(specOffset, specOffset) * 14.0);
                    float3 bubbleCol = brightColor * 0.85 + float3(0.95) * (rim * 0.38 + spec * 0.75);
                    float bAlpha = (0.35 + 0.55 * rim + 0.65 * spec) * b.opacity;
                    liqCol = mix(liqCol, bubbleCol, clamp(bAlpha, 0.0, 0.9));
                }
            }

            // Render expanding circular surface ripples (flat / intermediate mode)
            for (int i = 0; i < u.rippleCount && i < 18; ++i) {
                RippleData r = u.ripples[i];
                float d = abs(length(p - r.center) - r.radius);
                float ring = exp(-d * 260.0) * r.alpha;
                liqCol += brightColor * ring * 0.7;
            }

            col = mix(col, liqCol, liquidMask);
        }

        // Glass specular reflection streak on left side of vessel
        float glassStreak = exp(-pow((p.x + u.vesselHalfW * 0.68) * 14.0, 2.0))
                          * smoothstep(u.vesselHalfH * 0.92, 0.0, abs(p.y));
        col += float3(0.92, 0.96, 1.0) * glassStreak * 0.14;

        // Subtle inner glass edge bevel
        float innerBevel = exp(-abs(bodySD) * 75.0) * 0.25;
        col += float3(0.75, 0.85, 0.95) * innerBevel;
    }

    // Crisp outer glass vessel rim
    float outerRim = exp(-abs(bodySD) * 130.0) * 0.55;
    col += float3(0.78, 0.85, 0.94) * outerRim;

    return float4(col, 1.0);
}
