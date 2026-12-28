package com.blockbot.app.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * AGSL shaders for Android 13+ (API 33+) Liquid Glass optical effects:
 * 1. [METABALL_GLASS_SHADER]: Draws the floating pill track + moving glass droplet + circular
 *    search button using a real smooth-minimum (smin) SDF so the droplet visibly bridges, merges
 *    like liquid, and snaps cleanly apart when approaching the search button! Also renders
 *    specular rim lighting, Fresnel depth, and rainbow chromatic dispersion around the edge.
 * 2. [REFRACTION_LENS_SHADER]: Applied as a [RenderEffect] over the tab icons/labels so the
 *    moving droplet genuinely refracts, magnifies, and chromatically separates pixels underneath.
 */
object LiquidGlassShaders {

    /**
     * Pure AGSL liquid metaball + chromatic dispersion shader for the droplet & search orb.
     */
    const val METABALL_GLASS_SHADER = """
        uniform float2 uResolution;
        uniform float2 uDropCenter;
        uniform float2 uDropHalfSize;
        uniform float  uDropRadius;
        uniform float2 uSearchCenter;
        uniform float  uSearchRadius;
        uniform float  uMergeSmooth;
        uniform float  uIntensity;
        uniform float  uChromatic;
        uniform float  uVelocityX;
        uniform float  uTime;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        // Polynomial smooth minimum for organic liquid metaball necking
        float smin(float a, float b, float k) {
            float h = max(k - abs(a - b), 0.0) / max(k, 0.0001);
            return min(a, b) - h * h * k * 0.25;
        }

        half4 main(float2 fragCoord) {
            float dDrop = sdRoundedBox(fragCoord - uDropCenter, uDropHalfSize, uDropRadius);
            float dSearch = length(fragCoord - uSearchCenter) - uSearchRadius;
            float d = smin(dDrop, dSearch, uMergeSmooth);

            // Soft outer elevation shadow
            float shadow = smoothstep(14.0, -2.0, d - 3.0) * 0.14 * uIntensity;
            half4 col = half4(0.06, 0.09, 0.18, shadow);

            // Inside the liquid glass body
            float mask = smoothstep(1.2, -1.2, d);
            if (mask > 0.001) {
                float2 grad = normalize(float2(
                    smin(sdRoundedBox(fragCoord + float2(1.0, 0.0) - uDropCenter, uDropHalfSize, uDropRadius),
                         length(fragCoord + float2(1.0, 0.0) - uSearchCenter) - uSearchRadius, uMergeSmooth) - d,
                    smin(sdRoundedBox(fragCoord + float2(0.0, 1.0) - uDropCenter, uDropHalfSize, uDropRadius),
                         length(fragCoord + float2(0.0, 1.0) - uSearchCenter) - uSearchRadius, uMergeSmooth) - d
                ) + float2(0.0001, 0.0001));

                // Edge Fresnel thickness factor
                float rim = smoothstep(-10.0, 0.0, d);
                float crispEdge = smoothstep(-2.4, -0.2, d) * (1.0 - smoothstep(-0.2, 1.1, d));

                // Rainbow chromatic dispersion around the curved rim (shifts slightly with velocity)
                float angle = atan(grad.y, grad.x) + uVelocityX * 0.004 + uTime * 0.25;
                float rDisp = 0.55 + 0.45 * sin(angle);
                float gDisp = 0.55 + 0.45 * sin(angle + 2.094);
                float bDisp = 0.55 + 0.45 * sin(angle + 4.188);
                float3 prism = float3(rDisp, gDisp, bDisp);

                // Translucent milk-crystal base with subtle cool blue tint
                float3 glassBase = float3(0.97, 0.985, 1.0);
                // Specular highlight from top-left directional studio light
                float specTop = pow(max(dot(-grad, normalize(float2(-0.35, -0.92))), 0.0), 3.0) * rim;
                float specBot = pow(max(dot(-grad, normalize(float2(0.4, 0.9))), 0.0), 4.0) * rim * 0.45;

                // Combine chromatic rim + specular sheen
                float3 rgb = mix(glassBase, prism, rim * 0.52 * uChromatic);
                rgb += float3(1.0) * (specTop * 0.65 + specBot * 0.35);
                rgb = mix(rgb, prism * 1.15, crispEdge * 0.72 * uChromatic);

                float innerAlpha = mix(0.28, 0.74, rim) * uIntensity;
                float edgeAlpha = crispEdge * 0.92 * uIntensity;
                float finalAlpha = clamp(innerAlpha + edgeAlpha, 0.0, 0.95) * mask;

                col = mix(col, half4(clamp(rgb, 0.0, 1.0), finalAlpha), mask);
            }
            return col;
        }
    """

    /**
     * Lens refraction + subtle magnification shader applied directly to the tab icon/text layer
     * on Android 13+ when the glass droplet slides underneath/over a tab.
     */
    const val REFRACTION_LENS_SHADER = """
        uniform shader content;
        uniform float2 uDropCenter;
        uniform float2 uDropHalfSize;
        uniform float  uDropRadius;
        uniform float  uMagnify;
        uniform float  uChromatic;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 rel = fragCoord - uDropCenter;
            float d = sdRoundedBox(rel, uDropHalfSize, uDropRadius);
            if (d > 2.0) {
                return content.eval(fragCoord);
            }
            // Smooth optical dome factor (1 at center, 0 at edge)
            float inside = clamp(-d / max(uDropRadius, 1.0), 0.0, 1.0);
            float lensCurve = sin(inside * 1.5707963);
            // Pull sample coordinates inward to magnify icons/text inside the droplet
            float2 uv = uDropCenter + rel * (1.0 - uMagnify * 0.16 * lensCurve);

            // Chromatic RGB radial split near rim of the glass droplet
            float edgeBand = (1.0 - lensCurve) * smoothstep(2.0, -2.0, d);
            float2 disp = normalize(rel + float2(0.0001, 0.0001)) * (edgeBand * 2.2 * uChromatic);

            half4 cR = content.eval(uv + disp);
            half4 cG = content.eval(uv);
            half4 cB = content.eval(uv - disp);
            return half4(cR.r, cG.g, cB.b, max(cG.a, max(cR.a, cB.a)));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createMetaballShader(): RuntimeShader = RuntimeShader(METABALL_GLASS_SHADER)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRefractionEffect(
        centerX: Float,
        centerY: Float,
        halfW: Float,
        halfH: Float,
        radius: Float,
        magnify: Float,
        chromatic: Float
    ): RenderEffect {
        val shader = RuntimeShader(REFRACTION_LENS_SHADER)
        shader.setFloatUniform("uDropCenter", centerX, centerY)
        shader.setFloatUniform("uDropHalfSize", halfW, halfH)
        shader.setFloatUniform("uDropRadius", radius)
        shader.setFloatUniform("uMagnify", magnify)
        shader.setFloatUniform("uChromatic", chromatic)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}
