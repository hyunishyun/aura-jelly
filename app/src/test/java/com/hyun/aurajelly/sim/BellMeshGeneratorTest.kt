package com.hyun.aurajelly.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class BellMeshGeneratorTest {

    @Test
    fun outerBellMeshHasExpectedCountsAndUnitNormals() {
        val uSegs = 56
        val vSegs = 28
        val mesh = BellMeshGenerator.generate(
            uSegs = uSegs,
            vSegs = vSegs,
            radiusScale = 1.05f,
            heightScale = 0.88f,
            tuckIn = 0.16f
        )

        val expectedVerts = (uSegs + 1) * (vSegs + 1)
        val expectedIndices = uSegs * vSegs * 6
        assertEquals(expectedVerts * 3, mesh.positions.size)
        assertEquals(expectedVerts * 3, mesh.normals.size)
        assertEquals(expectedVerts * 2, mesh.uvs.size)
        assertEquals(expectedIndices, mesh.indices.size)

        for (i in 0 until expectedVerts) {
            val px = mesh.positions[i * 3]
            val py = mesh.positions[i * 3 + 1]
            val pz = mesh.positions[i * 3 + 2]
            assertTrue("Non-finite position at $i", px.isFinite() && py.isFinite() && pz.isFinite())

            val nx = mesh.normals[i * 3]
            val ny = mesh.normals[i * 3 + 1]
            val nz = mesh.normals[i * 3 + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            assertTrue("Normal length should be ~1 at $i, was $len", abs(len - 1.0f) < 0.01f)
        }
    }

    @Test
    fun palettesMatchReferenceRgbValues() {
        val orchid = JellyPalette.of(JellyPaletteId.ORCHID)
        assertEquals(0.80f, orchid.head[0], 0.001f)
        assertEquals(0.96f, orchid.head[1], 0.001f)
        assertEquals(1.00f, orchid.head[2], 0.001f)
        assertEquals(0.92f, orchid.tail[0], 0.001f)
        assertEquals(0.36f, orchid.tail[1], 0.001f)
        assertEquals(0.74f, orchid.tail[2], 0.001f)

        val cyan = JellyPalette.of(JellyPaletteId.CYAN)
        assertEquals(0.58f, cyan.head[0], 0.001f)
        assertEquals(0.48f, cyan.tail[1], 0.001f)

        val crystal = JellyPalette.of(JellyPaletteId.CRYSTAL)
        assertEquals(0.95f, crystal.head[0], 0.001f)
        assertEquals(0.92f, crystal.tail[2], 0.001f)
    }
}
