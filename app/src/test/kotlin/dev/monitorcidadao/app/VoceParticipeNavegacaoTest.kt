package dev.monitorcidadao.app

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorColors
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.Tema
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Você e Participe na casca do app: abas, deep links, leitura na pilha da Você, Início, tema da raiz e modo dados. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h3000dp")
class VoceParticipeNavegacaoTest {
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
    fun `aba Voce abre com o titulo, a versao e uma tela_vista`() {
        setContent()
        rule.onNodeWithTag("tab_voce").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("voce_titulo").assertTextEquals("Você")
        rule.onNodeWithTag("voce_tema").assertExists()
        rule.onNodeWithTag("voce_versao").performScrollTo()
        assertEquals(1, telasVistas(Tela.Voce))
    }

    @Test
    fun `pessoas que voce segue seleciona o Inicio sem empilhar na Voce`() {
        nav.select(Tab.Voce)
        setContent()
        rule.onNodeWithTag("voce_seguindo").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab_inicio").assertIsSelected()
        rule.onNodeWithTag("inicio_pessoa_cam-1001").assertExists()
        assertEquals(listOf<Route>(Route.Voce), nav.router(Tab.Voce).backStack.toList())
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.VoceFoiInicio))
    }

    @Test
    fun `Sobre empilha a leitura na pilha da aba Voce e voltar retorna`() {
        nav.select(Tab.Voce)
        setContent()
        rule.onNodeWithTag("voce_leitura_como-usamos-ia").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf(Route.Voce, Route.Leitura("como-usamos-ia")), nav.router(Tab.Voce).backStack.toList())
        assertEquals(listOf<Route>(Route.Entenda), nav.router(Tab.Entenda).backStack.toList())
        rule.onNodeWithTag("leitura_titulo").assertExists()
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.VoceLeitura("como-usamos-ia")))

        rule.onNodeWithTag("leitura_voltar").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Route>(Route.Voce), nav.router(Tab.Voce).backStack.toList())
        rule.onNodeWithTag("voce_titulo").assertExists()
    }

    @Test
    fun `tocar de novo na aba Voce com a leitura aberta volta a raiz`() {
        nav.select(Tab.Voce)
        nav.router(Tab.Voce).push(Route.Leitura("fontes-e-metodologia"))
        setContent()
        rule.onNodeWithTag("tab_voce").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Route>(Route.Voce), nav.router(Tab.Voce).backStack.toList())
    }

    @Test
    fun `deep links voce e participe selecionam a aba`() {
        nav.open("monitorcidadao://voce")
        setContent()
        rule.onNodeWithTag("tab_voce").assertIsSelected()
        rule.onNodeWithTag("voce_titulo").assertExists()

        nav.open("monitorcidadao://participe")
        rule.waitForIdle()
        rule.onNodeWithTag("tab_participe").assertIsSelected()
        rule.onNodeWithTag("participe_titulo").assertTextEquals("Participe")
        rule.onNodeWithTag("participe_em_breve").assertExists()
        rule.onNodeWithTag("participe_link_camara").assertExists()
        rule.onNodeWithTag("participe_link_senado").assertExists()
        assertEquals(1, telasVistas(Tela.Participe))
    }

    @Test
    fun `modo dados ligado abre o Perfil em Em numeros`() {
        runBlocking { deps.prefs.salvarModoDados(true) }
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent()
        rule.onNodeWithTag("perfil_segmento_numeros").assertIsSelected()
    }

    @Test
    fun `modo dados desligado abre o Perfil em Resumo`() {
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent()
        rule.onNodeWithTag("perfil_segmento_resumo").assertIsSelected()
    }

    @Test
    fun `tema escolhido vence o aparelho na raiz, na hora, e volta ao aparelho depois de apagar`() {
        var cores: MonitorColors? = null
        rule.setContent {
            val escuro = rememberTemaEscuro(deps.preferencias, aparelhoEscuro = false)
            MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                cores = Monitor.colors
                Text(if (escuro) "escuro" else "claro", Modifier.testTag("tema"))
            }
        }
        rule.onNodeWithTag("tema").assertTextEquals("claro")

        runBlocking { deps.prefs.salvarTema(Tema.Escuro) }
        rule.waitForIdle()
        rule.onNodeWithTag("tema").assertTextEquals("escuro")
        assertTrue(cores!!.isDark)

        runBlocking { deps.dados.apagar() }
        rule.waitForIdle()
        rule.onNodeWithTag("tema").assertTextEquals("claro")
    }

    @Test
    fun `Claro forcado vence o aparelho escuro`() {
        runBlocking { deps.prefs.salvarTema(Tema.Claro) }
        rule.setContent {
            Text(if (rememberTemaEscuro(deps.preferencias, aparelhoEscuro = true)) "escuro" else "claro", Modifier.testTag("tema"))
        }
        rule.onNodeWithTag("tema").assertTextEquals("claro")
    }
}
