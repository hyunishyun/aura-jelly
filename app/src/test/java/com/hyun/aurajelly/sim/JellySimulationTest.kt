package com.hyun.aurajelly.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class JellySimulationTest {

    @Test
    fun simulationStaysFiniteAndPreservesSpineSegmentLengthsAcross600Frames() {
        val sim = JellySimulation()
        sim.rebuild(count = 3, sizeScale = 1.0f)
        assertEquals(3, sim.jellies.size)

        var time = 0f
        val dt = 1f / 60f
        repeat(600) {
            time += dt
            sim.step(dt = dt, time = time, speedScale = 1.0f)
        }

        for (jelly in sim.jellies) {
            assertTrue(jelly.x.isFinite() && jelly.y.isFinite() && jelly.z.isFinite())
            assertTrue(jelly.modelMat.all { it.isFinite() })

            for (arm in jelly.arms) {
                assertEquals(JellySimulation.ARM_SEGS, arm.pts.size)
                for (i in 1 until arm.pts.size) {
                    val prev = arm.pts[i - 1]
                    val cur = arm.pts[i]
                    val dist = sqrt(
                        (cur[0] - prev[0]) * (cur[0] - prev[0]) +
                            (cur[1] - prev[1]) * (cur[1] - prev[1]) +
                            (cur[2] - prev[2]) * (cur[2] - prev[2])
                    )
                    assertTrue(
                        "Arm segment $i drifted from ${arm.segLen} to $dist",
                        abs(dist - arm.segLen) < 0.002f
                    )
                }
            }

            for (tent in jelly.tentacles) {
                assertEquals(JellySimulation.TENT_SEGS, tent.pts.size)
                for (i in 1 until tent.pts.size) {
                    val prev = tent.pts[i - 1]
                    val cur = tent.pts[i]
                    val dist = sqrt(
                        (cur[0] - prev[0]) * (cur[0] - prev[0]) +
                            (cur[1] - prev[1]) * (cur[1] - prev[1]) +
                            (cur[2] - prev[2]) * (cur[2] - prev[2])
                    )
                    assertTrue(
                        "Tentacle segment $i drifted from ${tent.segLen} to $dist",
                        abs(dist - tent.segLen) < 0.002f
                    )
                }
            }
        }
    }

    @Test
    fun extremeAndNegativeDtAreClampedSafely() {
        val sim = JellySimulation()
        sim.rebuild(count = 1, sizeScale = 1.0f)

        sim.step(dt = 0f, time = 0f, speedScale = 1.0f)
        sim.step(dt = -2.5f, time = 0.5f, speedScale = 1.0f)
        sim.step(dt = 5.0f, time = 5.5f, speedScale = 1.6f)

        val jelly = sim.jellies.first()
        assertTrue(jelly.x.isFinite() && jelly.y.isFinite() && jelly.z.isFinite())
        assertTrue(abs(jelly.x) < 10f && abs(jelly.y) < 10f)
    }

    @Test
    fun ribbonAndTentacleVertexBuildersOutputFiniteGeometry() {
        val sim = JellySimulation()
        sim.rebuild(count = 1, sizeScale = 1.0f)
        sim.step(dt = 0.016f, time = 1.0f, speedScale = 1.0f)

        val jelly = sim.jellies.first()
        val armPos = FloatArray(JellySimulation.ARM_SEGS * JellySimulation.ARM_COLS * 3)
        val armNorm = FloatArray(JellySimulation.ARM_SEGS * JellySimulation.ARM_COLS * 3)
        sim.fillOralArmMesh(jelly.arms.first(), time = 1.0f, posOut = armPos, normOut = armNorm)
        assertTrue(armPos.all { it.isFinite() })
        assertTrue(armNorm.all { it.isFinite() })

        val tentPos = FloatArray(JellySimulation.TENT_SEGS * 2 * 3)
        sim.fillTentacleMesh(jelly.tentacles.first(), camPos = floatArrayOf(0f, 0f, 12.2f), posOut = tentPos)
        assertTrue(tentPos.all { it.isFinite() })
    }

    @Test
    fun math3dPerspectiveGuardsZeroDimensions() {
        val m = Math3D.perspective(fovRad = 0.628f, aspect = 0f, near = 0.1f, far = 60f)
        assertTrue(m.all { it.isFinite() })
    }
}
