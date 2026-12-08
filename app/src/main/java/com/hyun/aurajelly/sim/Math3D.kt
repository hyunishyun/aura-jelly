package com.hyun.aurajelly.sim

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

object Math3D {

    fun perspective(fovRad: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val safeAspect = if (aspect.isFinite() && aspect > 0.001f) aspect else 1.0f
        val safeFov = fovRad.coerceIn(0.1f, 3.0f)
        val f = 1.0f / tan(safeFov * 0.5f)
        val nf = 1.0f / (near - far)
        return floatArrayOf(
            f / safeAspect, 0f, 0f, 0f,
            0f, f, 0f, 0f,
            0f, 0f, (far + near) * nf, -1f,
            0f, 0f, 2f * far * near * nf, 0f
        )
    }

    fun translate(tx: Float, ty: Float, tz: Float): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        tx, ty, tz, 1f
    )

    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (c in 0 until 4) {
            for (r in 0 until 4) {
                out[c * 4 + r] =
                    a[0 * 4 + r] * b[c * 4 + 0] +
                    a[1 * 4 + r] * b[c * 4 + 1] +
                    a[2 * 4 + r] * b[c * 4 + 2] +
                    a[3 * 4 + r] * b[c * 4 + 3]
            }
        }
        return out
    }

    fun fromPosRotScale(
        px: Float,
        py: Float,
        pz: Float,
        rotZ: Float,
        tiltX: Float,
        rollY: Float,
        scale: Float,
        out: FloatArray = FloatArray(16)
    ): FloatArray {
        val cz = cos(rotZ)
        val sz = sin(rotZ)
        val cx = cos(tiltX)
        val sx = sin(tiltX)
        val cy = cos(rollY)
        val sy = sin(rollY)

        out[0] = (cz * cy - sz * sx * sy) * scale
        out[1] = (sz * cy + cz * sx * sy) * scale
        out[2] = (-cx * sy) * scale
        out[3] = 0f

        out[4] = (-sz * cx) * scale
        out[5] = (cz * cx) * scale
        out[6] = sx * scale
        out[7] = 0f

        out[8] = (cz * sy + sz * sx * cy) * scale
        out[9] = (sz * sy - cz * sx * cy) * scale
        out[10] = (cx * cy) * scale
        out[11] = 0f

        out[12] = px
        out[13] = py
        out[14] = pz
        out[15] = 1f
        return out
    }

    fun transformPoint(m: FloatArray, x: Float, y: Float, z: Float, out: FloatArray = FloatArray(3)): FloatArray {
        out[0] = m[0] * x + m[4] * y + m[8] * z + m[12]
        out[1] = m[1] * x + m[5] * y + m[9] * z + m[13]
        out[2] = m[2] * x + m[6] * y + m[10] * z + m[14]
        return out
    }
}
