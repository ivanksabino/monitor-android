package dev.monitorcidadao.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.Esfera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Entenda na casca do app: aba, deep links, rota Leitura, link para o Explorar e esfera na sessão (04-entenda.md). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp")
class EntendaNavegacaoTest {
    val rule = createComposeRule()

    @get:Rule
    val regras: RuleChain = RuleChain.outerRule(RegistrarComponentActivity()).around(rule)

    private val deps = FakeAppDependencies()
    private val nav = AppNavigation(aoPedirEsfera = deps.esferaDaSessao::escolher)
    private val factory = AppFactory(deps, nav)

    private fun setContent(content: @Composable () -> Unit = { MonitorApp(nav, factory) }) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            content()
        }
    }

    private fun telasVistas(tela: Tela) = deps.analyticsSink.events.count { it == AnalyticsEvent.TelaVista(tela) }

    @Test
    fun `aba Entenda carrega o conteudo uma vez e conta uma tela_vista`() {
        setContent()
        rule.onNodeWithTag("tab_entenda").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("entenda_titulo").assertTextEquals("Entenda")
        rule.onNodeWithTag("entenda_esfera_federal").assertIsSelected()
        rule.onNodeWithTag("entenda_poder_executivo").assertExists()
        assertEquals(1, deps.entenda.revalidacoes)
        assertEquals(1, telasVistas(Tela.Entenda))
    }

    @Test
    fun `deep link entenda com esfera abre a aba na esfera pedida`() {
        nav.select(Tab.Explorar)
        nav.open("monitorcidadao://entenda/municipal")
        setContent()
        rule.onNodeWithTag("tab_entenda").assertIsSelected()
        rule.onNodeWithTag("entenda_esfera_municipal").assertIsSelected()
        assertEquals(Esfera.Municipal, deps.esferaDaSessao.atual.value)
        assertEquals(listOf<Route>(Route.Entenda), nav.atual.backStack.toList())
    }

    @Test
    fun `deep link de esfera com a aba ja aberta troca a esfera`() {
        nav.select(Tab.Entenda)
        setContent()
        rule.onNodeWithTag("entenda_esfera_federal").assertIsSelected()
        nav.open("monitorcidadao://entenda/estadual")
        rule.waitForIdle()
        rule.onNodeWithTag("entenda_esfera_estadual").assertIsSelected()
    }

    @Test
    fun `deep link da leitura empilha a pagina e voltar retorna ao Entenda`() {
        nav.open("monitorcidadao://entenda/leitura/quem-resolve")
        setContent()
        rule.onNodeWithTag("tab_entenda").assertIsSelected()
        rule.onNodeWithTag("leitura_titulo").assertTextEquals("Quem resolve? Do buraco na rua ao INSS")
        assertEquals(listOf(Route.Entenda, Route.Leitura("quem-resolve")), nav.atual.backStack.toList())

        rule.onNodeWithTag("leitura_voltar").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Route>(Route.Entenda), nav.atual.backStack.toList())
        rule.onNodeWithTag("entenda_titulo").assertExists()
    }

    @Test
    fun `Para saber mais empilha a leitura e registra entenda_leitura`() {
        nav.select(Tab.Entenda)
        setContent()
        rule.onNodeWithTag("entenda_conteudo").performScrollToNode(hasTestTag("entenda_leitura_lei-de-acesso"))
        rule.onNodeWithTag("entenda_leitura_lei-de-acesso").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Route.Entenda, Route.Leitura("lei-de-acesso")), nav.atual.backStack.toList())
        rule.onNodeWithTag("leitura_titulo").assertExists()
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.EntendaLeitura("lei-de-acesso")))
    }

    @Test
    fun `link do card troca para a aba Explorar sem empilhar no Entenda`() {
        nav.select(Tab.Entenda)
        setContent()
        rule.onNodeWithTag("entenda_conteudo").performScrollToNode(hasTestTag("entenda_poder_legislativo_link"))
        rule.onNodeWithTag("entenda_poder_legislativo_link").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("tab_explorar").assertIsSelected()
        assertEquals(Tab.Explorar, nav.selecionada)
        assertEquals(listOf<Route>(Route.Entenda), nav.router(Tab.Entenda).backStack.toList())
        assertEquals(listOf<Route>(Route.Explorar), nav.router(Tab.Explorar).backStack.toList())
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.EntendaFoiExplorar))
    }

    @Test
    fun `esfera escolhida continua ao trocar de aba e voltar (sessao)`() {
        nav.select(Tab.Entenda)
        setContent()
        rule.onNodeWithTag("entenda_esfera_estadual").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab_inicio").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab_entenda").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("entenda_esfera_estadual").assertIsSelected()
        assertEquals(1, deps.entenda.revalidacoes)
    }
}
