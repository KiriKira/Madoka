package com.callagent.host.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DialPadPlacementTest {
    private val area = DialPadPlacement.Area(left = 100, top = 50, right = 1100, bottom = 850)

    private fun DialPadPlacement.drop(x: Float, y: Float, velocity: Float = 0f) =
        dropped(area, width = 300, height = 400, x = x, y = y, velocityX = velocity, flingSpeed = 900f)

    @Test
    fun restsAgainstTheNearerEdgeAtTheHeightItWasLetGo() {
        val left = DialPadPlacement().drop(x = 200f, y = 250f)
        assertEquals(DialPadPlacement.Side.LEFT, left.side)
        assertEquals(0.5f, left.vertical, 0.001f)
        assertEquals(100f, left.x(area, 300), 0f)
        assertEquals(250f, left.y(area, 400), 0.01f)
        assertEquals(DialPadPlacement.Side.RIGHT, left.drop(x = 600f, y = 250f).side)
    }

    @Test
    fun aThrowDecidesTheSideEvenFromTheOtherHalf() {
        assertEquals(DialPadPlacement.Side.LEFT, DialPadPlacement().drop(x = 750f, y = 450f, velocity = -1200f).side)
        assertEquals(DialPadPlacement.Side.RIGHT, DialPadPlacement().drop(x = 120f, y = 450f, velocity = 1200f).side)
    }

    @Test
    fun theSamePlaceStaysInsideASmallerWindow() {
        val low = DialPadPlacement(vertical = 1f)
        val small = DialPadPlacement.Area(0, 0, 320, 380)
        assertEquals("a pad taller than its room starts at the top", 0f, low.y(small, 400), 0f)
        assertEquals(20f, low.x(small, 300), 0f)
        assertEquals("and a drop there keeps the height remembered", 0.4f,
            DialPadPlacement(vertical = 0.4f).dropped(small, 300, 400, 0f, 0f, 0f, 900f).vertical, 0f)
    }

    @Test
    fun switchingSidesKeepsTheHeight() {
        assertEquals(DialPadPlacement(DialPadPlacement.Side.LEFT, 0.3f), DialPadPlacement(vertical = 0.3f).switched())
    }
}
