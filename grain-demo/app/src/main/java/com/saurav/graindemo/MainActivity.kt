package com.saurav.graindemo

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val GRAIN_AGSL = """
uniform shader image;
uniform float progress;
uniform float2 resolution;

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
half4 main(float2 fragCoord) {
    half4 c = image.eval(fragCoord);
    if (c.a < 0.01) return c;
    float2 uv = fragCoord / resolution;
    float n = vnoise(fragCoord / 26.0) * 0.7 + hash(fragCoord) * 0.3;
    float wave = (uv.x + uv.y) * 0.175;
    float th = progress * 1.35 - wave;
    if (n < th) return half4(0.0);
    if (n < th + 0.08) return half4(1.0, 1.0, 1.0, c.a);
    return c;
}
"""

private val shapeColors = listOf(
    Color(0xFFE8836B), Color(0xFF7BA05B), Color(0xFF5B8DD9), Color(0xFFB07CC6)
)

@Composable
private fun ShapeCanvas(index: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f * 0.92f
        val path = Path()
        when (index % 4) {
            1 -> path.addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
            3 -> path.addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    cx - r, cy - r * 0.75f, cx + r, cy + r * 0.75f,
                    androidx.compose.ui.geometry.CornerRadius(r * 0.45f)
                )
            )
            else -> {
                val lobes = if (index % 4 == 0) 7 else 4
                val amp = if (index % 4 == 0) 0.16f else 0.22f
                for (i in 0..140) {
                    val a = i / 140f * Math.PI.toFloat() * 2f
                    val rr = r * (1f - amp + amp * cos(a * lobes))
                    val px = cx + rr * cos(a)
                    val py = cy + rr * sin(a)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
        }
        drawPath(path, shapeColors[index % 4])
    }
}

@Composable
private fun GrainBox(progress: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    var h by remember { mutableIntStateOf(1) }
    val shader = remember { RuntimeShader(GRAIN_AGSL) }
    Box(
        modifier
            .onSizeChanged { w = it.width; h = it.height }
            .graphicsLayer {
                shader.setFloatUniform("progress", progress)
                shader.setFloatUniform("resolution", w.toFloat(), h.toFloat())
                renderEffect = RenderEffect
                    .createRuntimeShaderEffect(shader, "image")
                    .asComposeRenderEffect()
            }
    ) { content() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var shape by remember { mutableIntStateOf(0) }
                    val progress = remember { Animatable(0f) }
                    val scope = rememberCoroutineScope()
                    var busy by remember { mutableStateOf(false) }
                    fun dissolve() {
                        if (busy) return
                        busy = true
                        scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(1f, tween(1100))
                            shape = (shape + 1) % 4
                            progress.snapTo(0f)
                            busy = false
                        }
                    }
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Grain dissolve", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(32.dp))
                        Box(Modifier.size(280.dp).clickable { dissolve() }) {
                            ShapeCanvas(shape + 1, Modifier.fillMaxSize())
                            GrainBox(progress.value, Modifier.fillMaxSize()) {
                                ShapeCanvas(shape, Modifier.fillMaxSize())
                            }
                        }
                        Spacer(Modifier.height(32.dp))
                        Box {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(shapeColors[(shape + 1) % 4])
                                    .padding(horizontal = 40.dp, vertical = 16.dp)
                            ) { Text("Next shape", color = Color.White) }
                            GrainBox(progress.value) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(shapeColors[shape % 4])
                                        .clickable { dissolve() }
                                        .padding(horizontal = 40.dp, vertical = 16.dp)
                                ) { Text("Next shape", color = Color.White) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Tap the shape or button")
                    }
                }
            }
        }
    }
}
