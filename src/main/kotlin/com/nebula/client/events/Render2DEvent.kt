package com.nebula.client.events

/**
 * Posted once per frame, after the game has drawn its own overlay, in scaled
 * GUI coordinates. This is the only place the HUD may draw.
 */
class Render2DEvent(val width: Int, val height: Int) : Event()
