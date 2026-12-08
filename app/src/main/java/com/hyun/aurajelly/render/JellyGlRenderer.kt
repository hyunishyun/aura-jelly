package com.hyun.aurajelly.render

import android.opengl.GLES30
import com.hyun.aurajelly.data.JellyConfig
import com.hyun.aurajelly.sim.BellMeshGenerator
import com.hyun.aurajelly.sim.JellyPalette
import com.hyun.aurajelly.sim.JellySimulation
import com.hyun.aurajelly.sim.Math3D
import com.hyun.aurajelly.sim.StaticMeshData
import java.nio.FloatBuffer
import kotlin.math.PI

class JellyGlRenderer {

    private class StaticGlMesh(val vao: Int, val indexCount: Int, val buffers: IntArray) {
        fun release() {
            GLES30.glDeleteBuffers(buffers.size, buffers, 0)
            GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        }
    }

    private val sim = JellySimulation()
    private val camPos = floatArrayOf(0f, 0f, 12.2f)
    private val viewMat = Math3D.translate(-camPos[0], -camPos[1], -camPos[2])
    private var projMat = Math3D.multiply(Math3D.perspective(36f * PI.toFloat() / 180f, 1.6f, 0.1f, 60f), viewMat)

    private var width = 640
    private var height = 392
    private var initialized = false

    private var bellProg = 0
    private var armProg = 0
    private var tentProg = 0
    private var blurProg = 0
    private var compProg = 0

    // Cached uniform locations
    private var bellProjLoc = -1; private var bellModelLoc = -1; private var bellCamLoc = -1
    private var bellHeadLoc = -1; private var bellMidLoc = -1; private var bellCoreLoc = -1
    private var bellTimeLoc = -1; private var bellPhaseLoc = -1; private var bellAlphaLoc = -1
    private var bellIsInnerLoc = -1

    private var armProjLoc = -1; private var armCamLoc = -1
    private var armHeadLoc = -1; private var armMidLoc = -1; private var armTailLoc = -1
    private var armTimeLoc = -1; private var armAlphaLoc = -1

    private var tentProjLoc = -1
    private var tentHeadLoc = -1; private var tentMidLoc = -1; private var tentTailLoc = -1
    private var tentAlphaLoc = -1

    private var blurTexLoc = -1; private var blurDirLoc = -1
    private var compSceneLoc = -1; private var compBloomLoc = -1

    private var outerBellMesh: StaticGlMesh? = null
    private var innerCoreMesh: StaticGlMesh? = null

    // Dynamic Oral Arm GL objects & staging arrays
    private var armVao = 0
    private var armPosVbo = 0
    private var armNormVbo = 0
    private var armUvVbo = 0
    private var armIdxVbo = 0
    private var armIndexCount = 0
    private val armPosArr = FloatArray(JellySimulation.ARM_SEGS * JellySimulation.ARM_COLS * 3)
    private val armNormArr = FloatArray(JellySimulation.ARM_SEGS * JellySimulation.ARM_COLS * 3)
    private val armPosBuf: FloatBuffer = GlHelpers.directFloatBuffer(armPosArr.size)
    private val armNormBuf: FloatBuffer = GlHelpers.directFloatBuffer(armNormArr.size)

    // Dynamic Tentacle GL objects & staging arrays
    private var tentVao = 0
    private var tentPosVbo = 0
    private var tentUvVbo = 0
    private var tentIdxVbo = 0
    private var tentIndexCount = 0
    private val tentPosArr = FloatArray(JellySimulation.TENT_SEGS * 2 * 3)
    private val tentPosBuf: FloatBuffer = GlHelpers.directFloatBuffer(tentPosArr.size)

    private var quadVao = 0

    private var sceneFbo: GlFramebuffer? = null
    private var blurFboA: GlFramebuffer? = null
    private var blurFboB: GlFramebuffer? = null

    private var elapsedTime = 0f

    fun init(initialWidth: Int, initialHeight: Int, initialConfig: JellyConfig) {
        if (initialized) return

        bellProg = GlHelpers.createProgram(JellyShaders.BELL_VS, JellyShaders.BELL_FS)
        armProg = GlHelpers.createProgram(JellyShaders.ARM_VS, JellyShaders.ARM_FS)
        tentProg = GlHelpers.createProgram(JellyShaders.TENTACLE_VS, JellyShaders.TENTACLE_FS)
        blurProg = GlHelpers.createProgram(JellyShaders.QUAD_VS, JellyShaders.BLUR_FS)
        compProg = GlHelpers.createProgram(JellyShaders.QUAD_VS, JellyShaders.COMPOSITE_FS)

        cacheUniforms()

        outerBellMesh = uploadStaticMesh(BellMeshGenerator.generate(56, 28, 1.05f, 0.88f, 0.16f))
        innerCoreMesh = uploadStaticMesh(BellMeshGenerator.generate(32, 16, 0.68f, 0.60f, 0.22f))

        initDynamicArmMesh()
        initDynamicTentacleMesh()

        val qVao = IntArray(1)
        GLES30.glGenVertexArrays(1, qVao, 0)
        quadVao = qVao[0]

        sim.rebuild(initialConfig.count, initialConfig.size)
        initialized = true
        resize(initialWidth, initialHeight)
    }

