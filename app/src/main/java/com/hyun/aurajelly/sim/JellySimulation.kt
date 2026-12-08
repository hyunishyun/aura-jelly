package com.hyun.aurajelly.sim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

data class OralArmChain(
    val localAnchor: FloatArray,
    val segLen: Float,
    val pts: Array<FloatArray>,
    val angle: Float,
    val twistPhase: Float,
    val widthScale: Float,
    val swayPhase: Float
)

data class TentacleChain(
    val localAnchor: FloatArray,
    val segLen: Float,
    val pts: Array<FloatArray>,
    val ang: Float,
    val swayPhase: Float,
    val thickness: Float
)

class JellyEntity(
    val idx: Int,
    total: Int,
    sizeScale: Float
) {
    val scale: Float
    val depthFade: Float
    var phase: Float
    val pulseSpeed: Float
    val seed: Float

    var x: Float
    var y: Float
    var z: Float
    var rotZ: Float
    var tiltX: Float
    var rollY: Float
    var vx: Float
    var vy: Float

    val modelMat: FloatArray = FloatArray(16)
    val arms: List<OralArmChain>
    val tentacles: List<TentacleChain>

    private val tmpAnchor = FloatArray(3)

    init {
        val tierScales = floatArrayOf(1.05f, 0.68f, 0.52f)
        val tierZ = floatArrayOf(0.0f, -2.2f, -3.6f)
        val tierFade = floatArrayOf(1.0f, 0.72f, 0.52f)
        val tierPulse = floatArrayOf(1.15f, 1.32f, 1.46f)

        scale = tierScales[idx % tierScales.size] * sizeScale
        depthFade = tierFade[idx % tierFade.size]
        phase = idx * 2.3f + 0.5f
        pulseSpeed = tierPulse[idx % tierPulse.size]
        seed = idx * 19.7f + 3.1f

        x = when (idx) {
            0 -> if (total == 1) 0.35f else -1.25f
            1 -> 2.15f
            else -> -2.4f
        }
        y = when (idx) {
            0 -> 1.85f
            1 -> 0.95f
            else -> 1.45f
        }
        z = tierZ[idx % tierZ.size]

        rotZ = when (idx) {
            0 -> 0.28f
            1 -> -0.34f
            else -> 0.18f
        }
        tiltX = if (idx == 0) 0.24f else 0.32f
        rollY = idx * 1.1f
        vx = -sin(rotZ) * 0.28f
        vy = cos(rotZ) * 0.28f

        Math3D.fromPosRotScale(x, y, z, rotZ, tiltX, rollY, scale, modelMat)

        val twoPi = (PI * 2.0).toFloat()
        arms = List(4) { a ->
            val ang = (a.toFloat() / 4f) * twoPi + 0.4f
            val rAttach = 0.22f
            val localAnchor = floatArrayOf(cos(ang) * rAttach, -0.05f, sin(ang) * rAttach)
            val worldA = Math3D.transformPoint(modelMat, localAnchor[0], localAnchor[1], localAnchor[2])
            val segLen = (0.105f + (a % 2) * 0.014f) * scale
            val pts = Array(JellySimulation.ARM_SEGS) { s ->
                val t = s.toFloat() / (JellySimulation.ARM_SEGS - 1).toFloat()
                val curveX = sin(t * 3.4f + a * 0.9f) * 0.45f * t * scale - t * t * 0.85f * scale
                val curveZ = cos(t * 2.8f + a * 1.4f) * 0.28f * t * scale
                floatArrayOf(
                    worldA[0] + curveX,
                    worldA[1] - s * segLen,
                    worldA[2] + curveZ
                )
            }
            OralArmChain(
                localAnchor = localAnchor,
                segLen = segLen,
                pts = pts,
                angle = ang,
                twistPhase = a * 1.65f,
                widthScale = (0.28f + (a % 2) * 0.08f) * scale,
                swayPhase = a * 1.9f + seed
            )
        }

        val tentCount = if (idx == 0) 20 else 14
        tentacles = List(tentCount) { i ->
            val ang = (i.toFloat() / tentCount.toFloat()) * twoPi + (i % 2) * 0.08f
            val rAttach = 0.88f
            val localAnchor = floatArrayOf(cos(ang) * rAttach, -0.26f, sin(ang) * rAttach)
            val worldA = Math3D.transformPoint(modelMat, localAnchor[0], localAnchor[1], localAnchor[2])
            val segLen = (0.092f + (i % 5) * 0.016f) * scale
            val pts = Array(JellySimulation.TENT_SEGS) { s ->
                val t = s.toFloat() / (JellySimulation.TENT_SEGS - 1).toFloat()
                val flare = sin(t * 2.4f + i) * 0.35f * t * scale
                floatArrayOf(
                    worldA[0] + cos(ang) * 0.25f * t * scale + flare - t * t * 0.55f * scale,
                    worldA[1] - s * segLen,
                    worldA[2] + sin(ang) * 0.25f * t * scale
                )
            }
            TentacleChain(
                localAnchor = localAnchor,
                segLen = segLen,
                pts = pts,
                ang = ang,
                swayPhase = i * 0.93f + seed,
                thickness = (0.011f + (i % 3) * 0.004f) * scale
            )
        }
    }

    fun step(dt: Float, time: Float, speedScale: Float) {
        val effDt = dt * speedScale
        phase += effDt * pulseSpeed

        val thrust = max(0f, cos(phase - 0.35f))
        val swimX = -sin(rotZ)
        val swimY = cos(rotZ)

        val offsetX = when (idx) {
            0 -> 0.1f
            1 -> 1.5f
            else -> -1.6f
        }
        val targetX = sin(time * 0.14f + seed) * 2.5f + offsetX
        val targetY = cos(time * 0.18f + seed * 0.7f) * 0.95f + 1.65f
        val dx = targetX - x
        val dy = targetY - y
        val desiredRotZ = atan2(-dx, max(0.45f, dy + 1.2f)) * 0.72f

        rotZ += (desiredRotZ - rotZ) * effDt * 0.55f
        tiltX = 0.22f + 0.14f * sin(time * 0.28f + seed)
        rollY += effDt * 0.10f

        val accel = thrust * 0.85f * scale
        vx += swimX * accel * effDt
        vy += swimY * accel * effDt

        vx += dx * 0.14f * effDt
        vy += dy * 0.16f * effDt

        val drag = exp(-effDt * 1.35f)
        vx *= drag
        vy *= drag

        x += vx * effDt
        y += vy * effDt

        Math3D.fromPosRotScale(x, y, z, rotZ, tiltX, rollY, scale, modelMat)

        val bellPulse = (0.5f + 0.5f * sin(phase - 2.0f)).pow(1.6f)
        val rimShrink = 1.04f - 0.24f * bellPulse

        for (arm in arms) {
            Math3D.transformPoint(modelMat, arm.localAnchor[0], arm.localAnchor[1], arm.localAnchor[2], tmpAnchor)
            arm.pts[0][0] = tmpAnchor[0]
            arm.pts[0][1] = tmpAnchor[1]
            arm.pts[0][2] = tmpAnchor[2]

            val invLast = 1.0f / (arm.pts.size - 1).toFloat()
            for (i in 1 until arm.pts.size) {
                val prev = arm.pts[i - 1]
                val cur = arm.pts[i]
                val t = i * invLast

                val waveX = sin(time * 0.95f - i * 0.18f + arm.swayPhase) * 0.34f * t
                val waveZ = cos(time * 0.78f - i * 0.15f + arm.swayPhase * 1.3f) * 0.26f * t
                val tipSplay = t.pow(2.2f) * 0.42f
                cur[0] += (waveX + cos(arm.angle + time * 0.2f) * tipSplay - 0.14f * t) * effDt
                cur[1] += (-0.52f - 0.12f * t) * effDt
                cur[2] += (waveZ + sin(arm.angle + time * 0.2f) * tipSplay) * effDt

                val ddx = cur[0] - prev[0]
                val ddy = cur[1] - prev[1]
                val ddz = cur[2] - prev[2]
                val len = sqrt(ddx * ddx + ddy * ddy + ddz * ddz).let { if (it > 1e-5f) it else 1e-5f }
                val invLen = arm.segLen / len
                cur[0] = prev[0] + ddx * invLen
                cur[1] = prev[1] + ddy * invLen
                cur[2] = prev[2] + ddz * invLen
            }
        }

        for (tent in tentacles) {
            Math3D.transformPoint(
                modelMat,
                tent.localAnchor[0] * rimShrink,
                tent.localAnchor[1],
                tent.localAnchor[2] * rimShrink,
                tmpAnchor
            )
            tent.pts[0][0] = tmpAnchor[0]
            tent.pts[0][1] = tmpAnchor[1]
            tent.pts[0][2] = tmpAnchor[2]

            val invLast = 1.0f / (tent.pts.size - 1).toFloat()
            for (i in 1 until tent.pts.size) {
                val prev = tent.pts[i - 1]
                val cur = tent.pts[i]
                val t = i * invLast

                val waveX = sin(time * 1.15f - i * 0.22f + tent.swayPhase) * 0.42f * t
                val waveZ = cos(time * 0.92f - i * 0.19f + tent.swayPhase) * 0.34f * t
                val flare = (1.0f - t) * 0.18f
                cur[0] += (waveX + cos(tent.ang) * flare - 0.10f * t) * effDt
                cur[1] += -0.48f * effDt
                cur[2] += (waveZ + sin(tent.ang) * flare) * effDt

                val ddx = cur[0] - prev[0]
                val ddy = cur[1] - prev[1]
                val ddz = cur[2] - prev[2]
                val len = sqrt(ddx * ddx + ddy * ddy + ddz * ddz).let { if (it > 1e-5f) it else 1e-5f }
                val invLen = tent.segLen / len
                cur[0] = prev[0] + ddx * invLen
                cur[1] = prev[1] + ddy * invLen
                cur[2] = prev[2] + ddz * invLen
            }
        }
    }
}

