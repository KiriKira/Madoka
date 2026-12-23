package com.callagent.host.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneLayoutTest {
    private fun hinge(axis: FoldGeometry.Axis, start: Int, end: Int = start, separating: Boolean = true) =
        FoldGeometry(separating, axis, start, end)

    @Test
    fun roomFollowsTheWindowNotTheDevice() {
        assertEquals("a cover screen", WindowRoom.COMPACT, WindowRoom.of(416, 657))
        assertEquals("a 4:3 inner screen", WindowRoom.EXPANDED, WindowRoom.of(932, 704))
        assertEquals("the same one at a larger display size", WindowRoom.EXPANDED, WindowRoom.of(816, 616))
        assertEquals("held upright", WindowRoom.MEDIUM, WindowRoom.of(704, 932))
        assertEquals("the emulator's 7.6 inch foldable", WindowRoom.MEDIUM, WindowRoom.of(673, 841))
        assertEquals("a phone on its side is too low for two columns", WindowRoom.MEDIUM, WindowRoom.of(850, 390))
        assertEquals("a window too low for the pad under two search bars", WindowRoom.MEDIUM, WindowRoom.of(900, 500))
        assertEquals("half an unfolded screen", WindowRoom.COMPACT, WindowRoom.of(460, 704))
        assertTrue(WindowRoom.MEDIUM.floatsDialPad && WindowRoom.EXPANDED.floatsDialPad && !WindowRoom.COMPACT.floatsDialPad)
    }

    @Test
    fun panesMeetAtTheHingeOrInTheMiddle() {
        val flat = PaneLayout.split(1864, 0, 0, 176, 2f, null)
        assertEquals(PaneFrames(176, 932, 932, 1864), flat)
        assertEquals("a flat crease is where the panes meet", flat,
            PaneLayout.split(1864, 0, 0, 176, 2f, hinge(FoldGeometry.Axis.VERTICAL, 932, separating = false)))
        assertEquals("a bent one is kept clear", PaneFrames(176, 916, 948, 1864),
            PaneLayout.split(1864, 0, 0, 176, 2f, hinge(FoldGeometry.Axis.VERTICAL, 932)))
        assertEquals("a hinge outside a narrow window does not count", PaneFrames(176, 932, 932, 1864),
            PaneLayout.split(1864, 0, 0, 176, 2f, hinge(FoldGeometry.Axis.VERTICAL, 300)))
    }

    @Test
    fun aPageCrossesACreaseButNotAGap() {
        assertEquals(0 to 1400, PaneLayout.rows(0, 1400, hinge(FoldGeometry.Axis.HORIZONTAL, 700)))
        assertEquals(740 to 1500, PaneLayout.rows(0, 1500, hinge(FoldGeometry.Axis.HORIZONTAL, 700, 740)))
        assertEquals("an open keyboard may leave only the upper half", 0 to 700,
            PaneLayout.rows(0, 900, hinge(FoldGeometry.Axis.HORIZONTAL, 700, 740)))
    }

    @Test
    fun onATableTheDialPadLiesOnTheFlatHalf() {
        val crease = hinge(FoldGeometry.Axis.HORIZONTAL, 700)
        assertEquals(700 to 1500, PaneLayout.padRows(0, 1500, crease, neededHeight = 744))
        assertEquals("unless that half cannot hold it", 0 to 1400, PaneLayout.padRows(0, 1400, crease, neededHeight = 744))
        assertEquals(0 to 1500, PaneLayout.padRows(0, 1500, crease.copy(separating = false), neededHeight = 744))
    }

    @Test
    fun aPageKeepsClearOfThePadOnItsShorterSide() {
        fun cover(top: Int, bottom: Int) = PadCover.of(0, 0, 800, 1000, 500, top, 790, bottom, gap = 10)
        assertEquals(PadCover(bottom = 610), cover(400, 990))
        assertEquals(PadCover(top = 610), cover(10, 600))
        assertEquals("a pad over the other pane covers nothing here", PadCover.NONE,
            PadCover.of(0, 0, 500, 1000, 500, 400, 790, 990, gap = 10))
    }
}