    fun resize(newWidth: Int, newHeight: Int) {
        if (!initialized) return
        width = newWidth.coerceAtLeast(32)
        height = newHeight.coerceAtLeast(32)
        val aspect = width.toFloat() / height.toFloat()
        projMat = Math3D.multiply(Math3D.perspective(36f * PI.toFloat() / 180f, aspect, 0.1f, 60f), viewMat)

        sceneFbo?.release()
        blurFboA?.release()
        blurFboB?.release()

        val bw = (width / 2).coerceAtLeast(32)
        val bh = (height / 2).coerceAtLeast(32)
        sceneFbo = GlHelpers.createFramebuffer(width, height)
        blurFboA = GlHelpers.createFramebuffer(bw, bh)
        blurFboB = GlHelpers.createFramebuffer(bw, bh)
    }

    fun drawFrame(dt: Float, config: JellyConfig) {
        if (!initialized) return
        val sFbo = sceneFbo ?: return
        val bFboA = blurFboA ?: return
        val bFboB = blurFboB ?: return

        sim.ensureConfig(config.count, config.size)
        val safeDt = dt.coerceIn(0f, JellySimulation.MAX_DT)
        elapsedTime += safeDt * config.speed
        sim.step(safeDt, elapsedTime, config.speed)

        val pal = JellyPalette.of(config.palette)

        // Pass 1: Render 3D translucent jellyfish into offscreen sceneFbo with pure additive light
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sFbo.fboId)
        GLES30.glViewport(0, 0, sFbo.width, sFbo.height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)

        val jellies = sim.jellies
        for (i in jellies.indices.reversed()) {
            drawJelly(jellies[i], pal, config.glow, elapsedTime)
        }

