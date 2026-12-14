package com.juice.battery.rendering

object LiquidShaders {
    const val VERTEX_SHADER = """
        attribute vec2 a_position;
        varying vec2 v_uv;
        void main() {
            v_uv = a_position;
            gl_Position = vec4(a_position, 0.0, 1.0);
        }
    """

    const val FRAGMENT_SHADER = """
        precision highp float;
        varying vec2 v_uv;

        uniform vec2 u_resolution;
        uniform vec2 u_downDir;
        uniform vec2 u_tiltParallax;
        uniform vec3 u_liquidColor;
        uniform float u_planeOffset;
        uniform float u_flatness;
        uniform float u_waveAmplitude;
        uniform float u_wavePhase;
        uniform float u_fillFraction;
        uniform float u_vesselHalfW;
        uniform float u_vesselHalfH;
        uniform float u_vesselRadius;
        uniform int u_bubbleCount;
        uniform int u_rippleCount;
        uniform vec4 u_bubbles[48];
        uniform vec4 u_ripples[18];

        float sdRoundedBox(vec2 p, vec2 b, float r) {
            vec2 q = abs(p) - (b - r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        void main() {
            float aspect = u_resolution.x / max(1.0, u_resolution.y);
            vec2 p = vec2(v_uv.x * aspect, v_uv.y);

            vec2 halfExt = vec2(u_vesselHalfW, u_vesselHalfH);
            float bodySD = sdRoundedBox(p, halfExt, u_vesselRadius);

            vec2 capCenter = vec2(0.0, u_vesselHalfH + 0.042);
            float capSD = sdRoundedBox(p - capCenter, vec2(0.13, 0.036), 0.022);

            float bgGrad = smoothstep(-1.1, 1.1, p.y);
            vec3 bgColor = mix(vec3(0.04, 0.05, 0.08), vec3(0.09, 0.11, 0.16), bgGrad);

            float glowDist = max(0.0, bodySD);
            vec3 backGlow = u_liquidColor * exp(-glowDist * 4.5) * (0.14 + 0.14 * u_fillFraction);
            vec3 col = bgColor + backGlow;

            if (capSD < 0.0) {
                float capHighlight = smoothstep(-0.02, 0.0, -abs(p.x + 0.04));
                col = mix(vec3(0.28, 0.32, 0.38), vec3(0.55, 0.60, 0.68), capHighlight * 0.6);
            }
            float capRim = exp(-abs(capSD) * 140.0) * 0.45;
            col += vec3(0.75, 0.82, 0.90) * capRim;

            if (bodySD < 0.0) {
                vec3 cavity = vec3(0.07, 0.09, 0.13);
                float wallShadow = smoothstep(-0.08, 0.0, bodySD) * 0.35 * u_flatness;
                cavity *= (1.0 - wallShadow);
                col = mix(col, cavity, 0.92);

                // Side-view liquid
                vec2 perp = vec2(-u_downDir.y, u_downDir.x);
                float alongPerp = dot(p, perp);
                float wave = sin(alongPerp * 9.5 + u_wavePhase) * u_waveAmplitude
                           + cos(alongPerp * 16.0 - u_wavePhase * 1.35) * (u_waveAmplitude * 0.42);
                float sideDepth = dot(p, u_downDir) - (u_planeOffset + wave);
                float sideMask = smoothstep(-0.008, 0.008, sideDepth);

                // Top-down simmering pot liquid
                float depthScale = mix(0.76, 0.97, u_fillFraction);
                vec2 parallaxShift = u_tiltParallax * (1.0 - u_fillFraction) * 0.06;
                vec2 potP = (p - parallaxShift) / depthScale;
                float potSD = sdRoundedBox(potP, halfExt, u_vesselRadius);
                float potWave = sin(length(p) * 18.0 - u_wavePhase * 1.2) * (u_waveAmplitude * 0.5);
                float potMask = smoothstep(0.008, -0.008, potSD + potWave);

                float liquidMask = mix(sideMask, potMask, u_flatness);

                if (liquidMask > 0.001) {
                    float depthFactor = clamp(sideDepth * 0.85, 0.0, 1.0);
                    vec3 deepColor = u_liquidColor * 0.48;
                    vec3 midColor = u_liquidColor * 0.92;
                    vec3 brightColor = min(vec3(1.0), u_liquidColor * 1.25 + vec3(0.12));

                    vec3 liqCol = mix(midColor, deepColor, mix(depthFactor, 0.35, u_flatness));

                    if (u_flatness > 0.02) {
                        float c1 = sin(p.x * 20.0 + u_wavePhase) * cos(p.y * 20.0 - u_wavePhase * 0.8);
                        float c2 = sin((p.x + p.y) * 14.0 - u_wavePhase * 1.1);
                        float caustic = smoothstep(0.3, 0.95, (c1 + c2) * 0.5 + 0.5);
                        liqCol += u_liquidColor * caustic * 0.16 * u_flatness;
                    }

                    float sideMeniscus = exp(-abs(sideDepth) * 95.0) * (1.0 - u_flatness);
                    float potMeniscus = exp(-abs(potSD + potWave) * 85.0) * u_flatness;
                    float meniscus = sideMeniscus + potMeniscus;
                    liqCol = mix(liqCol, brightColor, clamp(meniscus * 0.75, 0.0, 1.0));

                    for (int i = 0; i < 48; ++i) {
                        if (i >= u_bubbleCount) break;
                        vec4 b = u_bubbles[i];
                        float d = length(p - b.xy);
                        if (d < b.z) {
                            float normD = d / max(0.0001, b.z);
                            float rim = smoothstep(0.45, 0.98, normD);
                            vec2 specOffset = (p - b.xy) / max(0.0001, b.z) - vec2(-0.35, 0.35);
                            float spec = exp(-dot(specOffset, specOffset) * 14.0);
                            vec3 bubbleCol = brightColor * 0.85 + vec3(0.95) * (rim * 0.38 + spec * 0.75);
                            float bAlpha = (0.35 + 0.55 * rim + 0.65 * spec) * b.w;
                            liqCol = mix(liqCol, bubbleCol, clamp(bAlpha, 0.0, 0.9));
                        }
                    }

                    for (int i = 0; i < 18; ++i) {
                        if (i >= u_rippleCount) break;
                        vec4 r = u_ripples[i];
                        float d = abs(length(p - r.xy) - r.z);
                        float ring = exp(-d * 260.0) * r.w;
                        liqCol += brightColor * ring * 0.7;
                    }

                    col = mix(col, liqCol, liquidMask);
                }

                float glassStreak = exp(-pow((p.x + u_vesselHalfW * 0.68) * 14.0, 2.0))
                                  * smoothstep(u_vesselHalfH * 0.92, 0.0, abs(p.y));
                col += vec3(0.92, 0.96, 1.0) * glassStreak * 0.14;

                float innerBevel = exp(-abs(bodySD) * 75.0) * 0.25;
                col += vec3(0.75, 0.85, 0.95) * innerBevel;
            }

            float outerRim = exp(-abs(bodySD) * 130.0) * 0.55;
            col += vec3(0.78, 0.85, 0.94) * outerRim;

            gl_FragColor = vec4(col, 1.0);
        }
    """
}