class JellySimulation {
    private val _jellies = mutableListOf<JellyEntity>()
    val jellies: List<JellyEntity> get() = _jellies

    private var currentCount: Int = 0
    private var currentSizeScale: Float = 1.0f

    fun rebuild(count: Int, sizeScale: Float) {
        val clampedCount = count.coerceIn(1, 3)
        val clampedSize = sizeScale.coerceIn(0.6f, 1.4f)
        currentCount = clampedCount
        currentSizeScale = clampedSize
        _jellies.clear()
        for (i in 0 until clampedCount) {
            _jellies.add(JellyEntity(i, clampedCount, clampedSize))
        }
    }

    fun ensureConfig(count: Int, sizeScale: Float) {
        val clampedCount = count.coerceIn(1, 3)
        val clampedSize = sizeScale.coerceIn(0.6f, 1.4f)
        if (clampedCount != currentCount || abs(clampedSize - currentSizeScale) > 0.005f) {
            rebuild(clampedCount, clampedSize)
        }
    }

    fun step(dt: Float, time: Float, speedScale: Float) {
        val safeDt = if (dt.isFinite()) dt.coerceIn(0f, MAX_DT) else 0f
        if (safeDt <= 0f) return
        val safeSpeed = speedScale.coerceIn(0.5f, 1.6f)
        for (j in _jellies) {
            j.step(safeDt, time, safeSpeed)
        }
    }