        // Pass 2: Horizontal soft bloom blur
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bFboA.fboId)
        GLES30.glViewport(0, 0, bFboA.width, bFboA.height)
        GLES30.glUseProgram(blurProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sFbo.texId)
        GLES30.glUniform1i(blurTexLoc, 0)
        GLES30.glUniform2f(blurDirLoc, 1.0f / bFboA.width.toFloat(), 0f)
        GLES30.glBindVertexArray(quadVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // Pass 3: Vertical soft bloom blur
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bFboB.fboId)
        GLES30.glViewport(0, 0, bFboB.width, bFboB.height)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bFboA.texId)
        GLES30.glUniform2f(blurDirLoc, 0f, 1.0f / bFboB.height.toFloat())
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        // Pass 4: Premultiplied transparent composite onto TextureView surface
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(compProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sFbo.texId)
        GLES30.glUniform1i(compSceneLoc, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bFboB.texId)
        GLES30.glUniform1i(compBloomLoc, 1)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    private fun drawJelly(
        jelly: com.hyun.aurajelly.sim.JellyEntity,
        pal: JellyPalette,
        glowScale: Float,
        time: Float
    ) {
        val effAlpha = glowScale * jelly.depthFade

        // 1. Fine sweeping marginal tentacles
        GLES30.glUseProgram(tentProg)
        GLES30.glUniformMatrix4fv(tentProjLoc, 1, false, projMat, 0)
        GLES30.glUniform3fv(tentHeadLoc, 1, pal.head, 0)
        GLES30.glUniform3fv(tentMidLoc, 1, pal.mid, 0)
        GLES30.glUniform3fv(tentTailLoc, 1, pal.tail, 0)
        GLES30.glUniform1f(tentAlphaLoc, effAlpha)

        GLES30.glBindVertexArray(tentVao)
        for (tent in jelly.tentacles) {
            sim.fillTentacleMesh(tent, camPos, tentPosArr)
            tentPosBuf.clear()
            tentPosBuf.put(tentPosArr)
            tentPosBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, tentPosVbo)
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, tentPosArr.size * 4, tentPosBuf)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, tentIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        }

        // 2. Four twisting lacy ruffled oral arms
        GLES30.glUseProgram(armProg)
        GLES30.glUniformMatrix4fv(armProjLoc, 1, false, projMat, 0)
        GLES30.glUniform3fv(armCamLoc, 1, camPos, 0)
        GLES30.glUniform3fv(armHeadLoc, 1, pal.head, 0)
        GLES30.glUniform3fv(armMidLoc, 1, pal.mid, 0)
        GLES30.glUniform3fv(armTailLoc, 1, pal.tail, 0)
        GLES30.glUniform1f(armTimeLoc, time)
        GLES30.glUniform1f(armAlphaLoc, effAlpha)

        GLES30.glBindVertexArray(armVao)
        for (arm in jelly.arms) {
            sim.fillOralArmMesh(arm, time, armPosArr, armNormArr)
            armPosBuf.clear(); armPosBuf.put(armPosArr); armPosBuf.position(0)
            armNormBuf.clear(); armNormBuf.put(armNormArr); armNormBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, armPosVbo)
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, armPosArr.size * 4, armPosBuf)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, armNormVbo)
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, armNormArr.size * 4, armNormBuf)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, armIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        }

        // 3. Inner glowing crown & outer glass bell dome
        GLES30.glUseProgram(bellProg)
        GLES30.glUniformMatrix4fv(bellProjLoc, 1, false, projMat, 0)
        GLES30.glUniformMatrix4fv(bellModelLoc, 1, false, jelly.modelMat, 0)
        GLES30.glUniform3fv(bellCamLoc, 1, camPos, 0)
        GLES30.glUniform3fv(bellHeadLoc, 1, pal.head, 0)
        GLES30.glUniform3fv(bellMidLoc, 1, pal.mid, 0)
        GLES30.glUniform3fv(bellCoreLoc, 1, pal.core, 0)
        GLES30.glUniform1f(bellTimeLoc, time)
        GLES30.glUniform1f(bellPhaseLoc, jelly.phase)
        GLES30.glUniform1f(bellAlphaLoc, effAlpha)

        innerCoreMesh?.let { core ->
            GLES30.glUniform1f(bellIsInnerLoc, 1.0f)
            GLES30.glBindVertexArray(core.vao)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, core.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        }

        outerBellMesh?.let { outer ->
            GLES30.glUniform1f(bellIsInnerLoc, 0.0f)
            GLES30.glBindVertexArray(outer.vao)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, outer.indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        }
    }

    fun release() {
        if (!initialized) return
        sceneFbo?.release(); sceneFbo = null
        blurFboA?.release(); blurFboA = null
        blurFboB?.release(); blurFboB = null
        outerBellMesh?.release(); outerBellMesh = null
        innerCoreMesh?.release(); innerCoreMesh = null

        GLES30.glDeleteBuffers(4, intArrayOf(armPosVbo, armNormVbo, armUvVbo, armIdxVbo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(armVao), 0)

        GLES30.glDeleteBuffers(3, intArrayOf(tentPosVbo, tentUvVbo, tentIdxVbo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(tentVao), 0)

        GLES30.glDeleteVertexArrays(1, intArrayOf(quadVao), 0)

        GLES30.glDeleteProgram(bellProg)
        GLES30.glDeleteProgram(armProg)
        GLES30.glDeleteProgram(tentProg)
        GLES30.glDeleteProgram(blurProg)
        GLES30.glDeleteProgram(compProg)
        initialized = false
    }

    private fun cacheUniforms() {
        bellProjLoc = GLES30.glGetUniformLocation(bellProg, "uProj")
        bellModelLoc = GLES30.glGetUniformLocation(bellProg, "uModel")
        bellCamLoc = GLES30.glGetUniformLocation(bellProg, "uCamPos")
        bellHeadLoc = GLES30.glGetUniformLocation(bellProg, "uHeadCol")
        bellMidLoc = GLES30.glGetUniformLocation(bellProg, "uMidCol")
        bellCoreLoc = GLES30.glGetUniformLocation(bellProg, "uCoreCol")
        bellTimeLoc = GLES30.glGetUniformLocation(bellProg, "uTime")
        bellPhaseLoc = GLES30.glGetUniformLocation(bellProg, "uPhase")
        bellAlphaLoc = GLES30.glGetUniformLocation(bellProg, "uAlpha")
        bellIsInnerLoc = GLES30.glGetUniformLocation(bellProg, "uIsInner")

        armProjLoc = GLES30.glGetUniformLocation(armProg, "uProj")
        armCamLoc = GLES30.glGetUniformLocation(armProg, "uCamPos")
        armHeadLoc = GLES30.glGetUniformLocation(armProg, "uHeadCol")
        armMidLoc = GLES30.glGetUniformLocation(armProg, "uMidCol")
        armTailLoc = GLES30.glGetUniformLocation(armProg, "uTailCol")
        armTimeLoc = GLES30.glGetUniformLocation(armProg, "uTime")
        armAlphaLoc = GLES30.glGetUniformLocation(armProg, "uAlpha")

        tentProjLoc = GLES30.glGetUniformLocation(tentProg, "uProj")
        tentHeadLoc = GLES30.glGetUniformLocation(tentProg, "uHeadCol")
        tentMidLoc = GLES30.glGetUniformLocation(tentProg, "uMidCol")
        tentTailLoc = GLES30.glGetUniformLocation(tentProg, "uTailCol")
        tentAlphaLoc = GLES30.glGetUniformLocation(tentProg, "uAlpha")

        blurTexLoc = GLES30.glGetUniformLocation(blurProg, "uTex")
        blurDirLoc = GLES30.glGetUniformLocation(blurProg, "uDir")

        compSceneLoc = GLES30.glGetUniformLocation(compProg, "uScene")
        compBloomLoc = GLES30.glGetUniformLocation(compProg, "uBloom")
    }

    private fun uploadStaticMesh(data: StaticMeshData): StaticGlMesh {
        val vaoArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        val bufs = IntArray(4)
        GLES30.glGenBuffers(4, bufs, 0)

        GLES30.glBindVertexArray(vaoArr[0])

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.positions.size * 4, GlHelpers.directFloatBuffer(data.positions), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.normals.size * 4, GlHelpers.directFloatBuffer(data.normals), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[2])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.uvs.size * 4, GlHelpers.directFloatBuffer(data.uvs), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[3])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 2, GlHelpers.directShortBuffer(data.indices), GLES30.GL_STATIC_DRAW)

        GLES30.glBindVertexArray(0)
        return StaticGlMesh(vaoArr[0], data.indices.size, bufs)
    }

    private fun initDynamicArmMesh() {
        val segs = JellySimulation.ARM_SEGS
        val cols = JellySimulation.ARM_COLS
        val idxList = ShortArray((segs - 1) * (cols - 1) * 6)
        var ii = 0
        for (s in 0 until segs - 1) {
            for (c in 0 until cols - 1) {
                val a = (s * cols + c).toShort()
                val b = (a + 1).toShort()
                val d = ((s + 1) * cols + c).toShort()
                val e = (d + 1).toShort()
                idxList[ii++] = a; idxList[ii++] = d; idxList[ii++] = b
                idxList[ii++] = b; idxList[ii++] = d; idxList[ii++] = e
            }
        }
        armIndexCount = idxList.size

        val uvArr = FloatArray(segs * cols * 2)
        for (s in 0 until segs) {
            val v = s.toFloat() / (segs - 1).toFloat()
            for (c in 0 until cols) {
                val u = (c.toFloat() / (cols - 1).toFloat()) * 2f - 1f
                val k = (s * cols + c) * 2
                uvArr[k] = u
                uvArr[k + 1] = v
            }
        }

        val vaoArr = IntArray(1)
        val bufs = IntArray(4)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(4, bufs, 0)
        armVao = vaoArr[0]
        armPosVbo = bufs[0]
        armNormVbo = bufs[1]
        armUvVbo = bufs[2]
        armIdxVbo = bufs[3]

        GLES30.glBindVertexArray(armVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, armPosVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, armPosArr.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, armNormVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, armNormArr.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, armUvVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, uvArr.size * 4, GlHelpers.directFloatBuffer(uvArr), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, armIdxVbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxList.size * 2, GlHelpers.directShortBuffer(idxList), GLES30.GL_STATIC_DRAW)
        GLES30.glBindVertexArray(0)
    }

    private fun initDynamicTentacleMesh() {
        val segs = JellySimulation.TENT_SEGS
        val idxList = ShortArray((segs - 1) * 6)
        var ii = 0
        for (s in 0 until segs - 1) {
            val a = (s * 2).toShort()
            val b = (a + 1).toShort()
            val c = (a + 2).toShort()
            val d = (a + 3).toShort()
            idxList[ii++] = a; idxList[ii++] = c; idxList[ii++] = b
            idxList[ii++] = b; idxList[ii++] = c; idxList[ii++] = d
        }
        tentIndexCount = idxList.size

        val uvArr = FloatArray(segs * 4)
        for (s in 0 until segs) {
            val v = s.toFloat() / (segs - 1).toFloat()
            uvArr[s * 4 + 0] = -1f
            uvArr[s * 4 + 1] = v
            uvArr[s * 4 + 2] = 1f
            uvArr[s * 4 + 3] = v
        }

        val vaoArr = IntArray(1)
        val bufs = IntArray(3)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(3, bufs, 0)
        tentVao = vaoArr[0]
        tentPosVbo = bufs[0]
        tentUvVbo = bufs[1]
        tentIdxVbo = bufs[2]

        GLES30.glBindVertexArray(tentVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, tentPosVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, tentPosArr.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, tentUvVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, uvArr.size * 4, GlHelpers.directFloatBuffer(uvArr), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, tentIdxVbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxList.size * 2, GlHelpers.directShortBuffer(idxList), GLES30.GL_STATIC_DRAW)
        GLES30.glBindVertexArray(0)
    }
}
