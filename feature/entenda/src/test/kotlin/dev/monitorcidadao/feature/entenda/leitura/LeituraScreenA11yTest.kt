package dev.monitorcidadao.feature.entenda.leitura

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.testing.AmostrasEntenda
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.feature.entenda.a11y.noDeAcessibilidade
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.Action
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Página de leitura (04-entenda.md § Página de leitura) na árvore do Compose e no nó real. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h4000dp")
class LeituraScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val acoes = mutableListOf<Action>()
    private val carregada = State(leitura = AmostrasEntenda.leitura(), carregando = false)

    private fun setContent(state: State = carregada, fontScale: Float = 1f, escuro: Boolean = false) = rule.setContent {
        MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) { LeituraScreen(state, { acoes += it }) }
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun no(tag: String, nome: String, classe: String? = null) {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals("resource-id de $tag", tag, no.viewIdResourceName)
        assertEquals("nome de $tag", nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
        classe?.let { assertEquals("papel de $tag", it, no.className?.toString()) }
    }

    @Test
    fun `h1 com o titulo, h2 nas secoes e Voltar como primeiro controle`() {
        setContent()
        assertEquals(
            listOf("Quem resolve? Do buraco na rua ao INSS", "Buraco na rua, lixo, iluminação"),
            rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() },
        )
        no(LeituraTags.TITULO, "Quem resolve? Do buraco na rua ao INSS")
        no(LeituraTags.VOLTAR, "Voltar", "android.widget.Button")
        rule.onNodeWithTag(LeituraTags.VOLTAR).assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(rule.onNodeWithTag(LeituraTags.VOLTAR).fetchSemanticsNode().boundsInRoot.top < rule.onNodeWithTag(LeituraTags.TITULO).fetchSemanticsNode().boundsInRoot.top)
        assertEquals(listOf<Action>(Action.TocouVoltar), acoes)
        // O marcador do item é decorativo.
        assertTrue(rule.onAllNodes(SemanticsMatcher("•") { it.falado() == "•" }).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `fontes sao botoes com o texto primeiro e Abre fora do app no fim (D-33) e o rodape traz a data por extenso`() {
        setContent()
        no(LeituraTags.fonte(1), "Constituição Federal. Abre fora do app", "android.widget.Button")
        no(LeituraTags.fonte(2), "Lei de Acesso à Informação (Lei 12.527/2011). Abre fora do app")
        rule.onNodeWithTag(LeituraTags.fonte(1)).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouFonte("https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm")), acoes)
        no(LeituraTags.ATUALIZADO, "Atualizado em 12 de março de 2027")
    }

    @Test
    fun `carregando e erro tem h1 oculto e um elemento de estado`() {
        setContent(State())
        no(LeituraTags.CARREGANDO, "Carregando a leitura")
        rule.onNodeWithTag(LeituraTags.TITULO).assert(isHeading())
    }

    @Test
    fun `erro com Tentar de novo`() {
        setContent(State(carregando = false, erro = AppError.NaoEncontrado))
        no(LeituraTags.ERRO, "Não foi possível carregar a leitura.")
        rule.onNodeWithTag(LeituraTags.ERRO_TENTAR).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
        assertEquals(listOf<Action>(Action.TocouTentarDeNovo), acoes)
    }

    @Test
    fun `offline com cache mostra o aviso`() {
        setContent(carregada.copy(mostrandoDadosSalvos = true))
        no(LeituraTags.DADOS_SALVOS, "Mostrando dados salvos")
    }

    @Test
    fun `fonte 200 por cento e tema escuro sem sair da largura`() {
        setContent(fontScale = 2f, escuro = true)
        val largura = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        listOf(LeituraTags.TITULO, LeituraTags.fonte(1), LeituraTags.fonte(2), LeituraTags.ATUALIZADO)
            .forEach { assertTrue("$it dentro da largura", rule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot.right <= largura + 0.5f) }
        no(LeituraTags.fonte(2), "Lei de Acesso à Informação (Lei 12.527/2011). Abre fora do app")
    }
}
