package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact 256x256 (RGB_565 = 128 KB GPU footprint + mipmaps) 4x4 procedural texture atlas.
 * Texels modulate vertex albedo around neutral luminance (~0.84..1.08) so every faction,
 * weapon finish, camo paint, and map biome preserves exact color accuracy while gaining crisp
 * tactile grain: wool twill, canvas sandbag weave, walnut wood, gunmetal, armor rivets,
 * plaster masonry, brickwork, terracotta roof tiles, cobblestones, earth/grass, and foliage.
 */
enum class AtlasTile(val col: Int, val row: Int) {
    WOOL_CLOTH(0, 0),
    CANVAS_WEAVE(1, 0),
    LEATHER_GRAIN(2, 0),
    SKIN_SOFT(3, 0),
    GUNMETAL(0, 1),
    ARMOR_PLATE(1, 1),
    WALNUT_WOOD(2, 1),
    OPTIC_GLASS(3, 1),
    MASONRY_PLASTER(0, 2),
    BRICKWORK(1, 2),
    TERRACOTTA_TILE(2, 2),
    CONCRETE_BUNKER(3, 2),
    COBBLESTONE(0, 3),
    EARTH_TURF(1, 3),
    BARK_TIMBER(2, 3),
    FOLIAGE_LEAVES(3, 3);

    fun uvBounds(insetFraction: Float = 0.03f): FloatArray {
        val tileSize = 1f / 4f
        val pad = tileSize * insetFraction
        val u0 = col * tileSize + pad
        val v0 = row * tileSize + pad
        val u1 = (col + 1) * tileSize - pad
        val v1 = (row + 1) * tileSize - pad
        return floatArrayOf(u0, v0, u1, v1)
    }
}

class TextureAtlas {
    var textureId: Int = 0
        private set

    fun uploadIfNeeded(): Int {
        if (textureId != 0) return textureId
        val bitmap = generateAtlasBitmap()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        textureId = ids[0]
        if (textureId != 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }
        bitmap.recycle()
        return textureId
    }

    fun bind(unit: Int = 0) {
        if (textureId == 0) uploadIfNeeded()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
    }

