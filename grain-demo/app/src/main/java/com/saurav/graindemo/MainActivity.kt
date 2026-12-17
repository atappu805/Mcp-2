package com.saurav.graindemo

import android.graphics.RuntimeShader
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.dp
import kotlin.math.PI

private const val ENERGY_AGSL = """
uniform float2 resolution;
uniform float time;
uniform float lobes;
uniform float amp;
uniform vec4 shapeColor;

float hash(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}
float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
               mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x), u.y);
}
// signed distance approx for lobed blob
float blobSdf(float2 p, float r) {
    float ang = atan(p.y, p.x);
    float rr = r * (1.0 - amp + amp * cos(ang * lobes + sin(time * 0.4) * 0.6));
    return length(p) - rr;
}
half4 main(float2 fragCoord) {
    float2 center = resolution * 0.5;
    float2 p = fragCoord - center;
    float r = min(resolution.x, resolution.y) * 0.36;
    float sdf = blobSdf(p, r);
    // soft shape fill with vertical gradient
    float fillMask = smoothstep(2.0, -2.0, sdf);
    vec3 grad = mix(shapeColor.rgb * 1.08, shapeColor.rgb * 0.92,
                    fragCoord.y / resolution.y);
    vec3 col = grad;
    float alpha = fillMask;
    // outer soft glow
    float glow = smoothstep(46.0, 0.0, max(sdf, 0.0)) * 0.35;
    col = mix(col, shapeColor.rgb, glow * (1.0 - fillMask));
    alpha = max(alpha, glow * 0.6);
    // border particles: grid of dots, noise-displaced, masked to border band
    float grid = 13.0;
    float2 cell = floor(fragCoord / grid);
    float dots = 0.0;
    for (int ix = -1; ix <= 1; ix++) {
        for (int iy = -1; iy <= 1; iy++) {
            float2 id = cell + float2(float(ix), float(iy));
            float n = vnoise(id * 0.35 + time * 0.15);
            float2 dotCenter = (id + 0.5) * grid;
            float theta = 6.28318 * (n + time * 0.05);
            dotCenter += float2(cos(theta), sin(theta)) * (n * 7.0);
            float radius = mix(0.8, 2.6, n);
            float d = length(fragCoord - dotCenter);
            dots += smoothstep(radius + 2.5, radius * 0.3, d) * step(0.45, n);
        }
    }
    // mask: peak at border, fade inside and outside, sine wave along edge
    float band = smoothstep(-26.0, 0.0, sdf) * smoothstep(30.0, 2.0, sdf);
    float ang = atan(p.y, p.x);
    float wave = 0.55 + 0.45 * sin(ang * 3.0 - time * 1.6);
    float dotAlpha = clamp(dots, 0.0, 1.0) * band * wave;
    vec3 dotColor = mix(vec3(1.0), shapeColor.rgb * 1.25, 0.35);
    col = mix(col, dotColor, dotAlpha);
    alpha = max(alpha, dotAlpha);
    return half4(col * alpha, alpha);
}
"""

private val palettes = listOf(
    floatArrayOf(0.96f, 0.55f, 0.32f, 1f), // orange like screenshot
    floatArrayOf(0.48f, 0.63f, 0.36f, 1f),
    floatArrayOf(0.36f, 0.55f, 0.85f, 1f),
    floatArrayOf(0.69f, 0.49f, 0.78f, 1f)
)
private val lobeSets = listOf(4f to 0.20f, 7f to 0.14f, 5f to 0.17f, 3f to 0.24f)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var shape by remember { mutableIntStateOf(0) }
                    var time by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(Unit) {
                        var start = -1L
                        while (true) {
                            withFrameMillis { frame ->
                                if (start < 0) start = frame
                                time = (frame - start) / 1000f
                            }
                        }
                    }
                    val shader = remember { RuntimeShader(ENERGY_AGSL) }
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Energy border particles", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(24.dp))
                        Canvas(
                            Modifier.size(320.dp).clickable { shape = (shape + 1) % 4 }
                        ) {
                            shader.setFloatUniform("resolution", size.width, size.height)
                            shader.setFloatUniform("time", time)
                            shader.setFloatUniform("lobes", lobeSets[shape].first)
                            shader.setFloatUniform("amp", lobeSets[shape].second)
                            val c = palettes[shape]
                            shader.setFloatUniform("shapeColor", c[0], c[1], c[2], c[3])
                            drawRect(ShaderBrush(shader))
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("Tap shape to change")
                    }
                }
            }
        }
    }
}
