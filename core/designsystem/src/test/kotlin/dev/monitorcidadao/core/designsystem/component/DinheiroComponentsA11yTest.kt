package dev.monitorcidadao.core.designsystem.component

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.designsystem.a11y.noDeAcessibilidade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Componentes da seção Dinheiro (02-dinheiro.md § Componentes novos) na árvore do Compose e no nó real que o
 * TalkBack e o Trail recebem (`AccessibilityNodeInfo`): nome, papel, estado, posição e sem filhos falsos.
 */
@RunWith(RobolectricTestRunner::class)
class DinheiroComponentsA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setContent(fontScale: Float = 1f, content: @Composable () -> Unit) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) { content() }
        }
    }

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private val meses = listOf(
        MonthBarItem("mes_01", "J", "Janeiro", "R$ 6,1 mil", 0.43f, "Janeiro, 6,1 mil reais"),
        MonthBarItem("mes_02", "F", "Fevereiro", "R$ 9,8 mil", 0.69f, "Fevereiro, 9,8 mil reais"),
        MonthBarItem("mes_03", "M", "Março", "R$ 14,2 mil", 1f, "Março, 14,2 mil reais"),
    )

    private val selecoes = mutableListOf<Int>()

    @Composable
    private fun Grafico() {
        var selecionado by remember { mutableIntStateOf(2) }
        MonthBarChart(
            items = meses,
            selectedIndex = selecionado,
            onSelect = {
                selecoes += it
                selecionado = it
            },
            summary = "Gasto da cota por mês em 2027, de janeiro a março. Maior em março, 14,2 mil reais; menor em janeiro, 6,1 mil reais.",
            summaryTestTag = "resumo",
            groupLabel = "Escolha um mês",
            groupTestTag = "meses",
        )
    }

    private fun AccessibilityNodeInfo.posicao(): Int = collectionItemInfo?.let { maxOf(it.rowIndex, it.columnIndex) } ?: -1

    private fun conferirMeses() {
        // (1) Resumo como imagem, antes das barras.
        rule.onNodeWithTag("resumo")
            .assert(hasContentDescription("Gasto da cota por mês em 2027, de janeiro a março. Maior em março, 14,2 mil reais; menor em janeiro, 6,1 mil reais."))
            .assert(hasRole(Role.Image))
        // (2) Contrato de abas: selecionado na semântica, papel Tab, posição nativa, uma parada por mês.
        rule.onNodeWithTag("mes_03").assertIsSelected().assert(hasRole(Role.Tab)).assert(hasContentDescription("Março, 14,2 mil reais"))
        rule.onNodeWithTag("mes_01").assertIsNotSelected()
        val marco = rule.noDeAcessibilidade("mes_03")
        assertEquals("Março, 14,2 mil reais", marco.contentDescription?.toString())
        assertEquals("nó do testTag sem filhos falsos", 0, marco.childCount)
        assertTrue(marco.isSelected)
        assertTrue("mês não selecionado é tocável", rule.noDeAcessibilidade("mes_01").isClickable)
        assertEquals("posição 3 de 3", 2, marco.posicao())
        val grupo = rule.noDeAcessibilidade("meses")
        assertEquals("Escolha um mês", grupo.contentDescription?.toString())
        assertEquals(3, grupo.collectionInfo?.let { maxOf(it.rowCount, it.columnCount) })

        // Troca idempotente: tocar no selecionado não chama onSelect.
        rule.onNodeWithTag("mes_03").performClick()
        assertTrue(selecoes.isEmpty())
        rule.onNodeWithTag("mes_01").performClick()
        assertEquals(listOf(0), selecoes)
        rule.onNodeWithTag("mes_01").assertIsSelected()
        rule.onNodeWithTag("mes_03").assertIsNotSelected()
    }

    @Test
    fun `MonthBarChart tem resumo como imagem e barras no contrato de abas, sem siglas na arvore`() {
        setContent { Grafico() }

        conferirMeses()
        rule.onAllNodesWithText("M").assertCountEquals(0)
        rule.onAllNodesWithText("J").assertCountEquals(0)
        // Alvo da barra = a coluna inteira (132 dp), exceção do D-27.
        rule.onNodeWithTag("mes_01").assertHeightIsAtLeast(132.dp)
    }

    @Test
    fun `MonthBarChart em fonte 150 por cento vira lista de meses com o mesmo contrato`() {
        setContent(fontScale = 1.5f) { Grafico() }

        conferirMeses()
        // Lista: nome e valor visíveis, mas uma parada por mês (os textos não viram nós próprios).
        rule.onAllNodesWithText("Março").assertCountEquals(0)
        rule.onNodeWithTag("mes_02").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `ValueRow e uma parada por linha e a barra de proporcao e decorativa`() {
        setContent {
            ValueRow(
                title = "Passagens aéreas",
                value = "R$ 48,1 mil",
                accessibilityLabel = "Passagens aéreas, 48,1 mil reais, 43% da cota",
                proportion = Proportion(0.43f, ProportionBarDefaults.Fill.Accent),
                modifier = Modifier.testTag("linha"),
            )
        }
        val no = rule.noDeAcessibilidade("linha")
        assertEquals("Passagens aéreas, 48,1 mil reais, 43% da cota", no.contentDescription?.toString())
        assertEquals(0, no.childCount)
        rule.onNodeWithText("Passagens aéreas").assertDoesNotExist()
        rule.onNodeWithText("R$ 48,1 mil").assertDoesNotExist()
    }

    @Test
    fun `ValueRow em fonte 200 por cento continua uma parada`() {
        setContent(fontScale = 2f) {
            ValueRow(
                title = "Agência Voa Mais Ltda",
                titleBold = true,
                detail = "Passagens · 31 notas",
                value = "R$ 29,7 mil",
                accessibilityLabel = "Agência Voa Mais Ltda, passagens, 31 notas, 29,7 mil reais",
                modifier = Modifier.testTag("linha"),
            )
        }
        rule.onNodeWithTag("linha").assert(hasContentDescription("Agência Voa Mais Ltda, passagens, 31 notas, 29,7 mil reais"))
        assertEquals(0, rule.noDeAcessibilidade("linha").childCount)
    }

    @Test
    fun `ProportionBar informativa e imagem e a decorativa sai da arvore`() {
        setContent {
            Box {
                ProportionBar(0.37f, Modifier.testTag("info"), accessibilityLabel = "37% do valor empenhado em emendas já foi pago")
                ProportionBar(0.5f, Modifier.testTag("deco"))
            }
        }
        rule.onNodeWithTag("info").assert(hasRole(Role.Image)).assert(hasContentDescription("37% do valor empenhado em emendas já foi pago"))
        val deco = rule.onNodeWithTag("deco").fetchSemanticsNode()
        assertNull(deco.config.getOrNull(SemanticsProperties.ContentDescription))
        assertFalse(rule.noDeAcessibilidade("deco").isImportantForAccessibility && rule.noDeAcessibilidade("deco").contentDescription != null)
    }

    @Test
    fun `ValueTile e um elemento com o valor primeiro`() {
        setContent {
            ValueTile("Eleição 2022", "R$ 980 mil", "980 mil reais, declarado ao TSE na eleição de 2022", Modifier.testTag("tile"))
        }
        assertEquals("980 mil reais, declarado ao TSE na eleição de 2022", rule.noDeAcessibilidade("tile").contentDescription?.toString())
        rule.onNodeWithText("Eleição 2022").assertDoesNotExist()
    }

    @Test
    fun `NoteCard e um elemento e o overline nao e cabecalho`() {
        setContent { NoteCard("Como ler", "Cota não é salário.", Modifier.testTag("nota")) }
        rule.onNodeWithContentDescription("Como ler. Cota não é salário.").assertExists()
        rule.onAllNodes(isHeading()).assertCountEquals(0)
        rule.onNodeWithText("COMO LER").assertDoesNotExist()
    }

    @Test
    fun `ExternalLinkRow tem o texto visivel primeiro e Abre fora do app no fim (D-33), papel de botao, sem dica extra e 48 dp`() {
        var toques = 0
        setContent { ExternalLinkRow("Ver as 214 notas na Câmara", onClick = { toques++ }, modifier = Modifier.testTag("link")) }

        val no = rule.noDeAcessibilidade("link")
        assertEquals("Ver as 214 notas na Câmara. Abre fora do app", no.contentDescription?.toString())
        assertEquals("android.widget.Button", no.className?.toString())
        assertEquals(0, no.childCount)
        val acao = no.actionList.first { it.id == AccessibilityNodeInfo.ACTION_CLICK }
        assertEquals("sem dica extra repetindo o aviso", null, acao.label)
        rule.onNodeWithTag("link").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, toques)
    }
}