    fun fillOralArmMesh(
        arm: OralArmChain,
        time: Float,
        posOut: FloatArray,
        normOut: FloatArray
    ) {
        val pts = arm.pts
        val invSeg = 1.0f / (ARM_SEGS - 1).toFloat()
        val invCol = 1.0f / (ARM_COLS - 1).toFloat()
        val piF = PI.toFloat()

        for (s in 0 until ARM_SEGS) {
            val t = s * invSeg
            val p = pts[s]
            val pNext = pts[min(ARM_SEGS - 1, s + 1)]
            val pPrev = pts[max(0, s - 1)]
            var tx = pNext[0] - pPrev[0]
            var ty = pNext[1] - pPrev[1]
            var tz = pNext[2] - pPrev[2]
            val tLen = sqrt(tx * tx + ty * ty + tz * tz).let { if (it > 1e-5f) it else 1f }
            tx /= tLen; ty /= tLen; tz /= tLen

            var ux = 0f; val uy = 0f; var uz = 1f
            if (abs(tz) > 0.9f) { ux = 1f; uz = 0f }
            var bx = ty * uz - tz * uy
            var by = tz * ux - tx * uz
            var bz = tx * uy - ty * ux
            val bLen = sqrt(bx * bx + by * by + bz * bz).let { if (it > 1e-5f) it else 1f }
            bx /= bLen; by /= bLen; bz /= bLen

            val nx = by * tz - bz * ty
            val ny = bz * tx - bx * tz
            val nz = bx * ty - by * tx

            val twist = t * 5.2f + arm.twistPhase + sin(time * 0.35f + arm.twistPhase) * 0.65f
            val ct = cos(twist)
            val st = sin(twist)
            val rx = bx * ct + nx * st
            val ry = by * ct + ny * st
            val rz = bz * ct + nz * st
            val fx = -bx * st + nx * ct
            val fy = -by * st + ny * ct
            val fz = -bz * st + nz * ct

            val env = sin(t.pow(0.72f) * piF * 0.96f) * 0.85f + 0.15f * (1.0f - t)
            val halfW = arm.widthScale * env

            for (c in 0 until ARM_COLS) {
                val u = c * invCol * 2.0f - 1.0f
                val edgePow = abs(u).pow(1.65f)

                val r1 = sin(t * 48.0f - time * 1.9f + arm.twistPhase + u * 2.2f)
                val r2 = sin(t * 96.0f + time * 1.2f + u * 5.0f) * 0.42f
                val ruffleAmp = (r1 + r2) * edgePow * halfW * 0.46f
                val widthExpand = 1.0f + 0.18f * r1 * edgePow

                val offsetR = u * halfW * widthExpand
                val offsetF = ruffleAmp

                val idx3 = (s * ARM_COLS + c) * 3
                posOut[idx3 + 0] = p[0] + rx * offsetR + fx * offsetF
                posOut[idx3 + 1] = p[1] + ry * offsetR + fy * offsetF
                posOut[idx3 + 2] = p[2] + rz * offsetR + fz * offsetF

                val slope = cos(t * 48.0f - time * 1.9f + arm.twistPhase + u * 2.2f) * 0.75f * edgePow
                val uSign = if (u == 0f) 1f else sign(u)
                val nnx = fx - rx * slope * uSign
                val nny = fy - ry * slope * uSign
                val nnz = fz - rz * slope * uSign
                val nl = sqrt(nnx * nnx + nny * nny + nnz * nnz).let { if (it > 1e-5f) it else 1f }
                normOut[idx3 + 0] = nnx / nl
                normOut[idx3 + 1] = nny / nl
                normOut[idx3 + 2] = nnz / nl
            }
        }
    }

