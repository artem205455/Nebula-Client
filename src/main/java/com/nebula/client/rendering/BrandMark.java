package com.nebula.client.rendering;

import dev.xavier.stein.loader.api.Mesh;
import dev.xavier.stein.loader.api.Render;

/**
 * The Nebula mark, in the game.
 *
 * <p>Provenance: this is a port of {@code brand/logo.svg}, itself a vector of
 * the product's mark, {@code Nebula-Launcher/cpp/design/logo.png}. The geometry
 * is that file's, in its 1024 × 1024 view box: a lit right face
 * (512,56) (952,968) (676,968) (512,616), a shaded left face
 * (512,56) (512,616) (348,968) (72,968) and the crossbar
 * (348,968) (512,616) (676,968) (512,928). Nothing is redrawn by eye and no
 * new mark is invented; the SVG travels with the client so the two can be
 * compared.</p>
 *
 * <p>The mark is one static mesh of three coloured quads, built once and drawn
 * through Stein GFX at any transform ({@link Render#mesh}). The old
 * fixed-function {@code glBegin(GL_QUADS)} is gone: under Stein GFX a mod that
 * calls OpenGL directly may draw nothing.</p>
 */
public final class BrandMark {

    private static final float VB = 1024.0F;

    private static Mesh mesh;

    private BrandMark() {
    }

    /** Draws the mark in a {@code size} × {@code size} box whose top-left is (x, y). */
    public static void draw(float x, float y, float size) {
        if (size <= 0.0F) {
            return;
        }
        Render.push();
        try {
            Render.translate(x, y);
            Render.scale(size);
            Render.mesh(mesh());
        } finally {
            Render.pop();
        }
    }

    private static Mesh mesh() {
        if (mesh == null || mesh.isReleased()) {
            Mesh.Builder builder = Mesh.builder(Mesh.Primitive.QUADS, Mesh.Format.COLOR);
            // The lit right face, cyan at the apex and the accent at the base.
            quad(builder,
                    512, 56, 0xFF6FE3FF,
                    952, 968, 0xFF168CFF,
                    676, 968, 0xFF168CFF,
                    512, 616, 0xFF35B8FF);
            // The shaded left face.
            quad(builder,
                    512, 56, 0xFF35B8FF,
                    512, 616, 0xFF168CFF,
                    348, 968, 0xFF0B3E86,
                    72, 968, 0xFF0B3E86);
            // The crossbar, the one lit stroke across the mark.
            quad(builder,
                    348, 968, 0xFF168CFF,
                    512, 616, 0xFF35B8FF,
                    676, 968, 0xFF168CFF,
                    512, 928, 0xFF6FE3FF);
            mesh = builder.build();
        }
        return mesh;
    }

    private static void quad(Mesh.Builder builder,
            float ax, float ay, int aColour,
            float bx, float by, int bColour,
            float cx, float cy, int cColour,
            float dx, float dy, int dColour) {
        builder.vertex(ax / VB, ay / VB, 0.0D).color(aColour);
        builder.vertex(bx / VB, by / VB, 0.0D).color(bColour);
        builder.vertex(cx / VB, cy / VB, 0.0D).color(cColour);
        builder.vertex(dx / VB, dy / VB, 0.0D).color(dColour);
    }
}
