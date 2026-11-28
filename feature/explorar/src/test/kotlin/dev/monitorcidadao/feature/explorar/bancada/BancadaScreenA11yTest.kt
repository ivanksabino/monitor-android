package dev.monitorcidadao.feature.explorar.bancada

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.designsystem.component.ListFooterTags
import dev.monitorcidadao.core.testing.AmostrasExplorar
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.a11y.noDeAcessibilidade
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel.Action
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel.State
import dev.monitorcidadao.feature.explorar.embreve.EmBreveScreen
import dev.monitorcidadao.feature.explorar.embreve.EmBreveTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Telas "Bancada" (Ver todos) e "Em breve" do Explorar no nó real (03-explorar.md). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class BancadaScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val acoes = mutableListOf<Action>()
    private val todos = AmostrasExplorar.deputadosPb()

    private fun setContent(state: State, uf: UF = UF.PB, casa: Casa = Casa.Camara) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            Box(Modifier.semantics { testTagsAsResourceId = true }) {
                BancadaScreen(uf, casa, state, send = { acoes += it })
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun no(tag: String, nome: String) {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals(tag, no.viewIdResourceName)
        assertEquals(nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
    }

    @Test
    fun `h1 com a casa e a UF, Voltar antes, e uma parada por pessoa`() {
        setContent(State(itens = todos, paginacao = StatusPagina.Fim))
        assertEquals(listOf("Deputados federais da Paraíba"), rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() })
        rule.onNodeWithTag(BancadaTags.VOLTAR).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasContentDescription("Voltar")).assertHeightIsAtLeast(48.dp)
        val voltar = rule.onNodeWithTag(BancadaTags.VOLTAR).fetchSemanticsNode().boundsInRoot
        val titulo = rule.onNodeWithTag(BancadaTags.TITULO).fetchSemanticsNode().boundsInRoot
        assertEquals("Voltar vem antes do título", true, voltar.bottom <= titulo.top)
        no(BancadaTags.pessoa("cam-1001"), "Ana Ribeiro, Deputada federal, PEX, 92% de presença")
        no(BancadaTags.pessoa("cam-1012"), "Pessoa Fictícia 12, Deputado federal, PNM, 92% de presença")
        rule.onNodeWithTag(BancadaTags.pessoa("cam-1003")).performClick()
        rule.onNodeWithTag(BancadaTags.VOLTAR).performClick()
        assertEquals(listOf(Action.TocouPessoa(AmostrasExplorar.beatriz.id), Action.TocouVoltar), acoes.filterNot { it is Action.ChegouPerto })
    }

    @Test
    fun `fim da lista diz quantos foram vistos`() {
        setContent(State(itens = todos, paginacao = StatusPagina.Fim))
        rule.onNodeWithTag(BancadaTags.LISTA).performScrollToNode(hasTestTag(BancadaTags.FIM))
        no(BancadaTags.FIM, "Você viu os 12 deputados da Paraíba")
        rule.onNodeWithTag(ListFooterTags.FIM).assertDoesNotExist()
    }

    @Test
    fun `fim com uma pessoa so fala o unico`() {
        setContent(State(itens = listOf(AmostrasExplorar.lucia), paginacao = StatusPagina.Fim), casa = Casa.Senado)
        no(BancadaTags.FIM, "Você viu o único senador da Paraíba")
    }

    @Test
    fun `senadores de outra UF e lista vazia`() {
        setContent(State(itens = emptyList(), paginacao = StatusPagina.Fim), uf = UF.SP, casa = Casa.Senado)
        rule.onNodeWithTag(BancadaTags.TITULO).assert(isHeading())
        assertEquals("Senadores de São Paulo", rule.onNodeWithTag(BancadaTags.TITULO).fetchSemanticsNode().falado())
        no(BancadaTags.VAZIA, "Nenhum parlamentar encontrado para este estado.")
        rule.onNodeWithTag(BancadaTags.FIM).assertDoesNotExist()
    }

    @Test
    fun `cada linha que entra pede a proxima pagina pelo id`() {
        setContent(State(itens = todos.take(8), paginacao = StatusPagina.Ocioso))
        rule.waitForIdle()
        assertEquals(todos.take(8).map { Action.ChegouPerto(it.id) }, acoes.filterIsInstance<Action.ChegouPerto>())
    }

    @Test
    fun `carregando a primeira e um esqueleto e carregando mais fica no rodape, sem live region`() {
        var state by mutableStateOf(State(itens = emptyList(), paginacao = StatusPagina.CarregandoPrimeira))
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    BancadaScreen(UF.PB, Casa.Camara, state, send = {})
                }
            }
        }
        no(BancadaTags.CARREGANDO, "Carregando a bancada")
        state = State(itens = todos.take(8), paginacao = StatusPagina.CarregandoMais)
        rule.onNodeWithTag(BancadaTags.LISTA).performScrollToNode(hasTestTag(BancadaTags.CARREGANDO))
        rule.onNodeWithTag(BancadaTags.CARREGANDO).assert(hasContentDescription("Carregando mais parlamentares"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
        rule.onNodeWithTag(ListFooterTags.CARREGANDO).assertDoesNotExist()
    }

    @Test
    fun `erro de pagina e da primeira pagina com Tentar de novo focavel`() {
        var state by mutableStateOf(State(itens = todos.take(8), paginacao = StatusPagina.Erro(AppError.SemConexao, primeiraPagina = false)))
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    BancadaScreen(UF.PB, Casa.Camara, state, send = { acoes += it })
                }
            }
        }
        rule.onNodeWithTag(BancadaTags.LISTA).performScrollToNode(hasTestTag(BancadaTags.ERRO_TENTAR))
        rule.onNodeWithText("Não foi possível carregar mais parlamentares.").assertExists()
        rule.onNodeWithTag(BancadaTags.ERRO_TENTAR).assertHeightIsAtLeast(48.dp).performClick()
        no(BancadaTags.ERRO_TENTAR, "Tentar de novo")

        state = State(itens = emptyList(), paginacao = StatusPagina.Erro(AppError.ServidorIndisponivel, primeiraPagina = true))
        no(BancadaTags.ERRO, "Não foi possível carregar a bancada.")
        rule.onNodeWithTag(BancadaTags.ERRO).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        rule.onNodeWithTag(BancadaTags.ERRO_TENTAR).performClick()
        assertEquals(listOf(Action.TocouTentarDeNovo, Action.TocouTentarDeNovo), acoes.filter { it == Action.TocouTentarDeNovo })
    }

    @Test
    fun `Em breve tem Voltar, h1 com o titulo recebido e o texto do contrato`() {
        var voltou = 0
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    EmBreveScreen(titulo = "Saúde", onVoltar = { voltou++ })
                }
            }
        }
        assertEquals(listOf("Saúde"), rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() })
        assertEquals(EmBreveTags.TITULO, rule.noDeAcessibilidade(EmBreveTags.TITULO).viewIdResourceName)
        no(EmBreveTags.TEXTO, "Esta lista chega na próxima versão. Enquanto isso, a bancada do seu estado está no Explorar.")
        rule.onNodeWithTag(EmBreveTags.VOLTAR).assert(hasContentDescription("Voltar")).performClick()
        assertEquals(1, voltou)
    }
}