    fun dispose() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
    }

    companion object {
        const val ATLAS_SIZE = 256
        const val TILE_SIZE = 64

        /**
         * Pure JVM-safe procedural generator (can also be verified in Robolectric tests without EGL).
         */
        fun sampleTileLuminance(tile: AtlasTile, lx: Int, ly: Int): Float {
            val u = lx / TILE_SIZE.toFloat()
            val v = ly / TILE_SIZE.toFloat()
            val n1 = hash2(lx, ly, tile.ordinal * 31 + 7)
            val n2 = hash2(lx / 2, ly / 2, tile.ordinal * 17 + 3)

            return when (tile) {
                AtlasTile.WOOL_CLOTH -> {
                    val twill = if (((lx + ly) / 2) % 3 == 0) 0.04f else -0.025f
                    (0.97f + twill + (n1 - 0.5f) * 0.07f)
                }
                AtlasTile.CANVAS_WEAVE -> {
                    val warp = if (lx % 4 == 0) -0.06f else 0.02f
                    val weft = if (ly % 4 == 0) -0.05f else 0.02f
                    (0.98f + warp + weft + (n1 - 0.5f) * 0.06f)
                }
                AtlasTile.LEATHER_GRAIN -> {
                    val crease = sin(u * 19f + sin(v * 11f) * 1.4f) * 0.035f
                    (0.96f + crease + (n2 - 0.5f) * 0.09f)
                }
                AtlasTile.SKIN_SOFT -> {
                    (0.99f + (n1 - 0.5f) * 0.025f)
                }
                AtlasTile.GUNMETAL -> {
                    val brush = sin(v * 40f + n2 * 2f) * 0.035f + (hash2(lx / 4, ly, 91) - 0.5f) * 0.06f
                    val edgeWear = if (lx < 4 || lx > TILE_SIZE - 5) 0.05f else 0f
                    (0.97f + brush + edgeWear)
                }
                AtlasTile.ARMOR_PLATE -> {
                    val borderWear = if (lx in 2..3 || lx in 60..61 || ly in 2..3 || ly in 60..61) -0.07f else 0f
                    val rivet = ((lx == 6 || lx == 57) && (ly == 6 || ly == 57 || ly == 32))
                    val rivetBoost = if (rivet) 0.08f else 0f
                    val stipple = (n2 - 0.5f) * 0.07f
                    (0.98f + borderWear + rivetBoost + stipple)
                }
                AtlasTile.WALNUT_WOOD -> {
                    val rings = sin(v * 26f + sin(u * 6f) * 2.2f) * 0.07f
                    val streak = (hash2(lx / 6, ly, 43) - 0.5f) * 0.06f
                    (0.96f + rings + streak)
                }
                AtlasTile.OPTIC_GLASS -> {
                    val diag = 1.0f - abs(u - v) * 0.14f
                    (diag + 0.02f)
                }
                AtlasTile.MASONRY_PLASTER -> {
                    val blotch = (n2 - 0.5f) * 0.10f + sin(u * 9f) * cos(v * 9f) * 0.03f
                    val dampBottom = if (ly > 50) -0.06f * ((ly - 50) / 14f) else 0f
                    (0.98f + blotch + dampBottom)
                }
                AtlasTile.BRICKWORK -> {
                    val rowIdx = ly / 8
                    val mortarY = (ly % 8) == 0
                    val offset = if (rowIdx % 2 == 1) 8 else 0
                    val mortarX = ((lx + offset) % 16) == 0
                    if (mortarY || mortarX) 0.82f else (0.98f + (hash2((lx + offset) / 16, rowIdx, 55) - 0.5f) * 0.10f)
                }
                AtlasTile.TERRACOTTA_TILE -> {
                    val scallop = sin(u * 36f) * 0.06f
                    val lap = if (ly % 12 == 0) -0.10f else 0f
                    (0.98f + scallop + lap + (n1 - 0.5f) * 0.04f)
                }
                AtlasTile.CONCRETE_BUNKER -> {
                    val formSeam = if (ly % 16 == 0) -0.06f else 0f
                    val grit = (n1 - 0.5f) * 0.08f + (n2 - 0.5f) * 0.06f
                    (0.97f + formSeam + grit)
                }
                AtlasTile.COBBLESTONE -> {
                    val cellY = ly / 12
                    val off = if (cellY % 2 == 1) 7 else 0
                    val cx = ((lx + off) % 14) - 7
                    val cy = (ly % 12) - 6
                    val d = (cx * cx + cy * cy) / 48f
                    if (d > 0.78f) 0.80f else (1.03f - d * 0.12f + (hash2((lx + off) / 14, cellY, 77) - 0.5f) * 0.08f)
                }
                AtlasTile.EARTH_TURF -> {
                    val blade = if ((lx + ly * 2) % 7 == 0) 0.05f else -0.02f
                    (0.97f + blade + (n2 - 0.5f) * 0.12f)
                }
                AtlasTile.BARK_TIMBER -> {
                    val groove = sin(u * 38f + n2 * 1.6f) * 0.08f
                    (0.96f + groove + (n1 - 0.5f) * 0.06f)
                }
                AtlasTile.FOLIAGE_LEAVES -> {
                    val cluster = sin(u * 22f) * sin(v * 22f) * 0.07f
                    (0.98f + cluster + (n2 - 0.5f) * 0.11f)
                }
            }.coerceIn(0.74f, 1.12f)
        }

        private fun hash2(x: Int, y: Int, seed: Int): Float {
            var h = x * 374761393 + y * 668265263 + seed * 1442695041
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return (h and 0xFFFF) / 65535f
        }

        fun generateAtlasBitmap(): Bitmap {
            val pixels = IntArray(ATLAS_SIZE * ATLAS_SIZE)
            for (tile in AtlasTile.entries) {
                val baseX = tile.col * TILE_SIZE
                val baseY = tile.row * TILE_SIZE
                for (ly in 0 until TILE_SIZE) {
                    val py = baseY + ly
                    val rowOffset = py * ATLAS_SIZE
                    for (lx in 0 until TILE_SIZE) {
                        val lum = sampleTileLuminance(tile, lx, ly)
                        val c = (lum * 238f).toInt().coerceIn(0, 255)
                        // Subtle warm/cool nuance per material family while preserving neutral tint
                        val r = when (tile) {
                            AtlasTile.WALNUT_WOOD, AtlasTile.TERRACOTTA_TILE, AtlasTile.LEATHER_GRAIN -> (c * 1.03f).toInt().coerceAtMost(255)
                            AtlasTile.GUNMETAL, AtlasTile.OPTIC_GLASS -> (c * 0.97f).toInt()
                            else -> c
                        }
                        val b = when (tile) {
                            AtlasTile.GUNMETAL, AtlasTile.OPTIC_GLASS -> (c * 1.03f).toInt().coerceAtMost(255)
                            AtlasTile.WALNUT_WOOD, AtlasTile.EARTH_TURF -> (c * 0.95f).toInt()
                            else -> c
                        }
                        pixels[rowOffset + baseX + lx] = Color.rgb(r, c, b)
                    }
                }
            }
            return Bitmap.createBitmap(pixels, ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.RGB_565)
        }
    }
}
