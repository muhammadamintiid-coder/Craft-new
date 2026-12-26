package com.muhammadamin.craft.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTapTest {
    @Test fun normalTapChangesCell() {
        assertTrue(isLayoutTap(moved = false, pinching = false, durationMillis = 120))
    }
    @Test fun dragNeverPaints() {
        assertFalse(isLayoutTap(moved = true, pinching = false, durationMillis = 120))
    }
    @Test fun pinchOnlyZooms() {
        assertFalse(isLayoutTap(moved = false, pinching = true, durationMillis = 120))
    }
    @Test fun longPressIsNotTap() {
        assertFalse(isLayoutTap(moved = false, pinching = false, durationMillis = 1500))
    }
}
