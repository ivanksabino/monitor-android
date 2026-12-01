package dev.monitorcidadao.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.monitorcidadao.core.designsystem.MonitorColors
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 04-entenda.md § Critério de pronto: card escuro do mito com contraste ≥ 4,5:1 nos dois temas, e os rótulos coloridos
 * dos blocos ("Não faz" em `text/warning`, "Você pode" em accent) legíveis sobre o card e sobre a caixa `bg/canvas`.
 * Também com "Aumentar contraste" (as variantes só mudam borda, muted e gráfico).
 */
class ContrasteEntendaTest {
    private fun contraste(a: Color, b: Color): Double {
        val (claro, escuro) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (claro + 0.05) / (escuro + 0.05)
    }

    private val temas = listOf(MonitorColors.Light, MonitorColors.Dark).flatMap { listOf(it, MonitorColors.altoContraste(it)) }

    @Test
    fun `mito - pergunta, resposta e overline com pelo menos 4,5 para 1 nos dois temas`() {
        temas.forEach { c ->
            listOf(c.dataInk, c.dataMuted).forEach { texto ->
                val r = contraste(texto, c.bgInverse)
                assertTrue(r >= 4.5, "texto $texto sobre ${c.bgInverse} (dark=${c.isDark}): $r")
            }
        }
    }

    @Test
    fun `rotulos dos blocos e o texto legiveis sobre o card e sobre a caixa canvas`() {
        temas.forEach { c ->
            listOf(c.textWarning, c.accent, c.ink, c.body, c.muted).forEach { texto ->
                listOf(c.surface, c.canvas).forEach { fundo ->
                    val r = contraste(texto, fundo)
                    assertTrue(r >= 4.5, "texto $texto sobre $fundo (dark=${c.isDark}): $r")
                }
            }
        }
    }

    @Test
    fun `text warning e bg inverse com os valores do tokens json (D-34)`() {
        assertEquals(Color(0xFF9A3412), MonitorColors.Light.textWarning)
        assertEquals(Color(0xFFFDBA8C), MonitorColors.Dark.textWarning)
        assertEquals(MonitorColors.Light.signalGasto, MonitorColors.Light.textWarning)
        assertEquals(MonitorColors.Dark.signalGasto, MonitorColors.Dark.textWarning)
        assertEquals(Color(0xFF15171A), MonitorColors.Light.bgInverse)
        assertEquals(Color(0xFF2C2F33), MonitorColors.Dark.bgInverse)
        // Borda do mito no escuro: graph/neutral (a line/border do escuro é igual ao fundo).
        assertEquals(MonitorColors.Dark.border, MonitorColors.Dark.bgInverse)
        assertEquals(Color(0xFF6B7079), MonitorColors.Dark.graphNeutral)
    }
}
