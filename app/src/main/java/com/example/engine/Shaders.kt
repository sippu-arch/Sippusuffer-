package com.example.engine

object Shaders {

    private const val FOG_GLSL = """
        vec3 applyCyberFog(vec3 color, vec3 worldPos, vec3 camPos, float fogEnabled, float time, vec3 fogColA, vec3 fogColB) {
            float dist = length(worldPos - camPos);
            float heightFade = exp(-max(worldPos.y, 0.0) * 0.013);
            float fogFactor = 1.0 - exp(-pow(max(dist * 0.0046, 0.0001), 1.42));
            fogFactor = clamp(fogFactor * mix(0.28, 1.0, fogEnabled), 0.0, 0.97);
            vec3 viewDir = normalize(worldPos - camPos);
            float glowA = pow(max(dot(viewDir, normalize(vec3(-0.22, 0.09, -1.0))), 0.0), 2.8);
            float glowB = pow(max(dot(viewDir, normalize(vec3(0.45, 0.14, -1.0))), 0.0), 3.6);
            vec3 horizon = mix(fogColA, fogColB, 0.35 * glowB)
                         + fogColA * heightFade * (0.40 + 0.55 * glowA)
                         + fogColB * heightFade * glowB * 0.65;
            return mix(color, horizon, fogFactor);
        }
    """

    const val SKY_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        out vec2 vUv;
        void main() {
            vUv = aPos.xy * 0.5 + 0.5;
            gl_Position = vec4(aPos.xy, 0.9999, 1.0);
        }
    """

    const val SKY_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        uniform mat4 uInvVP;
        uniform float uTime;
        uniform float uVolumetric;
        uniform float uBiome; // 0=City, 1=Mountain, 2=Jungle, 3=Desert
        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        void main() {
            vec4 farP = uInvVP * vec4(vUv * 2.0 - 1.0, 1.0, 1.0);
            vec3 dir = normalize(farP.xyz / farP.w);
            float elev = clamp(abs(dir.y), 0.0, 1.0);
            float hor = pow(max(1.0 - elev, 0.0001), 3.8);
            float azimuth = atan(dir.x, -dir.z);

            vec3 col;
            if (uBiome < 0.5) {
                // CITY: Midnight obsidian + electric cyan/orange bounce + searchlights
                col = mix(vec3(0.018, 0.048, 0.095), vec3(0.008, 0.014, 0.032), smoothstep(0.0, 0.58, elev));
                float cyanBand = 0.55 + 0.45 * sin(azimuth * 2.1 + 0.4);
                float orangeBand = 0.55 + 0.45 * cos(azimuth * 1.7 - 0.8);
                col += vec3(0.02, 0.34, 0.48) * hor * cyanBand * (0.45 + 0.75 * uVolumetric);
                col += vec3(0.38, 0.14, 0.04) * hor * orangeBand * (0.35 + 0.65 * uVolumetric);
                if (uVolumetric > 0.5) {
                    float b1 = pow(max(0.0, cos(azimuth - sin(uTime * 0.37) * 0.55 - 0.35)), 65.0) * smoothstep(0.0, 0.15, elev);
                    float b2 = pow(max(0.0, cos(azimuth + sin(uTime * 0.29 + 1.2) * 0.50 + 0.42)), 80.0) * smoothstep(0.0, 0.15, elev);
                    col += vec3(0.08, 0.72, 0.95) * b1 * 0.75 * (1.0 - elev * 0.65);
                    col += vec3(0.95, 0.42, 0.12) * b2 * 0.55 * (1.0 - elev * 0.65);
                }
            } else if (uBiome < 1.5) {
                // MOUNTAIN (PAHAD): Crisp alpine dusk sapphire + ice-cyan aurora ribbons!
                col = mix(vec3(0.08, 0.22, 0.42), vec3(0.015, 0.04, 0.11), smoothstep(0.0, 0.65, elev));
                col += vec3(0.28, 0.62, 0.88) * hor * (0.55 + 0.45 * uVolumetric);
                float aurora = sin(azimuth * 3.8 + uTime * 0.35 + elev * 6.5) * 0.5 + 0.5;
                float aMask = smoothstep(0.18, 0.48, elev) * (1.0 - smoothstep(0.55, 0.85, elev)) * pow(aurora, 3.0);
                col += mix(vec3(0.05, 0.85, 0.78), vec3(0.24, 0.56, 1.0), sin(azimuth + uTime * 0.2) * 0.5 + 0.5) * aMask * 0.42;
                // Crisp alpine stars
                float star = step(0.9965, hash21(floor(dir.xz / (elev + 0.15) * 180.0))) * smoothstep(0.18, 0.5, elev);
                col += vec3(0.8, 0.92, 1.0) * star * 0.9;
            } else if (uBiome < 2.5) {
                // JUNGLE (JANGAL): Humid emerald-teal twilight + golden sunlit canopy mist!
                col = mix(vec3(0.05, 0.24, 0.18), vec3(0.01, 0.055, 0.045), smoothstep(0.0, 0.60, elev));
                col += vec3(0.22, 0.68, 0.34) * hor * 0.62;
                col += vec3(0.88, 0.62, 0.20) * hor * pow(max(0.0, cos(azimuth * 1.4 - 0.3)), 4.0) * (0.4 + 0.5 * uVolumetric);
            } else {
                // DESERT (RET): Dramatic golden-orange sunset + blazing low desert sun disc!
                col = mix(vec3(0.68, 0.24, 0.07), vec3(0.09, 0.06, 0.16), smoothstep(0.0, 0.62, elev));
                col += vec3(1.15, 0.56, 0.14) * hor * 0.78;
                vec3 sunDir = normalize(vec3(0.08, 0.14, -1.0));
                float sunDot = max(dot(dir, sunDir), 0.0);
                col += vec3(1.6, 0.75, 0.24) * pow(sunDot, 12.0) * 0.65;
                col += vec3(2.8, 1.85, 0.95) * smoothstep(0.9965, 0.9988, sunDot);
            }

            // Moving atmospheric clouds catching biome horizon light
            if (elev > 0.015) {
                vec2 cloudUv = dir.xz / (elev + 0.20) * 1.35 + vec2(0.0, uTime * 0.018);
                float c = noise(cloudUv) * 0.6 + noise(cloudUv * 2.3 + vec2(uTime * 0.01, 1.3)) * 0.4;
                float cloudMask = smoothstep(0.42, 0.82, c) * smoothstep(0.015, 0.22, elev) * (1.0 - smoothstep(0.6, 0.95, elev));
                vec3 cloudLit = (uBiome > 2.5) ? vec3(0.95, 0.44, 0.18)
                              : (uBiome > 1.5) ? vec3(0.14, 0.42, 0.28)
                              : (uBiome > 0.5) ? vec3(0.24, 0.44, 0.68)
                              : vec3(0.08, 0.16, 0.26);
                col = mix(col, cloudLit, cloudMask * 0.58);
            }

            fragColor = vec4(col, 1.0);
        }
    """

