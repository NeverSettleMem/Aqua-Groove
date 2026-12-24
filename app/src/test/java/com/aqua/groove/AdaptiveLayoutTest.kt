package com.aqua.groove

import android.content.res.Configuration
import androidx.compose.ui.unit.dp
import com.aqua.groove.core.util.AquaQuotes
import com.aqua.groove.domain.model.NeteaseUser
import com.aqua.groove.domain.model.NeteaseVipTier
import com.aqua.groove.ui.adaptive.AdaptiveLayoutMode
import com.aqua.groove.ui.adaptive.resolveAdaptiveLayoutSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AdaptiveLayoutTest {

    @Test
    fun resolveMode_distinguishesAllFourFormFactorsWithStretchedGrids() {
        val phonePortrait = resolveAdaptiveLayoutSpec(
            windowWidthDp = 412.dp,
            windowHeightDp = 915.dp,
            smallestScreenWidthDp = 412,
            orientation = Configuration.ORIENTATION_PORTRAIT
        )
        assertEquals(AdaptiveLayoutMode.PHONE_PORTRAIT, phonePortrait.mode)
        assertFalse(phonePortrait.mode.isLandscape)
        assertEquals(2, phonePortrait.playlistGridColumns)

        val phoneLandscape = resolveAdaptiveLayoutSpec(
            windowWidthDp = 915.dp,
            windowHeightDp = 412.dp,
            smallestScreenWidthDp = 412,
            orientation = Configuration.ORIENTATION_LANDSCAPE
        )
        assertEquals(AdaptiveLayoutMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertTrue(phoneLandscape.mode.isLandscape)
        assertEquals(4, phoneLandscape.playlistGridColumns)

        val tabletPortrait = resolveAdaptiveLayoutSpec(
            windowWidthDp = 800.dp,
            windowHeightDp = 1280.dp,
            smallestScreenWidthDp = 800,
            orientation = Configuration.ORIENTATION_PORTRAIT
        )
        assertEquals(AdaptiveLayoutMode.TABLET_PORTRAIT, tabletPortrait.mode)
        assertTrue(tabletPortrait.mode.isTablet)
        assertEquals(3, tabletPortrait.playlistGridColumns)

        val tabletLandscape = resolveAdaptiveLayoutSpec(
            windowWidthDp = 1280.dp,
            windowHeightDp = 800.dp,
            smallestScreenWidthDp = 800,
            orientation = Configuration.ORIENTATION_LANDSCAPE
        )
        assertEquals(AdaptiveLayoutMode.TABLET_LANDSCAPE, tabletLandscape.mode)
        assertTrue(tabletLandscape.mode.isLandscape)
        assertTrue(tabletLandscape.mode.isTablet)
        assertEquals(5, tabletLandscape.playlistGridColumns)
    }

    @Test
    fun vipTier_mapsSvipVipAndNormalAccurately() {
        val svip = NeteaseUser(uid = 1L, nickname = "Alice", avatarUrl = "", vipType = 11, isSvip = true)
        val vip = NeteaseUser(uid = 2L, nickname = "Bob", avatarUrl = "", vipType = 11, isSvip = false)
        val normal = NeteaseUser(uid = 3L, nickname = "Carol", avatarUrl = "", vipType = 0, isSvip = false)

        assertEquals(NeteaseVipTier.SVIP, svip.vipTier)
        assertEquals("黑胶SVIP", svip.vipBadgeText)
        assertEquals(NeteaseVipTier.VIP, vip.vipTier)
        assertEquals("黑胶VIP", vip.vipBadgeText)
        assertEquals(NeteaseVipTier.NORMAL, normal.vipTier)
        assertEquals("普通用户", normal.vipBadgeText)
    }

    @Test
    fun aquaQuotes_formatsChineseDateAndHasLargeUniqueLibrary() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 24)
        }
        assertEquals("12月24日", AquaQuotes.currentDateText(cal))
        assertEquals("星期四", AquaQuotes.currentWeekdayText(cal))
        assertTrue("Expected at least 365 quotes, got ${AquaQuotes.totalCount}", AquaQuotes.totalCount >= 365)
        val seen = HashSet<String>(AquaQuotes.totalCount)
        for (i in 0 until AquaQuotes.totalCount) {
            val q = AquaQuotes.quoteForDayOffset(i, cal).text
            assertTrue(q.isNotBlank())
            assertTrue("Duplicate quote detected: $q", seen.add(q))
        }
    }
}
