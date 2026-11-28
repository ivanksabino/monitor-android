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
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.UF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Explorar na casca do app: rotas Bancada e EmBreve, deep links e troca para a aba Entenda (03-explorar.md). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp")
class ExplorarNavegacaoTest {
    val rule = createComposeRule()

    @get:Rule
    val regras: RuleChain = RuleChain.outerRule(RegistrarComponentActivity()).around(rule)

    private val deps = FakeAppDependencies()
    private val nav = AppNavigation()
    private val factory = AppFactory(deps, nav)

    private fun setContent(content: @Composable () -> Unit = { MonitorApp(nav, factory) }) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            content()
        }
    }

    private fun telasVistas(tela: Tela) = deps.analyticsSink.events.count { it == AnalyticsEvent.TelaVista(tela) }

    @Test
    fun `aba Explorar carrega a bancada da UF padrao uma vez`() {
        setContent()
        rule.onNodeWithTag("tab_explorar").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("explorar_titulo").assertTextEquals("Explorar")
        rule.onNodeWithTag("explorar_pessoa_cam-1001").assertExists()
        assertEquals(1, deps.bancadas.revalidacoes.size)
        assertEquals(1, telasVistas(Tela.Explorar))
    }

    @Test
    fun `deep link da bancada abre a aba Explorar com a lista completa e voltar retorna ao Explorar`() {
        nav.select(Tab.Voce)
        nav.open("monitorcidadao://explorar/bancada/PB/senado")
        setContent()

        rule.onNodeWithTag("tab_explorar").assertIsSelected()
        rule.onNodeWithTag("bancada_titulo").assertTextEquals("Senadores da Paraíba")
        assertEquals(listOf(Route.Explorar, Route.Bancada("PB", Casa.Senado)), nav.atual.backStack.toList())
        assertEquals(1, telasVistas(Tela.Bancada))

        rule.onNodeWithTag("bancada_voltar").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Route>(Route.Explorar), nav.atual.backStack.toList())
        rule.onNodeWithTag("explorar_titulo").assertExists()
    }

    @Test
    fun `deep link com UF invalida so seleciona a aba`() {
        nav.open("monitorcidadao://explorar/bancada/XX/camara")
        setContent()
        rule.onNodeWithTag("tab_explorar").assertIsSelected()
        assertEquals(listOf<Route>(Route.Explorar), nav.atual.backStack.toList())
    }

    @Test
    fun `Ver todos empilha a Bancada e a linha abre o Perfil na pilha do Explorar`() {
        nav.select(Tab.Explorar)
        setContent()
        rule.onNodeWithTag("explorar_conteudo").performScrollToNode(hasTestTag("explorar_ver_todos"))
        rule.onNodeWithTag("explorar_ver_todos").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("bancada_titulo").assertTextEquals("Deputados federais da Paraíba")

        rule.onNodeWithTag("bancada_pessoa_cam-1001").performClick()
        rule.waitForIdle()

        assertEquals(
            listOf(Route.Explorar, Route.Bancada(UF.PB.sigla, Casa.Camara), Route.Perfil(PessoaId("cam-1001"))),
            nav.atual.backStack.toList(),
        )
        rule.onNodeWithTag("perfil_nome").assertTextEquals("Ana Ribeiro")
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.ExplorarAbriuPerfil(OrigemPerfilExplorar.ListaCompleta)))
    }

    @Test
    fun `card do Entenda troca para a aba Entenda sem empilhar no Explorar`() {
        nav.select(Tab.Explorar)
        setContent()
        rule.onNodeWithTag("explorar_conteudo").performScrollToNode(hasTestTag("explorar_entenda"))
        rule.onNodeWithTag("explorar_entenda").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("tab_entenda").assertIsSelected()
        assertEquals(Tab.Entenda, nav.selecionada)
        assertEquals(listOf<Route>(Route.Explorar), nav.router(Tab.Explorar).backStack.toList())
    }

    @Test
    fun `tema abre Em breve com o titulo e tocar de novo na aba volta ao topo da pilha`() {
        nav.select(Tab.Explorar)
        setContent()
        rule.onNodeWithTag("explorar_conteudo").performScrollToNode(hasTestTag("explorar_tema_saude"))
        rule.onNodeWithTag("explorar_tema_saude").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("em_breve_titulo").assertTextEquals("Saúde")
        assertEquals(listOf(Route.Explorar, Route.EmBreve("Saúde")), nav.atual.backStack.toList())

        rule.onNodeWithTag("tab_explorar").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Route>(Route.Explorar), nav.atual.backStack.toList())
    }
}
