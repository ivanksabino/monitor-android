package dev.monitorcidadao.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.app.a11y.assertNoUnico
import dev.monitorcidadao.app.a11y.noDeAcessibilidade
import dev.monitorcidadao.core.routing.DeepLinkParser
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.feature.perfil.PerfilSheetTags
import dev.monitorcidadao.feature.perfil.linkDoPerfil
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.PessoaId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** AppFactory (Route → tela) e casca (abas + deep link) com dependências falsas. */
@RunWith(RobolectricTestRunner::class)
class AppFactoryTest {
    val rule = createComposeRule()

    @get:Rule
    val regras: RuleChain = RuleChain.outerRule(RegistrarComponentActivity()).around(rule)

    private val deps = FakeAppDependencies()
    /** Troca de aba pedida por uma tela vai para a navegação do teste em [navegacao]. */
    private var navegacao: AppNavigation? = null
    private val factory = AppFactory(deps) { tab -> navegacao?.select(tab) }

    private fun setContent(leitorAtivo: Boolean = false, content: @Composable () -> Unit) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
            content()
        }
    }

    private fun telasVistas(tela: Tela) = deps.analyticsSink.events.count { it == AnalyticsEvent.TelaVista(tela) }

    @Test
    fun `Route Perfil monta a tela de perfil com os dados da pessoa`() {
        val router = Router(Route.Inicio)
        setContent { factory.make(Route.Perfil(PessoaId("cam-1001")), router) }

        rule.onNodeWithTag("perfil_nome").assertTextEquals("Ana Ribeiro")
        rule.onNodeWithTag("perfil_seguir").assertIsDisplayed()
        assertTrue(deps.analyticsSink.events.contains(AnalyticsEvent.TelaVista(Tela.Perfil)))
    }

    @Test
    fun `deep link abre o Perfil na aba Inicio e voltar retorna a lista`() {
        val nav = AppNavigation()
        nav.select(Tab.Participe)
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("tab_inicio").assertIsSelected()
        rule.onNodeWithTag("perfil_nome").assertTextEquals("Ana Ribeiro")

        rule.onNodeWithTag("perfil_voltar").performClick()
        rule.waitForIdle()

        assertEquals(listOf(Route.Inicio), nav.atual.backStack.toList())
        rule.onNodeWithTag("inicio_pessoa_cam-1001").assertIsDisplayed()
    }

    /** 02-dinheiro.md: deep link `perfil/{id}/dinheiro` abre o Perfil já com o chip Dinheiro e a seção carregada. */
    @Test
    fun `deep link da secao Dinheiro abre o Perfil com o chip Dinheiro selecionado`() {
        val nav = AppNavigation()
        nav.select(Tab.Voce)
        nav.open("monitorcidadao://perfil/sen-2001/dinheiro")
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("tab_inicio").assertIsSelected()
        rule.onNodeWithTag("perfil_lista").performScrollToNode(hasTestTag("perfil_secao_dinheiro"))
        rule.onNodeWithTag("perfil_secao_dinheiro").assertIsSelected()
        rule.onNodeWithTag("perfil_lista").performScrollToNode(hasTestTag("dinheiro_cota_titulo"))
        assertEquals(listOf(Route.Inicio, Route.Perfil(PessoaId("sen-2001"), PerfilSecao.Dinheiro)), nav.atual.backStack.toList())
        assertEquals(listOf(PessoaId("sen-2001") to false), deps.dinheiros.revalidacoes)
        assertTrue(deps.analyticsSink.events.none { it is AnalyticsEvent.TrocouSecao })
    }

    @Test
    fun `Perfil aberto em Posts nao pede a secao Dinheiro ate o chip abrir`() {
        val router = Router(Route.Inicio)
        setContent { factory.make(Route.Perfil(PessoaId("cam-1001")), router) }
        rule.onNodeWithTag("perfil_nome").assertExists()
        assertTrue(deps.dinheiros.revalidacoes.isEmpty())

        rule.onNodeWithTag("perfil_lista").performScrollToNode(hasTestTag("perfil_secao_dinheiro"))
        rule.onNodeWithTag("perfil_secao_dinheiro").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("perfil_lista").performScrollToNode(hasTestTag("dinheiro_cota_titulo"))
        assertEquals(listOf(PessoaId("cam-1001") to false), deps.dinheiros.revalidacoes)
    }

    @Test
    fun `linha de quem voce segue abre o perfil e as abas trocam de pilha`() {
        val nav = AppNavigation()
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("inicio_pessoa_cam-1001").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("perfil_nome").assertTextEquals("Ana Ribeiro")

        rule.onNodeWithTag("tab_explorar").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("explorar_titulo").assertTextEquals("Explorar")
        rule.onNodeWithTag("tab_explorar").assertIsSelected()

        rule.onNodeWithTag("tab_inicio").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("perfil_nome").assertIsDisplayed() // a pilha do Início foi preservada
    }

    @Test
    fun `deep link vindo de outra aba limpa o ViewModel do perfil que sai da pilha`() {
        val ana = PessoaId("cam-1001")
        val bia = PessoaId("cam-2002")
        val nav = AppNavigation()
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("inicio_pessoa_cam-1001").performClick()
        rule.waitForIdle()
        assertEquals(1, deps.seguindoRepository.ativos(ana))

        rule.onNodeWithTag("tab_explorar").performClick()
        rule.waitForIdle()
        assertEquals("o perfil continua na pilha do Início", 1, deps.seguindoRepository.ativos(ana))

        rule.runOnIdle { nav.open("monitorcidadao://perfil/cam-2002") }
        rule.waitForIdle()

        rule.onNodeWithTag("tab_inicio").assertIsSelected()
        assertEquals(listOf(Route.Inicio, Route.Perfil(bia)), nav.atual.backStack.toList())
        assertEquals("PerfilViewModel(A) recebeu onCleared", 0, deps.seguindoRepository.ativos(ana))
        assertEquals(1, deps.seguindoRepository.ativos(bia))
        assertEquals(null, nav.linkPendente)
    }

    @Test
    fun `toque duplo na linha da pessoa empilha o perfil uma vez`() {
        val nav = AppNavigation()
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("inicio_pessoa_cam-1001").performClick()
        rule.runOnIdle { nav.atual.push(Route.Perfil(PessoaId("cam-1001"))) }
        rule.waitForIdle()

        assertEquals(listOf(Route.Inicio, Route.Perfil(PessoaId("cam-1001"))), nav.atual.backStack.toList())
    }

    @Test
    fun `TelaVista conta uma vez por entrada mesmo com rotacao`() {
        val router = Router(Route.Inicio)
        val restauracao = StateRestorationTester(rule)
        restauracao.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                factory.make(Route.Perfil(PessoaId("cam-1001")), router)
            }
        }
        rule.waitForIdle()
        assertEquals(1, telasVistas(Tela.Perfil))

        restauracao.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        assertEquals(1, telasVistas(Tela.Perfil))
    }

    @Test
    fun `voltar para a aba nao conta outra TelaVista`() {
        val nav = AppNavigation()
        setContent { MonitorApp(nav, factory) }
        rule.waitForIdle()
        assertEquals(1, telasVistas(Tela.Inicio))

        rule.onNodeWithTag("tab_explorar").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab_inicio").performClick()
        rule.waitForIdle()

        assertEquals(1, telasVistas(Tela.Inicio))
        assertEquals(1, telasVistas(Tela.Explorar))
    }

    @Test
    fun `Alertas abre a sheet e Fechar devolve ao perfil`() {
        val nav = AppNavigation()
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("perfil_alertas").performClick()
        rule.waitForIdle()
        // Mesmos identificadores e textos do iOS (BUG-004).
        rule.onNodeWithTag(PerfilSheetTags.ALERTAS_TITULO).assertTextEquals("Alertas — em breve").assert(isHeading())
        rule.onNodeWithText("Logo você vai poder receber um aviso quando houver novidade sobre esta pessoa.").assertIsDisplayed()
        rule.onNodeWithTag(PerfilSheetTags.ALERTAS_FECHAR).assertTextEquals("Fechar").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        rule.onNodeWithTag(AppTags.SHEET_TITULO).assertDoesNotExist()
        // A sheet é outra janela: a raiz do conteúdo dela precisa ligar testTagsAsResourceId
        // (a raiz do app não alcança o dialog), senão o Trail não vê os ids (BUG-004, r2).
        val comResourceId = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
        rule.onNodeWithTag(PerfilSheetTags.ALERTAS_TITULO).assert(comResourceId)
        rule.onNodeWithTag(PerfilSheetTags.ALERTAS_FECHAR).assert(comResourceId)

        // D-23: "Fechar" no topo, como no iOS (acima do título).
        val fechar = rule.onNodeWithTag(PerfilSheetTags.ALERTAS_FECHAR).fetchSemanticsNode().boundsInRoot
        val titulo = rule.onNodeWithTag(PerfilSheetTags.ALERTAS_TITULO).fetchSemanticsNode().boundsInRoot
        assertTrue("Fechar ($fechar) acima do título ($titulo)", fechar.bottom <= titulo.top)

        rule.onNodeWithTag(PerfilSheetTags.ALERTAS_FECHAR).performClick()
        rule.waitForIdle()
        assertEquals(null, nav.atual.sheet)
    }

    /** QA-A1: a linha do Início é UM nó na árvore real, com id, nome e papel (sem nós falsos). */
    @Test
    fun `linha inicio_pessoa tem id, nome e papel no mesmo no`() {
        setContent { MonitorApp(AppNavigation(), factory) }
        rule.waitForIdle()

        val no = rule.noDeAcessibilidade("inicio_pessoa_cam-1001")
        no.assertNoUnico(nome = "Ana Ribeiro, Deputada federal, PEX, Paraíba", classe = "android.widget.Button")
        assertEquals("inicio_pessoa_cam-1001", no.viewIdResourceName)
        assertTrue(no.isClickable && no.isFocusable)
    }

    @Test
    fun `Compartilhar abre a sheet do Perfil com os ids do iOS`() {
        val nav = AppNavigation()
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent { MonitorApp(nav, factory) }

        rule.onNodeWithTag("perfil_compartilhar").performClick()
        rule.waitForIdle()
        val comResourceId = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
        rule.onNodeWithTag(PerfilSheetTags.COMPARTILHAR_TITULO).assertTextEquals("Compartilhar perfil").assert(isHeading()).assert(comResourceId)
        rule.onNodeWithText("Envie o link deste perfil para quem você quiser.").assertIsDisplayed()
        rule.onNodeWithTag(PerfilSheetTags.COMPARTILHAR_ENVIAR).assertTextEquals("Enviar link").assert(comResourceId)
        rule.onNodeWithTag(PerfilSheetTags.COMPARTILHAR_FECHAR).assertTextEquals("Fechar").assert(comResourceId)
        rule.onNodeWithTag(AppTags.SHEET_TITULO).assertDoesNotExist()
        assertEquals("monitorcidadao://perfil/cam-1001", linkDoPerfil(PessoaId("cam-1001")))
        assertEquals(DeepLinkParser.parse(linkDoPerfil(PessoaId("cam-1001")))?.stack, listOf(Route.Perfil(PessoaId("cam-1001"))))

        rule.onNodeWithTag(PerfilSheetTags.COMPARTILHAR_FECHAR).performClick()
        rule.waitForIdle()
        assertEquals(null, nav.atual.sheet)
    }

    private fun abrirEFecharSheet(gatilho: String, leitorAtivo: Boolean): AppNavigation {
        val nav = AppNavigation()
        nav.open("monitorcidadao://perfil/cam-1001")
        setContent(leitorAtivo = leitorAtivo) { MonitorApp(nav, factory) }

        rule.onNodeWithTag(gatilho).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(if (gatilho == "perfil_alertas") PerfilSheetTags.ALERTAS_FECHAR else PerfilSheetTags.COMPARTILHAR_FECHAR).performClick()
        rule.waitForIdle()
        assertEquals(null, nav.atual.sheet)
        return nav
    }

    private fun focado(tag: String) =
        rule.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

    /** A animação da sheet e o atraso de 350 ms do foco correm em tempo real no teste. */
    private fun esperarFoco(tag: String) = rule.waitUntil(timeoutMillis = 3_000) { focado(tag) }

    @Test
    fun `com leitor ativo fechar Alertas devolve o foco ao botao Alertas`() {
        abrirEFecharSheet("perfil_alertas", leitorAtivo = true)
        esperarFoco("perfil_alertas")
        rule.onNodeWithTag("perfil_alertas").assertIsFocused()
    }

    @Test
    fun `com leitor ativo fechar Compartilhar devolve o foco ao botao Compartilhar`() {
        abrirEFecharSheet("perfil_compartilhar", leitorAtivo = true)
        esperarFoco("perfil_compartilhar")
        rule.onNodeWithTag("perfil_compartilhar").assertIsFocused()
    }

    @Test
    fun `sem leitor fechar a sheet nao move o foco`() {
        abrirEFecharSheet("perfil_alertas", leitorAtivo = false)
        Thread.sleep(700) // mais que o atraso do foco
        rule.waitForIdle()
        rule.onNodeWithTag("perfil_alertas").assertIsNotFocused()
    }
}
