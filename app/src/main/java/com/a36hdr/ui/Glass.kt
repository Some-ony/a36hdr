package com.a36hdr.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp

val LocalPhase = staticCompositionLocalOf<State<Float>> { mutableStateOf(0f) }

val shaderGlass get() = Build.VERSION.SDK_INT >= 33

private const val SRC = """
uniform float2 size; uniform float2 origin; uniform float2 screen;
uniform float phase; uniform float radius;
layout(color) uniform half4 bg; layout(color) uniform half4 c1;
layout(color) uniform half4 c2; layout(color) uniform half4 c3;
layout(color) uniform half4 tint;

float3 blob(float3 col, float3 c, float2 p, float a) {
    float2 center = screen * float2(0.5 + 0.4 * cos(a), 0.5 + 0.35 * sin(a));
    return mix(col, c, 0.5 * clamp(1.0 - distance(p, center) / (screen.x * 0.75), 0.0, 1.0));
}
float3 scene(float2 p) {
    float3 col = float3(bg.rgb);
    col = blob(col, float3(c1.rgb), p, phase);
    col = blob(col, float3(c2.rgb), p, phase + 2.094);
    return blob(col, float3(c3.rgb), p, phase + 4.188);
}
float sd(float2 p) {
    float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}
half4 main(float2 f) {
    float depth = -sd(f);
    float edge = 1.0 - smoothstep(0.0, 48.0, depth);
    float2 n = normalize(float2(sd(f + float2(1.0, 0.0)) - sd(f - float2(1.0, 0.0)),
                                sd(f + float2(0.0, 1.0)) - sd(f - float2(0.0, 1.0))) + 0.0001);
    float2 bend = -n * edge * edge * 90.0;
    float2 p = origin + f;
    float3 col = float3(scene(p + bend * 1.25).r, scene(p + bend).g, scene(p + bend * 0.75).b);
    col = mix(col, float3(tint.rgb), float(tint.a));
    float light = max(dot(n, float2(cos(phase), sin(phase))), 0.0);
    col += pow(edge, 4.0) * (0.12 + 0.5 * light);
    return half4(half3(col), 1.0);
}
"""

/** Lens-like card: bends the moving backdrop at its edges, with colour fringes and a travelling highlight. */
@Composable
fun Modifier.liquidGlass(radius: Dp, tint: Color): Modifier {
    if (!LocalGlass.current || !shaderGlass) return this
    val shader = remember { RuntimeShader(SRC) }
    val brush = remember(shader) { ShaderBrush(shader) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val phase = LocalPhase.current
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    return onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("screen", view.width.toFloat(), view.height.toFloat())
        shader.setFloatUniform("phase", phase.value)
        shader.setFloatUniform("radius", radius.toPx())
        shader.setColorUniform("bg", colors.background.toArgb())
        shader.setColorUniform("c1", colors.primary.toArgb())
        shader.setColorUniform("c2", colors.tertiary.toArgb())
        shader.setColorUniform("c3", colors.secondary.toArgb())
        shader.setColorUniform("tint", tint.toArgb())
        drawRoundRect(brush, cornerRadius = CornerRadius(radius.toPx()))
    }
}