    fun fillTentacleMesh(
        tent: TentacleChain,
        camPos: FloatArray,
        posOut: FloatArray
    ) {
        val pts = tent.pts
        val invSeg = 1.0f / (TENT_SEGS - 1).toFloat()
        for (s in 0 until TENT_SEGS) {
            val p = pts[s]
            val pNext = pts[min(TENT_SEGS - 1, s + 1)]
            val pPrev = pts[max(0, s - 1)]
            val tx = pNext[0] - pPrev[0]
            val ty = pNext[1] - pPrev[1]
            val tz = pNext[2] - pPrev[2]

            val vx = camPos[0] - p[0]
            val vy = camPos[1] - p[1]
            val vz = camPos[2] - p[2]
            var sx = ty * vz - tz * vy
            var sy = tz * vx - tx * vz
            var sz = tx * vy - ty * vx
            val sLen = sqrt(sx * sx + sy * sy + sz * sz).let { if (it > 1e-5f) it else 1f }
            val taper = 1.0f - 0.65f * (s * invSeg)
            val halfW = tent.thickness * taper
            val scaleW = halfW / sLen
            sx *= scaleW; sy *= scaleW; sz *= scaleW

            val k = s * 6
            posOut[k + 0] = p[0] - sx
            posOut[k + 1] = p[1] - sy
            posOut[k + 2] = p[2] - sz
            posOut[k + 3] = p[0] + sx
            posOut[k + 4] = p[1] + sy
            posOut[k + 5] = p[2] + sz
        }
    }

    companion object {
        const val ARM_SEGS = 48
        const val ARM_COLS = 9
        const val TENT_SEGS = 34
        const val MAX_DT = 0.04f
    }
}
