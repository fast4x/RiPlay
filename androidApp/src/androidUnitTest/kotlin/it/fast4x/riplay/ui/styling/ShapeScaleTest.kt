package it.fast4x.riplay.ui.styling

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.enums.ThumbnailRoundness
import kotlin.test.Test
import kotlin.test.assertEquals

class ShapeScaleTest {

    @Test
    fun `radius mapping matches the user facing scale`() {
        assertEquals(0.dp, ThumbnailRoundness.None.radius)
        assertEquals(4.dp, ThumbnailRoundness.Light.radius)
        assertEquals(8.dp, ThumbnailRoundness.Medium.radius)
        assertEquals(12.dp, ThumbnailRoundness.Heavy.radius)
    }

    @Test
    fun `content shape is derived from the selected radius`() {
        assertEquals(RectangleShape, ThumbnailRoundness.None.shape())
        assertEquals(RoundedCornerShape(4.dp), ThumbnailRoundness.Light.shape())
        assertEquals(RoundedCornerShape(8.dp), ThumbnailRoundness.Medium.shape())
        assertEquals(RoundedCornerShape(12.dp), ThumbnailRoundness.Heavy.shape())
    }

    @Test
    fun `structural layers add their offsets to the user radius`() {
        assertEquals(RoundedCornerShape(12.dp), ThumbnailRoundness.Medium.surfaceShape())
        assertEquals(RoundedCornerShape(16.dp), ThumbnailRoundness.Medium.dialogShape())
        assertEquals(
            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ThumbnailRoundness.Medium.sheetShape()
        )
        assertEquals(RoundedCornerShape(4.dp), ThumbnailRoundness.None.surfaceShape())
    }

    @Test
    fun `legacy saved radii are normalized to the current scale`() {
        assertEquals(0, normalizeRadiusDp(0))
        assertEquals(4, normalizeRadiusDp(2))
        assertEquals(4, normalizeRadiusDp(4))
        assertEquals(8, normalizeRadiusDp(8))
        assertEquals(12, normalizeRadiusDp(12))
        assertEquals(12, normalizeRadiusDp(16))
    }

    @Test
    fun `saved radius maps back to the matching roundness`() {
        assertEquals(ThumbnailRoundness.None, thumbnailRoundnessFromRadius(0))
        assertEquals(ThumbnailRoundness.Light, thumbnailRoundnessFromRadius(4))
        assertEquals(ThumbnailRoundness.Medium, thumbnailRoundnessFromRadius(8))
        assertEquals(ThumbnailRoundness.Heavy, thumbnailRoundnessFromRadius(12))
        assertEquals(ThumbnailRoundness.Heavy, thumbnailRoundnessFromRadius(16))
    }
}
