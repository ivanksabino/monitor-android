package dev.monitorcidadao.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorColors
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.designsystem.a11y.isHighContrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tokens fora do contrato alinhados com o iOS (D-18). */
@RunWith(RobolectricTestRunner::class)
class TokensTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `avatar escuro igual ao iOS`() {
        assertEquals(Color(0xFF22305A), MonitorColors.Dark.avatarBg)
        assertEquals(Color(0xFFD6E0FF), MonitorColors.Dark.avatarInk)
        assertEquals(Color(0xFFE3E8F6), MonitorColors.Light.avatarBg)
        assertEquals(Color(0xFF1A3A8F), MonitorColors.Light.avatarInk)
    }

    @Test
    fun `aumentar contraste usa as variantes do iOS nos dois temas`() {
        val claro = MonitorColors.altoContraste(MonitorColors.Light)
        assertEquals(Color(0xFF767B84), claro.border)
        assertEquals(Color(0xFF3A3D42), claro.muted)
        assertEquals(Color(0xFF5B5F66), claro.graphNeutral)
        assertEquals(MonitorColors.Light.ink, claro.ink)

        val escuro = MonitorColors.altoContraste(MonitorColors.Dark)
        assertEquals(Color(0xFF8A8F98), escuro.border)
        assertEquals(Color(0xFFC9CCD1), escuro.muted)
        assertEquals(Color(0xFF9A9FA7), escuro.graphNeutral)
        assertEquals(MonitorColors.Dark.accent, escuro.accent)
    }

    @Test
    fun `tema aplica o alto contraste quando pedido`() {
        var cores: MonitorColors? = null
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None, highContrast = true) {
                cores = Monitor.colors
            }
        }
        rule.waitForIdle()
        assertEquals(MonitorColors.altoContraste(MonitorColors.Light), cores)
    }

    @Test
    fun `nivel de contraste do sistema acima de zero conta como aumentar contraste`() {
        assertFalse(isHighContrast(null))
        assertFalse(isHighContrast(0f))
        assertTrue(isHighContrast(0.5f))
        assertTrue(isHighContrast(1f))
    }

    @Test
    fun `entrelinha do chip igual a do iOS`() {
        assertEquals(MonitorType.chip.fontSize.value * 1.2f, MonitorType.chip.lineHeight.value, 0.01f)
    }
}
