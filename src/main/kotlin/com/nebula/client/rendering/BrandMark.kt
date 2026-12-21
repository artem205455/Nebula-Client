package com.nebula.client.rendering

import dev.xavier.stein.loader.api.Mesh
import dev.xavier.stein.loader.api.Render

/**
 * The Nebula mark, in the game.
 *
 * Provenance: this is a port of `brand/logo.svg`, itself a vector of the
 * product's mark, `Nebula-Launcher/cpp/design/logo.png`. The geometry is that
 * file's, in its 1024 × 1024 view box: a lit right face
 * (512,56) (952,968) (676,968) (512,616), a shaded left face
 * (512,56) (512,616) (348,968) (72,968) and the crossbar
 * (348,968) (512,616) (676,968) (512,928). Nothing is redrawn by eye and no
 * new mark is invented; the SVG travels with the client so the two can be
 * compared.
 *
 * The mark is one static mesh of three coloured quads, built once and drawn
 * through Stein GFX at any transform ([Render.mesh]). The old fixed-function
 * `glBegin(GL_QUADS)` is gone: under Stein GFX a mod that calls OpenGL
 * directly may draw nothing.
 */
object BrandMark {

    private const val VB = 1024.0F

    private var mesh: Mesh? = null

    /** Draws the mark in a `size` × `size` box whose top-left is (x, y). */
    @JvmStatic
    fun draw(x: Float, y: Float, size: Float) {
        if (size <= 0.0F) {
            return
        }
        Render.push()
        try {
            Render.translate(x, y)
            Render.scale(size)
            Render.mesh(mesh())
        } finally {
            Render.pop()
        }
    }

    private fun mesh(): Mesh {
        val current = mesh
        if (current != null && !current.isReleased()) {
            return current
        }
        val builder = Mesh.builder(Mesh.Primitive.QUADS, Mesh.Format.COLOR)
        // The lit right face, cyan at the apex and the accent at the base.
        quad(
            builder,
            512.0F, 56.0F, 0xFF6FE3FF.toInt(),
            952.0F, 968.0F, 0xFF168CFF.toInt(),
            676.0F, 968.0F, 0xFF168CFF.toInt(),
            512.0F, 616.0F, 0xFF35B8FF.toInt(),
        )
        // The shaded left face.
        quad(
            builder,
            512.0F, 56.0F, 0xFF35B8FF.toInt(),
            512.0F, 616.0F, 0xFF168CFF.toInt(),
            348.0F, 968.0F, 0xFF0B3E86.toInt(),
            72.0F, 968.0F, 0xFF0B3E86.toInt(),
        )
        // The crossbar, the one lit stroke across the mark.
        quad(
            builder,
            348.0F, 968.0F, 0xFF168CFF.toInt(),
            512.0F, 616.0F, 0xFF35B8FF.toInt(),
            676.0F, 968.0F, 0xFF168CFF.toInt(),
            512.0F, 928.0F, 0xFF6FE3FF.toInt(),
        )
        val built = builder.build()
        mesh = built
        return built
    }

    private fun quad(
        builder: Mesh.Builder,
        ax: Float,
        ay: Float,
        aColour: Int,
        bx: Float,
        by: Float,
        bColour: Int,
        cx: Float,
        cy: Float,
        cColour: Int,
        dx: Float,
        dy: Float,
        dColour: Int,
    ) {
        builder.vertex((ax / VB).toDouble(), (ay / VB).toDouble(), 0.0).color(aColour)
        builder.vertex((bx / VB).toDouble(), (by / VB).toDouble(), 0.0).color(bColour)
        builder.vertex((cx / VB).toDouble(), (cy / VB).toDouble(), 0.0).color(cColour)
        builder.vertex((dx / VB).toDouble(), (dy / VB).toDouble(), 0.0).color(dColour)
    }
}