    const val PBR_CAR_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uVP;
        uniform mat4 uModel;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;

        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vUv = aUv;
            gl_Position = uVP * world;
        }
    """

    const val PBR_CAR_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;

        uniform vec3 uCamPos;
        uniform vec3 uBaseColor;
        uniform float uMetallic;
        uniform float uRoughness;
        uniform float uClearcoat;
        uniform float uEmissive;
        uniform float uUseTex;
        uniform float uPbrEnabled;
        uniform float uVolumetric;
        uniform float uTime;
        uniform float uClipY;
        uniform vec3 uKeyLightDir;
        uniform vec3 uCarPos;
        uniform vec3 uFogA;
        uniform vec3 uFogB;
        uniform sampler2D uAlbedoTex;

        out vec4 fragColor;

        const float PI = 3.14159265;

        float distributionGGX(vec3 N, vec3 H, float roughness) {
            float a = roughness * roughness;
            float a2 = a * a;
            float NdotH = max(dot(N, H), 0.0);
            float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
            return a2 / max(PI * denom * denom, 0.0001);
        }

        float geometrySchlick(float NdotV, float roughness) {
            float r = roughness + 1.0;
            float k = (r * r) / 8.0;
            return NdotV / max(NdotV * (1.0 - k) + k, 0.0001);
        }

        vec3 fresnelSchlick(float cosTheta, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0001, 1.0), 5.0);
        }

        vec3 evalLight(vec3 L, vec3 lightCol, vec3 N, vec3 V, vec3 albedo, float metallic, float roughness, float clearcoat) {
            vec3 H = normalize(V + L);
            float NdotL = max(dot(N, L), 0.0);
            if (NdotL <= 0.0) return vec3(0.0);
            float NdotV = max(dot(N, V), 0.001);
            vec3 F0 = mix(vec3(0.04), albedo, metallic);
            float D = distributionGGX(N, H, roughness);
            float G = geometrySchlick(NdotV, roughness) * geometrySchlick(NdotL, roughness);
            vec3 F = fresnelSchlick(max(dot(H, V), 0.0), F0);
            vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.0001);
            vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
            vec3 diff = kD * albedo / PI;

            // Glossy automotive clearcoat specular lobe
            float ccSpec = 0.0;
            if (clearcoat > 0.01) {
                float Dc = distributionGGX(N, H, 0.075);
                float Fc = fresnelSchlick(max(dot(H, V), 0.0), vec3(0.04)).r;
                ccSpec = Dc * Fc * 0.42 * clearcoat;
            }
            return (diff + spec + vec3(ccSpec)) * lightCol * NdotL;
        }

        $FOG_GLSL

        void main() {
            if (vWorldPos.y < uClipY) discard;

            vec3 albedo = uBaseColor;
            float rough = uRoughness;
            if (uUseTex > 0.5) {
                vec4 tex = texture(uAlbedoTex, vUv * 8.0);
                albedo = tex.rgb * 1.15;
                rough = mix(uRoughness, 0.22 + (1.0 - tex.a) * 0.35, 0.8);
            }

            if (uEmissive > 0.5) {
                vec3 em = albedo * uEmissive;
                em = applyCyberFog(em, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
                fragColor = vec4(em, 1.0);
                return;
            }

            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);

            if (uPbrEnabled < 0.5) {
                float diff = max(dot(N, normalize(vec3(0.3, 0.8, 0.4))), 0.25);
                vec3 flatCol = albedo * diff;
                fragColor = vec4(applyCyberFog(flatCol, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB), 1.0);
                return;
            }

            // Moving overhead corridor light reflections across glossy lime-green bodywork
            float pulse = sin(uTime * 10.5 - vWorldPos.z * 0.14) * 0.5 + 0.5;
            vec3 color = vec3(0.0);
            color += evalLight(normalize(vec3(-0.35, 0.88, -0.30)), mix(vec3(1.1, 2.2, 2.6), uFogA * 3.8 + 0.6, 0.45) * (0.75 + 0.45 * pulse), N, V, albedo, uMetallic, rough, uClearcoat);
            color += evalLight(normalize(vec3(0.82, 0.46, 0.28)), mix(vec3(2.8, 1.25, 0.42), uFogB * 3.5 + 0.7, 0.45), N, V, albedo, uMetallic, rough, uClearcoat);
            color += evalLight(normalize(vec3(-0.85, -0.25, 0.35)), vec3(0.25, 1.9, 2.2), N, V, albedo, uMetallic, rough, uClearcoat * 0.5);
            color += evalLight(normalize(vec3(0.0, 0.2, 1.0)), vec3(1.8, 0.28, 0.32), N, V, albedo, uMetallic, rough, uClearcoat * 0.4);
            float gantryFlash = pow(max(0.0, sin((uCarPos.z - vWorldPos.z) * 0.10 + uTime * 2.8)), 10.0);
            color += evalLight(normalize(vec3(0.0, 1.0, 0.2)), vec3(1.8, 2.5, 3.0) * gantryFlash, N, V, albedo, uMetallic, rough, uClearcoat);

            vec3 R = reflect(-V, N);
            float skyUp = smoothstep(-0.1, 0.75, R.y);
            float horizonBand = exp(-abs(R.y) * 5.0);
            float stripe = pow(max(0.0, sin(R.x * 9.0 + R.z * 5.0 + uTime * 3.8)), 8.0);
            vec3 envCol = mix(uFogA * 0.8 + 0.04, uFogB * 0.5 + vec3(0.05, 0.14, 0.26), skyUp);
            envCol += uFogA * 3.0 * horizonBand * 0.75;
            envCol += uFogB * 2.8 * max(0.0, R.x) * horizonBand * 0.85;
            envCol += vec3(0.55, 1.0, 1.0) * stripe * horizonBand * 0.75;

            vec3 F = fresnelSchlick(max(dot(N, V), 0.0), mix(vec3(0.04), albedo, uMetallic));
            color += envCol * F * (1.0 - rough * 0.65) * 1.15;
            color += albedo * mix(vec3(0.04, 0.12, 0.14), vec3(0.08, 0.16, 0.22), N.y * 0.5 + 0.5) * 0.70;

            color = applyCyberFog(color, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
            fragColor = vec4(color, 1.0);
        }
    """

    const val BUILDING_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstMat;
        layout(location = 7) in vec4 aInstData; // rgb = tint, w = emissiveBoost

        uniform mat4 uVP;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        out vec4 vInstData;

        void main() {
            vec4 world = aInstMat * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(aInstMat) * aNormal);
            vUv = aUv;
            vInstData = aInstData;
            gl_Position = uVP * world;
        }
    """

    const val BUILDING_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec4 vInstData;

        uniform vec3 uCamPos;
        uniform float uClipY;
        uniform float uTime;
        uniform float uVolumetric;
        uniform float uPbrEnabled;
        uniform vec3 uFogA;
        uniform vec3 uFogB;
        uniform sampler2D uFacadeTex;
        uniform sampler2D uEmissiveTex;

        out vec4 fragColor;

        $FOG_GLSL

        void main() {
            if (vWorldPos.y < uClipY) discard;

            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec4 facade = texture(uFacadeTex, vUv);
            vec4 win = texture(uEmissiveTex, vUv + vec2(vInstData.r * 0.37, vInstData.g * 0.29));

            vec3 base = facade.rgb * (0.65 + vInstData.rgb * 0.65);
            vec3 color = base * 0.55;

            if (uPbrEnabled > 0.5) {
                float fres = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 4.0);
                float smoothness = facade.a;
                // Glass curtain-wall reflecting cyan/orange city light
                vec3 refl = vec3(0.02, 0.26, 0.38) * (0.5 + 0.5 * N.x)
                          + vec3(0.32, 0.14, 0.05) * (0.5 - 0.5 * N.x);
                color += refl * fres * smoothness * 1.4;
                // Specular rim from overhead highway corridor
                vec3 L = normalize(vec3(0.25, 0.65, 0.45));
                vec3 H = normalize(V + L);
                float spec = pow(max(dot(N, H), 0.0), 28.0 * smoothness + 4.0);
                color += vec3(0.25, 0.72, 0.95) * spec * smoothness * 0.65;
            }

            // Crisp architectural glowing window grid driving bloom
            float emMul = 0.85 + vInstData.w * 1.35;
            // Subtle warm-amber/cyan base street bounce lighting lower floors
            float lowerBounce = exp(-max(vWorldPos.y, 0.0) * 0.045);
            color += vec3(0.02, 0.24, 0.32) * lowerBounce * 0.85;
            color += win.rgb * emMul;

            // Occasional subtle animated rooftop cyan/orange accent pulse
            if (vWorldPos.y > 55.0) {
                float band = smoothstep(0.94, 0.99, sin(vWorldPos.y * 0.4 + vInstData.b * 6.0));
                color += mix(vec3(0.0, 1.4, 1.8), vec3(1.8, 0.5, 0.1), vInstData.r) * band * 0.9;
            }

            color = applyCyberFog(color, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
            fragColor = vec4(color, 1.0);
        }
    """

    const val PBR_INST_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in mat4 aInstMat;
        layout(location = 7) in vec4 aInstColor; // rgb = color, w = emissiveBoost

        uniform mat4 uVP;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        out vec4 vColor;

        void main() {
            vec4 world = aInstMat * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(aInstMat) * aNormal);
            vUv = aUv;
            vColor = aInstColor;
            gl_Position = uVP * world;
        }
    """

    const val PBR_INST_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec4 vColor;

        uniform vec3 uCamPos;
        uniform float uClipY;
        uniform float uTime;
        uniform float uVolumetric;
        uniform float uPbrEnabled;
        uniform float uIsEmissive;
        uniform float uBiome; // 0=City, 1=Mountain, 2=Jungle, 3=Desert
        uniform vec3 uFogA;
        uniform vec3 uFogB;

        out vec4 fragColor;

        $FOG_GLSL

        void main() {
            if (vWorldPos.y < uClipY) discard;

            if (uIsEmissive > 0.5) {
                vec3 em = vColor.rgb * (1.2 + vColor.w * 2.2);
                em = applyCyberFog(em, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
                fragColor = vec4(em, 1.0);
                return;
            }

            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 base = vColor.rgb;
            // Procedural biome terrain detail: snow caps on Pahad, canopy shading on Jangal, sandstone strata on Ret!
            if (uBiome > 0.5 && uBiome < 1.5 && vWorldPos.y > 4.0) {
                float snowLine = smoothstep(0.45, 0.80, vUv.y) * smoothstep(0.25, 0.65, N.y);
                base = mix(base, vec3(0.84, 0.92, 1.0), snowLine * 0.92);
            } else if (uBiome > 1.5 && uBiome < 2.5 && vWorldPos.y > 2.5) {
                float canopy = smoothstep(0.42, 0.55, vUv.y);
                vec3 bark = vec3(0.16, 0.11, 0.07);
                vec3 leaf = mix(vec3(0.06, 0.34, 0.14), vec3(0.20, 0.58, 0.22), vUv.y);
                base = mix(bark, leaf, canopy);
            } else if (uBiome > 2.5 && vWorldPos.y > 2.5) {
                float strata = sin(vWorldPos.y * 0.55 + vUv.x * 3.0) * 0.5 + 0.5;
                base = mix(base * 0.78, base * vec3(1.18, 0.96, 0.76), strata * 0.55);
            }

            vec3 color = base * 0.28;
            if (uPbrEnabled > 0.5) {
                vec3 L = normalize(uBiome > 2.5 ? vec3(0.15, 0.35, -0.92) : vec3(0.3, 0.85, 0.4));
                vec3 H = normalize(V + L);
                float diff = max(dot(N, L), 0.0);
                float spec = pow(max(dot(N, H), 0.0), 28.0);
                float fres = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 4.0);
                vec3 keyCol = (uBiome > 2.5) ? vec3(1.4, 0.78, 0.32) : (uBiome > 1.5) ? vec3(0.75, 1.15, 0.65) : vec3(0.45, 0.86, 1.1);
                color = base * (0.34 + 0.92 * diff) + keyCol * (spec * 0.35 + fres * 0.28);
            } else {
                color = base * 0.7;
            }
            color = applyCyberFog(color, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
            fragColor = vec4(color, 1.0);
        }
    """

    const val BILLBOARD_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec4 vColor; // x = atlasCol, y = atlasRow, z = glowMul, w = flickerSeed

        uniform vec3 uCamPos;
        uniform float uClipY;
        uniform float uTime;
        uniform float uVolumetric;
        uniform vec3 uFogA;
        uniform vec3 uFogB;
        uniform sampler2D uAtlas;

        out vec4 fragColor;

        $FOG_GLSL

        void main() {
            if (vWorldPos.y < uClipY) discard;
            vec2 tileUv = vUv * 0.5 + vec2(vColor.x * 0.5, vColor.y * 0.5);
            vec3 col = texture(uAtlas, tileUv).rgb;
            float scanline = 0.86 + 0.14 * sin(vUv.y * 90.0 + uTime * 8.0);
            float pulse = 0.88 + 0.12 * sin(uTime * 2.4 + vColor.w * 12.0);
            col *= scanline * pulse * (1.1 + vColor.z * 1.4);
            col = applyCyberFog(col, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
            fragColor = vec4(col, 1.0);
        }
    """

    const val VOLUMETRIC_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in vec4 vColor; // rgb = color, w = opacity

        uniform vec3 uCamPos;
        uniform float uClipY;
        uniform float uTime;

        out vec4 fragColor;

        void main() {
            if (vWorldPos.y < uClipY) discard;
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            // Soft edge falloff so volumetric cones have zero sharp geometric silhouettes
            float edge = pow(max(abs(dot(N, V)), 0.0001), 2.1);
            float vertFade = smoothstep(0.0, 0.35, vUv.y) * (1.0 - smoothstep(0.85, 1.0, vUv.y) * 0.25);
            float distFade = exp(-length(vWorldPos - uCamPos) * 0.0085);
            float alpha = edge * vertFade * distFade * vColor.w;
            fragColor = vec4(vColor.rgb * alpha, 1.0);
        }
    """

    const val ROAD_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos; // x = local lateral offset, z = t in [0, 1]
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uVP;
        uniform mat4 uReflVP;
        uniform float uCarZ;
        uniform float uBackOffset;
        uniform float uAheadDist;

        out vec3 vWorldPos;
        out vec2 vUv;
        out vec4 vReflClip;

        float roadCenterX(float z) {
            return sin(z * 0.0082) * 26.0 + sin(z * 0.0175 + 1.1) * 11.5;
        }

        float roadDXDZ(float z) {
            return cos(z * 0.0082) * 26.0 * 0.0082 + cos(z * 0.0175 + 1.1) * 11.5 * 0.0175;
        }

        void main() {
            float z = uCarZ + uBackOffset - aPos.z * (uAheadDist + uBackOffset);
            float cx = roadCenterX(z);
            float slope = roadDXDZ(z);
            float yaw = atan(slope);
            float rx = cos(yaw);
            float rz = -sin(yaw);
            vec3 world = vec3(cx + rx * aPos.x, 0.0, z + rz * aPos.x);
            vWorldPos = world;
            vUv = vec2(aUv.x, -z * 0.036);
            vReflClip = uReflVP * vec4(world, 1.0);
            gl_Position = uVP * vec4(world, 1.0);
        }
    """

    const val ROAD_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec2 vUv;
        in vec4 vReflClip;

        uniform vec3 uCamPos;
        uniform vec3 uCarPos;
        uniform float uCarYaw;
        uniform float uSpeedNorm;
        uniform float uTime;
        uniform float uPlanarEnabled;
        uniform float uPbrEnabled;
        uniform float uVolumetric;
        uniform float uBiome;
        uniform vec3 uFogA;
        uniform vec3 uFogB;
        uniform sampler2D uRoadTex;
        uniform sampler2D uRoadNormal;
        uniform sampler2D uReflTex;

        out vec4 fragColor;

        $FOG_GLSL

        void main() {
            vec4 tex = texture(uRoadTex, vUv);
            vec3 baseAlbedo = tex.rgb;
            float wetness = tex.a;

            vec3 nSample = texture(uRoadNormal, vUv * vec2(1.0, 1.6)).rgb * 2.0 - 1.0;
            // Subtle rain ripple shimmer on standing puddles
            float rip = sin(vWorldPos.x * 16.0 + vWorldPos.z * 9.0 + uTime * 9.0) * 0.015;
            vec3 N = normalize(vec3(nSample.x * 0.28 + rip, 1.0, nSample.y * 0.28 - rip));
            vec3 V = normalize(uCamPos - vWorldPos);
            float NdotV = max(dot(N, V), 0.01);

            // Physical Fresnel reflection factor boosted by rain wetness
            float fresnel = 0.08 + 0.92 * pow(max(1.0 - NdotV, 0.0001), 3.6);
            float mirrorStrength = mix(0.25, 0.96, wetness) * fresnel;

            vec3 color = baseAlbedo * 0.72;

            // Real Planar Mirror Reflection FBO lookup (projected pixel-exact onto y = 0!)
            if (uPlanarEnabled > 0.5) {
                vec2 ndc = vReflClip.xy / max(vReflClip.w, 0.0001);
                vec2 reflUv = ndc * 0.5 + 0.5;
                // Smooth puddles keep crisp mirror sharpness; rougher tarmac blurs/distorts gently
                float distortAmt = mix(0.012, 0.0022, smoothstep(0.45, 0.92, wetness));
                reflUv += nSample.xy * distortAmt;
                reflUv = clamp(reflUv, vec2(0.002), vec2(0.998));

                vec3 refl = texture(uReflTex, reflUv).rgb;
                // Slight multi-tap blur on damp non-puddle strips for AAA wet asphalt realism
                if (wetness < 0.78) {
                    vec3 b1 = texture(uReflTex, clamp(reflUv + vec2(0.0, 0.006), 0.002, 0.998)).rgb;
                    vec3 b2 = texture(uReflTex, clamp(reflUv - vec2(0.0, 0.006), 0.002, 0.998)).rgb;
                    refl = (refl + b1 + b2) * 0.3333;
                }
                color += refl * mirrorStrength * 1.18;
            } else if (uPbrEnabled > 0.5) {
                color += vec3(0.02, 0.14, 0.22) * fresnel;
            }

            // Dynamic projected hover-car light pools (local car coordinates)
            vec3 rel = vWorldPos - uCarPos;
            float cy = cos(uCarYaw);
            float sy = sin(uCarYaw);
            float lx = rel.x * cy - rel.z * sy;
            float lz = rel.x * sy + rel.z * cy;

            // Blazing cyan anti-gravity hover-engine downwash pool right under the car!
            float hoverDistSq = (lx * lx) * 0.42 + (lz * lz) * 0.22;
            float hoverGlow = exp(-hoverDistSq * 0.85) * (1.05 + 0.55 * uSpeedNorm);
            color += vec3(0.02, 1.35, 1.75) * hoverGlow * (0.65 + 0.65 * wetness);

            // Subtle lime-green paint bounce under the car
            float limeBounce = exp(-(lx * lx * 0.55 + lz * lz * 0.28)) * 0.32;
            color += vec3(0.32, 0.95, 0.12) * limeBounce * (0.4 + 0.6 * wetness);

            // Rear twin cyan thruster wake streaks + red OLED tail light reflection ribbon
            if (lz > 1.8) {
                float wakeLen = lz - 1.8;
                float wakeFade = exp(-wakeLen * (0.28 - 0.10 * uSpeedNorm));
                float twinCyan = exp(-pow(abs(lx) - 0.58, 2.0) * 6.5) * wakeFade;
                color += vec3(0.04, 1.15, 1.55) * twinCyan * (1.1 + 0.7 * uSpeedNorm);
                float redStreak = exp(-lx * lx * 1.35) * exp(-wakeLen * 0.18);
                color += vec3(1.55, 0.10, 0.18) * redStreak * (0.55 + 0.45 * wetness);
            }

            // Forward twin cyan laser headlights illuminating the sweeping wet highway ahead
            if (lz < -1.8) {
                float beamZ = -lz - 1.8;
                float spread = 0.85 + beamZ * 0.16;
                float leftBeam = exp(-pow((lx + 0.74) / spread, 2.0));
                float rightBeam = exp(-pow((lx - 0.74) / spread, 2.0));
                float rangeFade = exp(-beamZ * 0.042);
                color += vec3(0.28, 0.95, 1.15) * (leftBeam + rightBeam) * rangeFade * 0.78;
            }

            // Repeating highway LED edge strips glowing along shoulders (biome-tinted!)
            float edgeGlow = smoothstep(0.42, 0.50, abs(vUv.x - 0.5));
            vec3 edgeCol = (uBiome > 2.5) ? vec3(1.0, 0.52, 0.14)
                         : (uBiome > 1.5) ? vec3(0.26, 0.92, 0.36)
                         : (uBiome > 0.5) ? vec3(0.35, 0.78, 1.0)
                         : vec3(0.04, 0.55, 0.72);
            color += edgeCol * edgeGlow * 0.32;

            color = applyCyberFog(color, vWorldPos, uCamPos, uVolumetric, uTime, uFogA, uFogB);
            fragColor = vec4(color, 1.0);
        }
    """

    const val FULLSCREEN_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 2) in vec2 aUv;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = vec4(aPos.xy, 0.0, 1.0);
        }
    """

    const val BRIGHT_PASS_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        uniform sampler2D uSceneTex;
        out vec4 fragColor;
        void main() {
            vec3 c = texture(uSceneTex, vUv).rgb;
            float lum = dot(c, vec3(0.2126, 0.7152, 0.0722));
            float soft = smoothstep(0.48, 1.18, lum);
            fragColor = vec4(c * soft, 1.0);
        }
    """

    const val BLUR_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform vec2 uDir;
        out vec4 fragColor;
        void main() {
            vec3 sum = texture(uTex, vUv).rgb * 0.227027;
            sum += texture(uTex, vUv + uDir * 1.384615).rgb * 0.316216;
            sum += texture(uTex, vUv - uDir * 1.384615).rgb * 0.316216;
            sum += texture(uTex, vUv + uDir * 3.230769).rgb * 0.070270;
            sum += texture(uTex, vUv - uDir * 3.230769).rgb * 0.070270;
            fragColor = vec4(sum, 1.0);
        }
    """

    const val COMPOSITE_FRAG = """#version 300 es
        precision highp float;
        in vec2 vUv;
        uniform sampler2D uSceneTex;
        uniform sampler2D uBloomTight;
        uniform sampler2D uBloomWide;
        uniform float uBloomEnabled;
        uniform float uGradingEnabled;
        uniform float uSpeedNorm;
        uniform float uTime;
        uniform vec2 uTexelSize;

        out vec4 fragColor;

        // ACES Filmic Tone Mapping approximation (Krzysztof Narkowicz)
        vec3 acesFilm(vec3 x) {
            float a = 2.51;
            float b = 0.03;
            float c = 2.43;
            float d = 0.59;
            float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 color = vec3(0.0);

            // Dynamic radial speed motion blur (keeps center hero car sharp, streaks peripheral city!)
            if (uGradingEnabled > 0.5 && uSpeedNorm > 0.02) {
                vec2 center = vec2(0.5, 0.44);
                vec2 dir = vUv - center;
                float edgeMask = smoothstep(0.14, 0.62, length(dir));
                vec2 stepUv = dir * edgeMask * (0.0045 + 0.0145 * uSpeedNorm);
                vec3 accum = vec3(0.0);
                // 6-tap directional speed blur
                for (int i = 0; i < 6; i++) {
                    float t = (float(i) / 5.0) - 0.5;
                    accum += texture(uSceneTex, clamp(vUv + stepUv * t, 0.001, 0.999)).rgb;
                }
                color = accum * (1.0 / 6.0);
                // Subtle high-speed chromatic fringe at far screen edges
                float ca = edgeMask * (0.0012 + 0.0022 * uSpeedNorm);
                float rC = texture(uSceneTex, clamp(vUv + dir * ca, 0.001, 0.999)).r;
                float bC = texture(uSceneTex, clamp(vUv - dir * ca, 0.001, 0.999)).b;
                color.r = mix(color.r, rC, 0.42);
                color.b = mix(color.b, bC, 0.42);
            } else {
                color = texture(uSceneTex, vUv).rgb;
            }

            // Multi-radius Emissive Bloom + subtle horizontal anamorphic streak
            if (uBloomEnabled > 0.5) {
                vec3 bTight = texture(uBloomTight, vUv).rgb;
                vec3 bWide = texture(uBloomWide, vUv).rgb;
                vec3 anamorphic = texture(uBloomWide, clamp(vUv + vec2(0.028, 0.0), 0.001, 0.999)).rgb
                                + texture(uBloomWide, clamp(vUv - vec2(0.028, 0.0), 0.001, 0.999)).rgb;
                color += bTight * 0.62 + bWide * 0.78 + anamorphic * vec3(0.06, 0.24, 0.34) * 0.32;
            }

            if (uGradingEnabled > 0.5) {
                // Balanced exposure & ACES filmic tone map
                color = acesFilm(color * 1.12);

                // Cinematic split-tone color grading:
                // deep obsidian blacks, electric cyan shadows, vibrant lime green, warm orange highlights
                float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
                vec3 shadowTint = vec3(0.84, 1.03, 1.14);
                vec3 highlightTint = vec3(1.12, 1.00, 0.90);
                color *= mix(shadowTint, highlightTint, smoothstep(0.18, 0.85, luma));

                // Rich contrast S-curve + deep blacks
                color = pow(max(color, vec3(0.0001)), vec3(1.06));
                // Boost hero lime & electric cyan saturation slightly
                float gray = dot(color, vec3(0.299, 0.587, 0.114));
                color = mix(vec3(gray), color, 1.24);

                // Delicate cinematic vignette
                vec2 q = vUv * 2.0 - 1.0;
                float vig = 1.0 - smoothstep(0.62, 1.55, dot(q * vec2(0.92, 1.0), q * vec2(0.92, 1.0)));
                color *= mix(0.68, 1.0, vig);

                // Ultra-subtle film grain for Unreal Engine 5 photographic feel
                float g = fract(sin(dot(vUv * (820.0 + uTime * 19.0), vec2(12.9898, 78.233))) * 43758.5453);
                color += (g - 0.5) * 0.012;
            } else {
                color = clamp(color / (color + vec3(1.0)), 0.0, 1.0);
            }

            // Gamma output
            color = pow(max(color, vec3(0.0001)), vec3(1.0 / 2.2));
            fragColor = vec4(color, 1.0);
        }
    """
}
