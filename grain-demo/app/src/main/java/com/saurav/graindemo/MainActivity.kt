package com.saurav.graindemo

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Bundle
import android.view.Choreographer
import android.view.View

private const val GEMINI_ENERGY_SHADER = """
    uniform float2 resolution;
    uniform float time;
    uniform float cornerRadius;
    uniform float borderThickness;
    uniform float glowIntensity;
    const half3 COLOR_BLUE   = half3(0.11, 0.45, 0.96);
    const half3 COLOR_CYAN   = half3(0.00, 0.82, 0.95);
    const half3 COLOR_PURPLE = half3(0.58, 0.25, 0.95);
    const half3 COLOR_PINK   = half3(0.92, 0.30, 0.65);
    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }
    float hash(float2 p) {
        return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
    }
    float noise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
            mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
            u.y
        );
    }
    half4 main(float2 fragCoord) {
        float2 center = resolution * 0.5;
        float2 p = fragCoord - center;
        float2 halfSize = center - float2(borderThickness * 2.0);
        float dist = sdRoundedBox(p, halfSize, cornerRadius);
        float angle = atan(p.y, p.x);
        float wave1 = sin(angle * 3.0 + time * 2.5) * 4.0;
        float wave2 = cos(angle * 5.0 - time * 1.8) * 2.5;
        float turbulence = noise(fragCoord * 0.03 + float2(time * 0.8, -time * 0.6)) * 6.0;
        float distortedDist = abs(dist + (wave1 + wave2 + turbulence) * 0.45);
        float colorPhase = angle + time * 1.4 + sin(angle * 2.0 - time) * 0.5;
        half3 col1 = mix(COLOR_BLUE, COLOR_CYAN, 0.5 + 0.5 * sin(colorPhase));
        half3 col2 = mix(COLOR_PURPLE, COLOR_PINK, 0.5 + 0.5 * cos(colorPhase * 0.8));
        half3 energyColor = mix(col1, col2, 0.5 + 0.5 * sin(angle * 2.0 + time * 1.1));
        float coreLine = smoothstep(borderThickness, 0.0, distortedDist);
        float outerGlow = exp(-distortedDist * (0.12 / max(glowIntensity, 0.01))) * 0.85;
        float sparkleField = noise(fragCoord * 0.18 + float2(0.0, time * 2.0));
        float sparkle = pow(sparkleField, 18.0) * smoothstep(28.0, 0.0, abs(dist)) * 2.5;
        float alpha = clamp(coreLine + outerGlow + sparkle, 0.0, 1.0);
        half3 finalColor = energyColor * (coreLine * 1.4 + outerGlow) + half3(1.0) * sparkle;
        return half4(finalColor * alpha, alpha);
    }
"""

class GlowView(activity: Activity) : View(activity) {
    private val shader = RuntimeShader(GEMINI_ENERGY_SHADER)
    private val paint = Paint().apply { this.shader = this@GlowView.shader }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(227, 227, 227)
    }
    private var startNanos = -1L
    private var time = 0f

    init {
        Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (startNanos < 0) startNanos = frameTimeNanos
                time = (frameTimeNanos - startNanos) / 1_000_000_000f
                invalidate()
                Choreographer.getInstance().postFrameCallback(this)
            }
        })
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(19, 19, 20))
        val density = resources.displayMetrics.density
        textPaint.textSize = 17f * density
        val margin = 24f * density
        val barHeight = 64f * density
        val left = margin
        val top = height / 2f - barHeight / 2f
        val right = width - margin
        val bottom = top + barHeight
        canvas.drawRoundRect(left, top, right, bottom, barHeight / 2f, barHeight / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(33, 33, 34) })
        canvas.drawText("Ask Gemini", left + 28f * density, height / 2f + 6f * density, textPaint)
        val pad = 60f * density
        shader.setFloatUniform("resolution", (right - left) + pad * 2, barHeight + pad * 2)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("cornerRadius", barHeight / 2f + pad)
        shader.setFloatUniform("borderThickness", 3f * density)
        shader.setFloatUniform("glowIntensity", 1f)
        canvas.save()
        canvas.translate(left - pad, top - pad)
        canvas.drawRect(0f, 0f, (right - left) + pad * 2, barHeight + pad * 2, paint)
        canvas.restore()
    }
}

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GlowView(this))
    }
}
