package com.example

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.PaymentConfig
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.UserProfile
import com.example.ui.components.aspectRatioClamped
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EsportsLogicTest {

    @Test
    fun `tournament defaults to 12 team slots and upcoming status`() {
        val t = Tournament()
        assertEquals(12, t.slots)
        assertEquals(0, t.registeredCount)
        assertEquals("upcoming", t.status)
        assertEquals("Squad BR", t.mode)
    }

    @Test
    fun `user profile effectiveAdmin respects role bootstrap email and ban`() {
        val regularPlayer = UserProfile(email = "player@example.com", role = "player", banned = false)
        assertFalse(regularPlayer.effectiveAdmin)

        val roleAdmin = UserProfile(email = "mod@example.com", role = "admin", banned = false)
        assertTrue(roleAdmin.effectiveAdmin)

        val bootstrapAdmin = UserProfile(email = BOOTSTRAPPED_ADMIN_EMAIL.uppercase(), role = "player", banned = false)
        assertTrue(bootstrapAdmin.effectiveAdmin)

        val bannedAdmin = UserProfile(email = BOOTSTRAPPED_ADMIN_EMAIL, role = "admin", banned = true)
        assertFalse(bannedAdmin.effectiveAdmin)
    }

    @Test
    fun `profile completeness requires both ign and ffUid`() {
        assertFalse(UserProfile(ign = "Alpha").profileComplete)
        assertFalse(UserProfile(ffUid = "123456").profileComplete)
        assertTrue(UserProfile(ign = "Alpha", ffUid = "123456").profileComplete)
    }

    @Test
    fun `payment config and registration defaults are valid`() {
        val pay = PaymentConfig()
        assertEquals("payment", pay.id)
        assertTrue(pay.entryFeeNote.isNotBlank())

        val reg = Registration()
        assertEquals("pending", reg.status)
        assertEquals("jazzcash", reg.paymentMethod)
        assertTrue(reg.players.isEmpty())
    }

    @Test
    fun `aspectRatioClamped preserves normal ratios and clamps extremes`() {
        val wideBanner = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888).asImageBitmap()
        assertEquals(16f / 9f, wideBanner.aspectRatioClamped(), 0.01f)

        val tallScreenshot = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888).asImageBitmap()
        assertEquals(0.45f, tallScreenshot.aspectRatioClamped(minRatio = 0.45f, maxRatio = 2.2f), 0.001f)

        val ultraWide = Bitmap.createBitmap(3000, 400, Bitmap.Config.ARGB_8888).asImageBitmap()
        assertEquals(2.2f, ultraWide.aspectRatioClamped(minRatio = 0.45f, maxRatio = 2.2f), 0.001f)

        val ultraTall = Bitmap.createBitmap(100, 1000, Bitmap.Config.ARGB_8888).asImageBitmap()
        assertEquals(0.45f, ultraTall.aspectRatioClamped(minRatio = 0.45f, maxRatio = 2.2f), 0.001f)
    }
}
