package com.nebula.client.hud

import com.nebula.client.core.Client
import com.nebula.client.events.Render2DEvent
import com.nebula.client.modules.HudModule
import com.nebula.client.rendering.Colors
import com.nebula.client.rendering.Render2D
import java.util.ArrayList
import java.util.TreeSet
import net.minecraft.client.Minecraft

/**
 * Draws the HUD elements the player switched on, at the interface scale, in
 * the order they were registered.
 *
 * The HUD owns nothing: positions, scale and toggles live on the modules, so
 * the editor, the ClickGUI and the config all see the same state without a
 * copy to keep in step. Each element is drawn inside its own matrix — a
 * translation to its position and its own scale — which is what lets one
 * element be larger than another without a second set of coordinates for every
 * module.
 */
class HudManager {

    private val mc = Minecraft.getMinecraft()
    private var lastViewportWidth = -1
    private var lastViewportHeight = -1
    private var lastInterfaceScale = -1.0F
    private var lastLayoutSignature = Long.MIN_VALUE

    init {
        Client.get().events().subscribe(Render2DEvent::class.java) { event -> onRender(event) }
    }

    private fun onRender(event: Render2DEvent) {
        if (mc.gameSettings.hideGUI) {
            return
        }
        if (mc.currentScreen is HudEditorScreen || mc.currentScreen is net.minecraft.client.gui.GuiIngameMenu || mc.currentScreen is com.nebula.client.clickgui.ClickGuiScreen) {
            // The editor draws the elements itself, at their real positions.
            return
        }
        if (Client.get().optimizations().isHudCaching() &&
            Client.get().optimizations().isDebugSkip() &&
            mc.gameSettings.showDebugInfo
        ) {
            return
        }
        drawAll()
    }

    /** Every enabled element, at its position and scale. Used by the HUD and its editor. */
    fun drawAll() {
        val settings = Client.get().config().interfaceSettings()
        val scale = scale()
        val aggressive = Client.get().optimizations().isAggressiveHud()
        val elements = Client.get().modules().hud()
        if (!aggressive) clampAfterViewportChange(elements, scale)

        // Every matrix scope is paired in finally. A module render exception
        // must not leave the next overlay frame translated or scaled; the
        // renderer owns blend, texture and depth state, so no OpenGL attribute
        // is saved here.
        Render2D.push()
        try {
            Render2D.scale(scale)
            for (module in elements) {
                if (!module.isEnabled()) {
                    continue
                }
                val elementScale = module.getScale()
                Render2D.push()
                try {
                    Render2D.translate(module.getX().toFloat(), module.getY().toFloat())
                    if (elementScale != 1.0F) {
                        Render2D.scale(elementScale)
                    }
                    if (!aggressive && settings.isHudBackground() && module.usesHudPlate()) {
                        val h = module.getHeight()
                        val w = module.getWidth()
                        if (w > 0 && h > 0) {
                            Render2D.rounded(-PADDING, -PADDING, w + PADDING * 2, h + PADDING * 2,
                                settings.plateRadius(), Colors.alpha(Colors.BG, settings.plateAlpha()))
                            if (settings.hudRail.value && settings.plateAlpha() > 0) Render2D.rect(-PADDING, 3, 1, maxOf(1, h - 6),
                                Colors.alpha(Colors.accentSoft(), settings.plateAlpha()))
                        }
                    }
                    module.renderHud(0, 0)
                } finally {
                    Render2D.pop()
                }
            }
        } finally {
            Render2D.pop()
        }
    }

    /**
     * Re-clamps stored HUD positions only when the scaled viewport or global
     * HUD scale changes. This keeps saved elements visible after a resize
     * without doing bounds work for every element on every frame.
     */
    private fun clampAfterViewportChange(elements: List<HudModule>, scale: Float) {
        val screenWidth = Render2D.scaledWidth()
        val screenHeight = Render2D.scaledHeight()
        val viewportChanged = screenWidth != lastViewportWidth ||
            screenHeight != lastViewportHeight ||
            scale.compareTo(lastInterfaceScale) != 0
        if (viewportChanged) {
            for (element in elements) {
                clamp(element)
            }
            lastLayoutSignature = Long.MIN_VALUE
            lastViewportWidth = screenWidth
            lastViewportHeight = screenHeight
            lastInterfaceScale = scale
        }
        // The editor deliberately permits temporary overlap while the player
        // drags elements. The live HUD resolves it after the editor closes.
        if (mc.currentScreen !is HudEditorScreen) {
            resolveOverlapsIfNeeded(
                elements,
                (screenWidth / scale).toInt(),
                (screenHeight / scale).toInt(),
            )
        }
    }

    /** Keeps an element, at its own scale, inside the screen, in HUD units. */
    fun clamp(module: HudModule) {
        val scale = scale()
        val width = module.getScaledWidth()
        val height = module.getScaledHeight()
        val viewportWidth = (Render2D.scaledWidth() / scale).toInt()
        val viewportHeight = (Render2D.scaledHeight() / scale).toInt()
        module.setX(HudPlacement.clampOrigin(module.getX(), width, viewportWidth, PADDING))
        module.setY(HudPlacement.clampOrigin(module.getY(), height, viewportHeight, PADDING))
    }

    private fun resolveOverlapsIfNeeded(
        elements: List<HudModule>,
        viewportWidth: Int,
        viewportHeight: Int,
    ) {
        val signature = layoutSignature(elements, viewportWidth, viewportHeight)
        if (signature == lastLayoutSignature) {
            return
        }
        val placed = ArrayList<HudModule>()
        for (module in elements) {
            if (!module.isEnabled()) {
                continue
            }
            clamp(module)
            if (overlapsAny(module, placed)) {
                val position = nearestFreePosition(module, placed, viewportWidth, viewportHeight)
                if (position != null) {
                    module.setX(position[0])
                    module.setY(position[1])
                }
            }
            placed.add(module)
        }
        lastLayoutSignature = layoutSignature(elements, viewportWidth, viewportHeight)
    }

