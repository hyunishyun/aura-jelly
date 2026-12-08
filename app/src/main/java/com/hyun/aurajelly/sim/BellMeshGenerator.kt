package com.hyun.aurajelly.sim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

data class StaticMeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: ShortArray
)

object BellMeshGenerator {

    fun generate(
        uSegs: Int,
        vSegs: Int,
        radiusScale: Float,
        heightScale: Float,
        tuckIn: Float
    ): StaticMeshData {
        val vertCount = (uSegs + 1) * (vSegs + 1)
        val positions = FloatArray(vertCount * 3)
        val normals = FloatArray(vertCount * 3)
        val uvs = FloatArray(vertCount * 2)
        val indices = ShortArray(uSegs * vSegs * 6)

        var pIdx = 0
        var nIdx = 0
        var uvIdx = 0

        for (iv in 0..vSegs) {
            val v = iv.toFloat() / vSegs.toFloat()
            val theta = v * (PI.toFloat() * 0.62f)
            var r = sin(theta) * radiusScale
            var y = cos(theta) * heightScale
            if (v > 0.72f) {
                val lip = (v - 0.72f) / 0.28f
                r *= (1.0f - tuckIn * lip * lip)
                y -= lip * 0.14f * heightScale
            }
            y -= 0.18f * heightScale

            val eps = 0.002f
            val va = if (v > 1.0f - eps) v - eps else v
            val vb = if (v > 1.0f - eps) v else v + eps
            val tha = va * (PI.toFloat() * 0.62f)
            var ra = sin(tha) * radiusScale
            var ya = cos(tha) * heightScale
            if (va > 0.72f) {
                val lipa = (va - 0.72f) / 0.28f
                ra *= (1.0f - tuckIn * lipa * lipa)
                ya -= lipa * 0.14f * heightScale
            }
            val thb = vb * (PI.toFloat() * 0.62f)
            var rb = sin(thb) * radiusScale
            var yb = cos(thb) * heightScale
            if (vb > 0.72f) {
                val lipb = (vb - 0.72f) / 0.28f
                rb *= (1.0f - tuckIn * lipb * lipb)
                yb -= lipb * 0.14f * heightScale
            }

            val dr = rb - ra
            val dy = yb - ya
            val nr = -dy
            val ny = dr
            val nLen = hypot(nr, ny).let { if (it > 1e-6f) it else 1.0f }
            val nRadial = nr / nLen
            val nUp = ny / nLen

            for (iu in 0..uSegs) {
                val u = iu.toFloat() / uSegs.toFloat()
                val phi = u * (PI.toFloat() * 2.0f)
                val cp = cos(phi)
                val sp = sin(phi)

                positions[pIdx++] = r * cp
                positions[pIdx++] = y
                positions[pIdx++] = r * sp

                normals[nIdx++] = nRadial * cp
                normals[nIdx++] = nUp
                normals[nIdx++] = nRadial * sp

                uvs[uvIdx++] = u
                uvs[uvIdx++] = v
            }
        }

        val stride = uSegs + 1
        var iIdx = 0
        for (iv in 0 until vSegs) {
            for (iu in 0 until uSegs) {
                val a = (iv * stride + iu).toShort()
                val b = (a + 1).toShort()
                val c = ((iv + 1) * stride + iu).toShort()
                val d = (c + 1).toShort()
                indices[iIdx++] = a
                indices[iIdx++] = c
                indices[iIdx++] = b
                indices[iIdx++] = b
                indices[iIdx++] = c
                indices[iIdx++] = d
            }
        }

        return StaticMeshData(positions, normals, uvs, indices)
    }
}
