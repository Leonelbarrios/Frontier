package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved VBO mesh: 14 floats per vertex ->
 * x, y, z, nx, ny, nz, r, g, b, roughness (0.08..1.0), metallic (0..1), aoOrEmissive (0.25..1.0 AO, >1 emissive), u, v
 *
 * Runs cleanly on OpenGL ES 2.0 (standard VBOs) and automatically accelerates via ES 3.0 VAOs when supported.
 */
class GpuMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    private var vboId: Int = 0
    private var vaoId: Int = 0
    private var buffer: FloatBuffer? = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun uploadIfNeeded(shader: ShaderProgram? = null) {
        if (vboId != 0) return
        val buf = buffer ?: return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, buf.capacity() * 4, buf, GLES20.GL_STATIC_DRAW)
            if (useVaoIfSupported && shader != null && shader.programId != 0) {
                val vaos = IntArray(1)
                GLES30.glGenVertexArrays(1, vaos, 0)
                val genErr = GLES20.glGetError()
                if (vaos[0] != 0 && genErr == GLES20.GL_NO_ERROR) {
                    vaoId = vaos[0]
                    GLES30.glBindVertexArray(vaoId)
                    bindVertexAttribs(shader)
                    GLES30.glBindVertexArray(0)
                    if (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
                        GLES30.glDeleteVertexArrays(1, vaos, 0)
                        vaoId = 0
                        useVaoIfSupported = false
                    }
                } else {
                    vaoId = 0
                    useVaoIfSupported = false
                }
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            // Release CPU-side native heap copy now that data resides in GPU VBO
            buffer = null
        }
    }

    private fun bindVertexAttribs(shader: ShaderProgram) {
        val stride = FLOATS_PER_VERTEX * 4
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, 0)

        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)

        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, stride, 6 * 4)

        if (shader.aMaterial >= 0) {
            GLES20.glEnableVertexAttribArray(shader.aMaterial)
            GLES20.glVertexAttribPointer(shader.aMaterial, 3, GLES20.GL_FLOAT, false, stride, 9 * 4)
        }

        if (shader.aTexCoord >= 0) {
            GLES20.glEnableVertexAttribArray(shader.aTexCoord)
            GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, stride, 12 * 4)
        }
    }

    fun draw(shader: ShaderProgram) {
        if (vertexCount <= 0) return
        uploadIfNeeded(shader)
        if (vboId == 0) return
        if (vaoId != 0 && useVaoIfSupported) {
            GLES30.glBindVertexArray(vaoId)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES30.glBindVertexArray(0)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            bindVertexAttribs(shader)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun dispose() {
        buffer = null
        if (vaoId != 0) {
            if (useVaoIfSupported) {
                GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
            }
            vaoId = 0
        }
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }

    companion object {
        const val FLOATS_PER_VERTEX = 14
        @Volatile var useVaoIfSupported: Boolean = false
    }
}

class MeshBuilder(initialFloats: Int = 4096) {
    private var data = FloatArray(initialFloats)
    private var size = 0

    private var matRoughness = 0.78f
    private var matMetallic = 0.05f
    private var matAo = 1.0f
    private var activeTile = AtlasTile.MASONRY_PLASTER
    private var tileUv = activeTile.uvBounds()

    fun setTile(tile: AtlasTile): MeshBuilder {
        activeTile = tile
        tileUv = tile.uvBounds()
        return this
    }

    fun setMaterial(roughness: Float, metallic: Float, ao: Float = 1.0f): MeshBuilder {
        matRoughness = roughness.coerceIn(0.08f, 1.0f)
        matMetallic = metallic.coerceIn(0.0f, 1.0f)
        matAo = ao.coerceIn(0.25f, 3.0f)
        return this
    }

    fun setCloth(ao: Float = 1.0f) = setTile(AtlasTile.WOOL_CLOTH).setMaterial(0.88f, 0.02f, ao)
    fun setCanvas(ao: Float = 1.0f) = setTile(AtlasTile.CANVAS_WEAVE).setMaterial(0.90f, 0.01f, ao)
    fun setLeather(ao: Float = 1.0f) = setTile(AtlasTile.LEATHER_GRAIN).setMaterial(0.56f, 0.06f, ao)
    fun setSkin(ao: Float = 1.0f) = setTile(AtlasTile.SKIN_SOFT).setMaterial(0.76f, 0.01f, ao)
    fun setWood(ao: Float = 1.0f) = setTile(AtlasTile.WALNUT_WOOD).setMaterial(0.70f, 0.02f, ao)
    fun setSteel(ao: Float = 1.0f) = setTile(AtlasTile.GUNMETAL).setMaterial(0.32f, 0.85f, ao)
    fun setPaintedMetal(ao: Float = 1.0f) = setTile(AtlasTile.ARMOR_PLATE).setMaterial(0.46f, 0.42f, ao)
    fun setGlass(ao: Float = 1.0f) = setTile(AtlasTile.OPTIC_GLASS).setMaterial(0.14f, 0.25f, ao)
    fun setStone(ao: Float = 1.0f) = setTile(AtlasTile.MASONRY_PLASTER).setMaterial(0.84f, 0.02f, ao)
    fun setBrick(ao: Float = 1.0f) = setTile(AtlasTile.BRICKWORK).setMaterial(0.86f, 0.02f, ao)
    fun setRoofTile(ao: Float = 1.0f) = setTile(AtlasTile.TERRACOTTA_TILE).setMaterial(0.78f, 0.02f, ao)
    fun setConcrete(ao: Float = 1.0f) = setTile(AtlasTile.CONCRETE_BUNKER).setMaterial(0.88f, 0.03f, ao)
    fun setCobble(ao: Float = 1.0f) = setTile(AtlasTile.COBBLESTONE).setMaterial(0.82f, 0.03f, ao)
    fun setEarth(ao: Float = 1.0f) = setTile(AtlasTile.EARTH_TURF).setMaterial(0.92f, 0.01f, ao)
    fun setBark(ao: Float = 1.0f) = setTile(AtlasTile.BARK_TIMBER).setMaterial(0.86f, 0.01f, ao)
    fun setFoliage(ao: Float = 1.0f) = setTile(AtlasTile.FOLIAGE_LEAVES).setMaterial(0.84f, 0.01f, ao)
    fun setEmissive(boost: Float = 1.9f) = setTile(AtlasTile.SKIN_SOFT).setMaterial(0.4f, 0.0f, boost)

    private fun ensure(needed: Int) {
        if (size + needed > data.size) {
            data = data.copyOf(maxOf(data.size * 2, size + needed))
        }
    }

    private fun mapU(localU: Float): Float = tileUv[0] + (tileUv[2] - tileUv[0]) * localU.coerceIn(0f, 1f)
    private fun mapV(localV: Float): Float = tileUv[1] + (tileUv[3] - tileUv[1]) * localV.coerceIn(0f, 1f)

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        roughness: Float = matRoughness,
        metallic: Float = matMetallic,
        ao: Float = matAo,
        u: Float = (tileUv[0] + tileUv[2]) * 0.5f,
        v: Float = (tileUv[1] + tileUv[3]) * 0.5f
    ) {
        ensure(GpuMesh.FLOATS_PER_VERTEX)
        data[size++] = x; data[size++] = y; data[size++] = z
        data[size++] = nx; data[size++] = ny; data[size++] = nz
        data[size++] = r; data[size++] = g; data[size++] = b
        data[size++] = roughness; data[size++] = metallic; data[size++] = ao
        data[size++] = u; data[size++] = v
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        ao1: Float = matAo, ao2: Float = matAo, ao3: Float = matAo,
        u1: Float = mapU(0f), v1: Float = mapV(0f),
        u2: Float = mapU(1f), v2: Float = mapV(0f),
        u3: Float = mapU(0.5f), v3: Float = mapV(1f)
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-5f) {
            nx /= len; ny /= len; nz /= len
        } else {
            nx = 0f; ny = 1f; nz = 0f
        }
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, matRoughness, matMetallic, ao1, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, matRoughness, matMetallic, ao2, u2, v2)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, matRoughness, matMetallic, ao3, u3, v3)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float,
        aoBot: Float = matAo, aoTop: Float = matAo
    ) {
        val u0 = tileUv[0]; val v0 = tileUv[1]
        val u1 = tileUv[2]; val v1 = tileUv[3]
        addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, aoBot, aoBot, aoTop, u0, v1, u1, v1, u1, v0)
        addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, aoBot, aoTop, aoTop, u0, v1, u1, v0, u0, v0)
    }

    /**
     * Tapered/chamfered prism (top & bottom scales can differ for realistic silhouettes!).
     */
    fun addTaperedBox(
        cx: Float, cy: Float, cz: Float,
        botW: Float, botD: Float, topW: Float, topD: Float, h: Float,
        r: Float, g: Float, b: Float,
        aoBase: Float = matAo
    ) {
        val bw = botW * 0.5f; val bd = botD * 0.5f
        val tw = topW * 0.5f; val td = topD * 0.5f
        val y0 = cy - h * 0.5f
        val y1 = cy + h * 0.5f
        val aoLow = (aoBase * 0.86f).coerceAtLeast(0.32f)

        addQuad(cx - bw, y0, cz + bd, cx + bw, y0, cz + bd, cx + tw, y1, cz + td, cx - tw, y1, cz + td, r, g, b, aoLow, aoBase)
        addQuad(cx + bw, y0, cz - bd, cx - bw, y0, cz - bd, cx - tw, y1, cz - td, cx + tw, y1, cz - td, r * 0.94f, g * 0.94f, b * 0.94f, aoLow, aoBase)
        addQuad(cx - bw, y0, cz - bd, cx - bw, y0, cz + bd, cx - tw, y1, cz + td, cx - tw, y1, cz - td, r * 0.90f, g * 0.90f, b * 0.90f, aoLow, aoBase)
        addQuad(cx + bw, y0, cz + bd, cx + bw, y0, cz - bd, cx + tw, y1, cz - td, cx + tw, y1, cz + td, r * 0.96f, g * 0.96f, b * 0.96f, aoLow, aoBase)
        addQuad(cx - tw, y1, cz + td, cx + tw, y1, cz + td, cx + tw, y1, cz - td, cx - tw, y1, cz - td, (r * 1.07f).coerceAtMost(1f), (g * 1.07f).coerceAtMost(1f), (b * 1.07f).coerceAtMost(1f), aoBase, aoBase)
        addQuad(cx - bw, y0, cz - bd, cx + bw, y0, cz - bd, cx + bw, y0, cz + bd, cx - bw, y0, cz + bd, r * 0.72f, g * 0.72f, b * 0.72f, aoLow, aoLow)
    }

    /**
     * Chamfered 8-sided prism — creates organic non-boxy torso, helmet, limb, and vehicle hull contours!
     */
    fun addChamferedPrism(
        cx: Float, cy: Float, cz: Float,
        botW: Float, botD: Float, topW: Float, topD: Float, h: Float,
        chamfer: Float,
        r: Float, g: Float, b: Float
    ) {
        val y0 = cy - h * 0.5f
        val y1 = cy + h * 0.5f
        val bhw = botW * 0.5f; val bhd = botD * 0.5f
        val thw = topW * 0.5f; val thd = topD * 0.5f
        val c = chamfer.coerceIn(0.05f, 0.42f)

        val bx = floatArrayOf(bhw * (1f - c), bhw, bhw, bhw * (1f - c), -bhw * (1f - c), -bhw, -bhw, -bhw * (1f - c))
        val bz = floatArrayOf(bhd, bhd * (1f - c), -bhd * (1f - c), -bhd, -bhd, -bhd * (1f - c), bhd * (1f - c), bhd)
        val tx = floatArrayOf(thw * (1f - c), thw, thw, thw * (1f - c), -thw * (1f - c), -thw, -thw, -thw * (1f - c))
        val tz = floatArrayOf(thd, thd * (1f - c), -thd * (1f - c), -thd, -thd, -thd * (1f - c), thd * (1f - c), thd)

        for (i in 0 until 8) {
            val j = (i + 1) % 8
            val shade = if (i % 2 == 1) 0.96f else 1.0f
            addQuad(
                cx + bx[i], y0, cz + bz[i],
                cx + bx[j], y0, cz + bz[j],
                cx + tx[j], y1, cz + tz[j],
                cx + tx[i], y1, cz + tz[i],
                r * shade, g * shade, b * shade,
                aoBot = (matAo * 0.88f).coerceAtLeast(0.32f),
                aoTop = matAo
            )
        }
        for (i in 0 until 8) {
            val j = (i + 1) % 8
            addTri(cx, y1, cz, cx + tx[i], y1, cz + tz[i], cx + tx[j], y1, cz + tz[j], (r * 1.06f).coerceAtMost(1f), (g * 1.06f).coerceAtMost(1f), (b * 1.06f).coerceAtMost(1f))
            addTri(cx, y0, cz, cx + bx[j], y0, cz + bz[j], cx + bx[i], y0, cz + bz[i], r * 0.78f, g * 0.78f, b * 0.78f)
        }
    }

    fun addBox(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float, r: Float, g: Float, b: Float) {
        addTaperedBox(cx, cy, cz, w, d, w, d, h, r, g, b)
    }

    /**
     * Rotated local box (pitchDeg around X, yawDeg around Y, rollDeg around Z) — for pitched roofs, rifle stocks, armor plates, wings.
     */
    fun addRotatedBox(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        pitchDeg: Float = 0f, yawDeg: Float = 0f, rollDeg: Float = 0f,
        r: Float, g: Float, b: Float
    ) {
        val hw = w * 0.5f; val hh = h * 0.5f; val hd = d * 0.5f
        val corners = arrayOf(
            floatArrayOf(-hw, -hh, hd), floatArrayOf(hw, -hh, hd), floatArrayOf(hw, hh, hd), floatArrayOf(-hw, hh, hd),
            floatArrayOf(-hw, -hh, -hd), floatArrayOf(hw, -hh, -hd), floatArrayOf(hw, hh, -hd), floatArrayOf(-hw, hh, -hd)
        )
        val pr = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val yr = Math.toRadians(yawDeg.toDouble()).toFloat()
        val rr = Math.toRadians(rollDeg.toDouble()).toFloat()
        val cp = cos(pr); val sp = sin(pr)
        val cyA = cos(yr); val syA = sin(yr)
        val cr = cos(rr); val sr = sin(rr)

        for (v in corners) {
            val x1 = v[0] * cr - v[1] * sr
            val y1 = v[0] * sr + v[1] * cr
            val z1 = v[2]
            val x2 = x1
            val y2 = y1 * cp - z1 * sp
            val z2 = y1 * sp + z1 * cp
            v[0] = cx + x2 * cyA + z2 * syA
            v[1] = cy + y2
            v[2] = cz - x2 * syA + z2 * cyA
        }

        fun q(i0: Int, i1: Int, i2: Int, i3: Int, shade: Float) {
            addQuad(
                corners[i0][0], corners[i0][1], corners[i0][2],
                corners[i1][0], corners[i1][1], corners[i1][2],
                corners[i2][0], corners[i2][1], corners[i2][2],
                corners[i3][0], corners[i3][1], corners[i3][2],
                (r * shade).coerceAtMost(1f), (g * shade).coerceAtMost(1f), (b * shade).coerceAtMost(1f)
            )
        }
        q(0, 1, 2, 3, 1.0f)
        q(5, 4, 7, 6, 0.94f)
        q(4, 0, 3, 7, 0.90f)
        q(1, 5, 6, 2, 0.96f)
        q(3, 2, 6, 7, 1.06f)
        q(4, 5, 1, 0, 0.76f)
    }

    fun addCylinder(
        cx: Float, cy: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int = 8,
        r: Float, g: Float, b: Float,
        axis: Int = 1 // 0=X, 1=Y, 2=Z
    ) {
        val h2 = height * 0.5f
        for (i in 0 until segments) {
            val a0 = (2.0 * Math.PI * i / segments).toFloat()
            val a1 = (2.0 * Math.PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            when (axis) {
                1 -> {
                    val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
                    val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
                    val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
                    val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop
                    addQuad(x1b, cy - h2, z1b, x0b, cy - h2, z0b, x0t, cy + h2, z0t, x1t, cy + h2, z1t, r, g, b)
                    if (radiusTop > 0.001f) addTri(cx, cy + h2, cz, x1t, cy + h2, z1t, x0t, cy + h2, z0t, (r * 1.05f).coerceAtMost(1f), (g * 1.05f).coerceAtMost(1f), (b * 1.05f).coerceAtMost(1f))
                    if (radiusBottom > 0.001f) addTri(cx, cy - h2, cz, x0b, cy - h2, z0b, x1b, cy - h2, z1b, r * 0.8f, g * 0.8f, b * 0.8f)
                }
                2 -> {
                    val x0b = cx + c0 * radiusBottom; val y0b = cy + s0 * radiusBottom
                    val x1b = cx + c1 * radiusBottom; val y1b = cy + s1 * radiusBottom
                    val x0t = cx + c0 * radiusTop; val y0t = cy + s0 * radiusTop
                    val x1t = cx + c1 * radiusTop; val y1t = cy + s1 * radiusTop
                    addQuad(x0b, y0b, cz - h2, x1b, y1b, cz - h2, x1t, y1t, cz + h2, x0t, y0t, cz + h2, r, g, b)
                    if (radiusTop > 0.001f) addTri(cx, cy, cz + h2, x0t, y0t, cz + h2, x1t, y1t, cz + h2, r, g, b)
                    if (radiusBottom > 0.001f) addTri(cx, cy, cz - h2, x1b, y1b, cz - h2, x0b, y0b, cz - h2, r * 0.8f, g * 0.8f, b * 0.8f)
                }
                else -> {
                    val y0b = cy + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
                    val y1b = cy + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
                    val y0t = cy + c0 * radiusTop; val z0t = cz + s0 * radiusTop
                    val y1t = cy + c1 * radiusTop; val z1t = cz + s1 * radiusTop
                    addQuad(cx - h2, y0b, z0b, cx - h2, y1b, z1b, cx + h2, y1t, z1t, cx + h2, y0t, z0t, r, g, b)
                    if (radiusTop > 0.001f) addTri(cx + h2, cy, cz, cx + h2, y0t, z0t, cx + h2, y1t, z1t, r, g, b)
                    if (radiusBottom > 0.001f) addTri(cx - h2, cy, cz, cx - h2, y1b, z1b, cx - h2, y0b, z0b, r * 0.8f, g * 0.8f, b * 0.8f)
                }
            }
        }
    }

    /**
     * Faceted low-poly ellipsoid/sphere (ideal for sculpted heads, smoke puffs, fireballs, foliage crowns, boulders).
     */
    fun addFacetedSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        latSteps: Int = 4, lonSteps: Int = 8,
        r: Float, g: Float, b: Float
    ) {
        for (i in 0 until latSteps) {
            val t0 = (-Math.PI * 0.5 + Math.PI * i / latSteps).toFloat()
            val t1 = (-Math.PI * 0.5 + Math.PI * (i + 1) / latSteps).toFloat()
            val y0 = cy + sin(t0) * ry; val rc0 = cos(t0)
            val y1 = cy + sin(t1) * ry; val rc1 = cos(t1)
            val latShade = 0.85f + 0.18f * ((i + 0.5f) / latSteps)

            for (j in 0 until lonSteps) {
                val p0 = (2.0 * Math.PI * j / lonSteps).toFloat()
                val p1 = (2.0 * Math.PI * (j + 1) / lonSteps).toFloat()

                val x00 = cx + cos(p0) * rc0 * rx; val z00 = cz + sin(p0) * rc0 * rz
                val x10 = cx + cos(p1) * rc0 * rx; val z10 = cz + sin(p1) * rc0 * rz
                val x01 = cx + cos(p0) * rc1 * rx; val z01 = cz + sin(p0) * rc1 * rz
                val x11 = cx + cos(p1) * rc1 * rx; val z11 = cz + sin(p1) * rc1 * rz

                val cr = (r * latShade).coerceAtMost(1f)
                val cg = (g * latShade).coerceAtMost(1f)
                val cb = (b * latShade).coerceAtMost(1f)
                if (i == 0) {
                    addTri(cx, y0, cz, x01, y1, z01, x11, y1, z11, cr, cg, cb)
                } else if (i == latSteps - 1) {
                    addTri(x10, y0, z10, x00, y0, z00, cx, y1, cz, cr, cg, cb)
                } else {
                    addQuad(x10, y0, z10, x00, y0, z00, x01, y1, z01, x11, y1, z11, cr, cg, cb)
                }
            }
        }
    }

    /**
     * Flat ring / annulus — used for shockwave blasts, wheel rims, helmet brims, and parachute canopies.
     */
    fun addRing(
        cx: Float, cy: Float, cz: Float,
        innerR: Float, outerR: Float, thickness: Float,
        segments: Int = 12,
        r: Float, g: Float, b: Float
    ) {
        val ht = thickness * 0.5f
        for (i in 0 until segments) {
            val a0 = (2.0 * Math.PI * i / segments).toFloat()
            val a1 = (2.0 * Math.PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            addQuad(
                cx + c0 * innerR, cy + ht, cz + s0 * innerR,
                cx + c1 * innerR, cy + ht, cz + s1 * innerR,
                cx + c1 * outerR, cy + ht, cz + s1 * outerR,
                cx + c0 * outerR, cy + ht, cz + s0 * outerR,
                r, g, b
            )
            addQuad(
                cx + c1 * outerR, cy - ht, cz + s1 * outerR,
                cx + c0 * outerR, cy - ht, cz + s0 * outerR,
                cx + c0 * outerR, cy + ht, cz + s0 * outerR,
                cx + c1 * outerR, cy + ht, cz + s1 * outerR,
                r * 0.85f, g * 0.85f, b * 0.85f
            )
        }
    }

    fun build(): GpuMesh = GpuMesh(data.copyOf(size))
}