    private fun layoutSignature(
        elements: List<HudModule>,
        viewportWidth: Int,
        viewportHeight: Int,
    ): Long {
        var hash = 1469598103934665603L
        hash = (hash xor viewportWidth.toLong()) * 1099511628211L
        hash = (hash xor viewportHeight.toLong()) * 1099511628211L
        hash = (hash xor (if (Client.get().config().interfaceSettings().isHudBackground()) 1L else 0L)) *
            1099511628211L
        for (module in elements) {
            hash = (hash xor System.identityHashCode(module).toLong()) * 1099511628211L
            hash = (hash xor (if (module.isEnabled()) 1L else 0L)) * 1099511628211L
            hash = (hash xor module.getX().toLong()) * 1099511628211L
            hash = (hash xor module.getY().toLong()) * 1099511628211L
            hash = (hash xor module.getScaledWidth().toLong()) * 1099511628211L
            hash = (hash xor module.getScaledHeight().toLong()) * 1099511628211L
        }
        return hash
    }

    private fun overlapsAny(module: HudModule, placed: List<HudModule>): Boolean {
        for (other in placed) {
            if (rectanglesOverlap(
                    module.getX(), module.getY(),
                    module.getScaledWidth(), module.getScaledHeight(),
                    other.getX(), other.getY(),
                    other.getScaledWidth(), other.getScaledHeight(),
                )
            ) {
                return true
            }
        }
        return false
    }

    private fun collisionPadding(): Int {
        return if (Client.get().config().interfaceSettings().isHudBackground()) PADDING else 0
    }

    private fun rectanglesOverlap(
        ax: Int,
        ay: Int,
        aw: Int,
        ah: Int,
        bx: Int,
        by: Int,
        bw: Int,
        bh: Int,
    ): Boolean {
        val inset = collisionPadding()
        return HudPlacement.overlaps(
            ax - inset, ay - inset,
            aw + (inset * 2), ah + (inset * 2),
            bx - inset, by - inset,
            bw + (inset * 2), bh + (inset * 2), COLLISION_GAP,
        )
    }

    private fun nearestFreePosition(
        module: HudModule,
        placed: List<HudModule>,
        viewportWidth: Int,
        viewportHeight: Int,
    ): IntArray? {
        val elementWidth = module.getScaledWidth()
        val elementHeight = module.getScaledHeight()
        val inset = collisionPadding()
        val maxX = maxOf(PADDING, viewportWidth - elementWidth - PADDING)
        val maxY = maxOf(PADDING, viewportHeight - elementHeight - PADDING)
        val xs = TreeSet<Int>()
        val ys = TreeSet<Int>()
        xs.add(HudPlacement.clampOrigin(module.getX(), elementWidth, viewportWidth, PADDING))
        ys.add(HudPlacement.clampOrigin(module.getY(), elementHeight, viewportHeight, PADDING))
        xs.add(PADDING)
        xs.add(maxX)
        ys.add(PADDING)
        ys.add(maxY)

        for (other in placed) {
            xs.add(
                HudPlacement.clampOrigin(
                    other.getX() + other.getScaledWidth() + (inset * 2) + COLLISION_GAP,
                    elementWidth, viewportWidth, PADDING,
                ),
            )
            xs.add(
                HudPlacement.clampOrigin(
                    other.getX() - elementWidth - (inset * 2) - COLLISION_GAP,
                    elementWidth, viewportWidth, PADDING,
                ),
            )
            ys.add(
                HudPlacement.clampOrigin(
                    other.getY() + other.getScaledHeight() + (inset * 2) + COLLISION_GAP,
                    elementHeight, viewportHeight, PADDING,
                ),
            )
            ys.add(
                HudPlacement.clampOrigin(
                    other.getY() - elementHeight - (inset * 2) - COLLISION_GAP,
                    elementHeight, viewportHeight, PADDING,
                ),
            )
        }

        var bestX = -1
        var bestY = -1
        var bestDistance = Long.MAX_VALUE
        for (candidateX in xs) {
            for (candidateY in ys) {
                val x = candidateX
                val y = candidateY
                var collision = false
                for (other in placed) {
                    if (rectanglesOverlap(
                            x, y, elementWidth, elementHeight,
                            other.getX(), other.getY(),
                            other.getScaledWidth(), other.getScaledHeight(),
                        )
                    ) {
                        collision = true
                        break
                    }
                }
                if (collision) {
                    continue
                }
                val dx = (x - module.getX()).toLong()
                val dy = (y - module.getY()).toLong()
                val distance = (dx * dx) + (dy * dy)
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestX = x
                    bestY = y
                }
            }
        }
        return if (bestX < 0) null else intArrayOf(bestX, bestY)
    }

    fun scale(): Float {
        val mc = net.minecraft.client.Minecraft.getMinecraft()
        val guiUnitsPerPixel = Render2D.scaledWidth().coerceAtLeast(1).toFloat() /
            mc.displayWidth.coerceAtLeast(1)
        return Client.get().config().interfaceSettings().getHudScale().coerceAtLeast(0.25F) *
            2F * guiUnitsPerPixel
    }

    companion object {
        /** The installer's 4–6 px inset, in HUD units. */
        private const val PADDING = 2
        private const val COLLISION_GAP = 4

        /** The inset between an element's text and the surface behind it, in HUD units. */
        @JvmStatic
        fun padding(): Int = PADDING
    }
}
