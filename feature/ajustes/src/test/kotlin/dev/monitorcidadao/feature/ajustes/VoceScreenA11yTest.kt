package dev.monitorcidadao.feature.ajustes

import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Action
import dev.monitorcidadao.feature.ajustes.VoceViewModel.State
import dev.monitorcidadao.feature.ajustes.a11y.noDeAcessibilidade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 05-voce.md § Critério de pronto (a11y pela árvore nativa): h1 + 4 h2, interruptores com id, nome fixo, papel e estado
 * no mesmo nó (QA-A1), botão Tema com o valor na semântica, sheet do tema com seleção e retorno de foco, Sobre, versão,
 * fonte 200% e escuro.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class VoceScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val acoes = mutableListOf<Action>()
    private val base = State(seguindo = 3, versao = VersaoDoApp("0.1.0", 1))

    private fun setContent(state: State = base, fontScale: Float = 1f, escuro: Boolean = false, leitorAtivo: Boolean = false) = rule.setContent {
        MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                // Como na raiz do app (MonitorApp): testTag vira resource-id para o Trail/uiautomator (a11y §17).
                Box(Modifier.semantics { testTagsAsResourceId = true }) { VoceScreen(state, { acoes += it }) }
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    /** Nó real: id (resource-id), nome e nenhum filho falso. */
    private fun no(tag: String, nome: String, classe: String? = null): AccessibilityNodeInfo {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals("resource-id de $tag", tag, no.viewIdResourceName)
        assertEquals("nome de $tag", nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
        classe?.let { assertEquals("papel de $tag", it, no.className?.toString()) }
        return no
    }

    /**
     * Interruptor no nó real: o Compose expõe `Role.Switch` como `roleDescription` "Switch" (o TalkBack fala
     * "Chave"/"Interruptor" no idioma do aparelho) e o estado como `checkable`/`checked`, tudo no nó do testTag.
     */
    private fun interruptor(tag: String, nome: String): AccessibilityNodeInfo {
        val n = no(tag, nome)
        assertEquals("papel de $tag", "Switch", AccessibilityNodeInfoCompat.wrap(n).roleDescription?.toString())
        assertTrue("checkable $tag", n.isCheckable)
        return n
    }

    @Test
    fun `h1 Voce e um h2 por secao, na ordem`() {
        setContent()
        assertEquals(
            listOf("Você", "Notificações", "Leitura", "Privacidade", "Sobre"),
            rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() },
        )
        no(VoceTags.TITULO, "Você")
    }

    @Test
    fun `cartao sem conta e um elemento e a linha de quem voce segue e um botao que vai ao Inicio`() {
        setContent()
        no(
            VoceTags.CONTA,
            "Você usa o Monitor sem conta. Quem você segue e suas escolhas ficam neste aparelho. Entrar com gov.br chega numa próxima versão.",
        )
        no(VoceTags.SEGUINDO, "3 pessoas que você segue", "android.widget.Button")
        rule.onNodeWithTag(VoceTags.SEGUINDO).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouSeguindo), acoes)
    }

    @Test
    fun `plural de quem voce segue e a linha some sem dado`() {
        var state by mutableStateOf(base.copy(seguindo = 1))
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) { VoceScreen(state, {}) }
            }
        }
        no(VoceTags.SEGUINDO, "1 pessoa que você segue")
        state = base.copy(seguindo = 0)
        no(VoceTags.SEGUINDO, "0 pessoas que você segue")
        state = base.copy(seguindo = null)
        rule.waitForIdle()
        assertTrue(rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, VoceTags.SEGUINDO)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `interruptores - id, nome fixo, papel Switch e estado no mesmo no`() {
        setContent()
        val esperado = mapOf(
            Notificacao.Votos to ("Votos de quem eu sigo, assim que a votação termina" to true),
            Notificacao.Gastos to ("Gastos acima de 10 mil reais, cota parlamentar e diárias" to true),
            Notificacao.Resumo to ("Resumo da semana, sábado, às 9h" to false),
        )
        esperado.forEach { (tipo, par) ->
            val (nome, ligado) = par
            val n = interruptor(VoceTags.notificacao(tipo), nome)
            assertTrue("checkable ${tipo.chave}", n.isCheckable)
            assertEquals("estado ${tipo.chave}", ligado, n.isChecked)
            assertTrue("clicável ${tipo.chave}", n.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK })
            rule.onNodeWithTag(VoceTags.notificacao(tipo)).assertHeightIsAtLeast(48.dp)
        }
        val dados = interruptor(VoceTags.MODO_DADOS, "Modo dados, abre perfis já em “Em números”")
        assertFalse(dados.isChecked)
    }

    @Test
    fun `tocar na linha alterna e o nome nao muda com o estado`() {
        var state by mutableStateOf(base)
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) { VoceScreen(state, { acoes += it }) }
            }
        }
        rule.onNodeWithTag(VoceTags.notificacao(Notificacao.Votos)).performClick()
        rule.onNodeWithTag(VoceTags.MODO_DADOS).performClick()
        assertEquals(listOf(Action.AlternouNotificacao(Notificacao.Votos, false), Action.AlternouModoDados(true)), acoes)

        state = base.copy(preferencias = PreferenciasDoAparelho(notificacoes = mapOf(Notificacao.Votos to false), modoDados = true))
        val votos = interruptor(VoceTags.notificacao(Notificacao.Votos), "Votos de quem eu sigo, assim que a votação termina")
        assertFalse(votos.isChecked)
        assertTrue(interruptor(VoceTags.MODO_DADOS, "Modo dados, abre perfis já em “Em números”").isChecked)
        rule.onNodeWithTag(VoceTags.MODO_DADOS)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
    }

    @Test
    fun `tamanho do texto e informativo e Tema e botao com o valor na semantica`() {
        setContent(base.copy(preferencias = PreferenciasDoAparelho(tema = Tema.Escuro)))
        val tamanho = no(VoceTags.TAMANHO_TEXTO, "Tamanho do texto: segue o ajuste do aparelho")
        assertFalse("informativo", tamanho.isClickable)
        val tema = no(VoceTags.TEMA, "Tema", "android.widget.Button")
        assertEquals("Escuro", tema.stateDescription?.toString())
        rule.onNodeWithTag(VoceTags.TEMA).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouTema), acoes)
    }

    @Test
    fun `Apagar e um botao e o Sobre tem duas leituras`() {
        setContent()
        no(
            VoceTags.APAGAR,
            "Apagar dados deste aparelho. Apaga o cache, o estado escolhido no Explorar e estas preferências. Quem você segue não muda.",
            "android.widget.Button",
        )
        rule.onNodeWithTag(VoceTags.APAGAR).performClick()
        no(VoceTags.leitura("fontes-e-metodologia"), "Fontes e metodologia", "android.widget.Button")
        no(VoceTags.leitura("como-usamos-ia"), "Como usamos IA nos posts", "android.widget.Button")
        rule.onNodeWithTag(VoceTags.leitura("como-usamos-ia")).assertHeightIsAtLeast(52.dp).performClick()
        assertEquals(listOf(Action.TocouApagar, Action.TocouLeitura("como-usamos-ia")), acoes)
    }

    @Test
    fun `versao com o build falado e icones fora da arvore`() {
        setContent()
        no(VoceTags.VERSAO, "Versão 0.1.0, build 1")
        // Nenhum nó só com ícone (chevron, lixeira, pessoa) na árvore: todo nó com nome tem texto.
        rule.onAllNodes(SemanticsMatcher("sem nome") { it.falado().isNullOrBlank() && it.config.contains(SemanticsProperties.Role) })
            .fetchSemanticsNodes().let { assertTrue("controle sem nome: $it", it.isEmpty()) }
    }

    // --- Sheet do tema ---

    @Test
    fun `sheet do tema - h1, Fechar, grupo de escolha unica com a atual selecionada e resource-id`() {
        setContent(base.copy(escolhendoTema = true, preferencias = PreferenciasDoAparelho(tema = Tema.Claro)))
        rule.waitForIdle()
        rule.onNodeWithTag(TemaSheetTags.TITULO).assert(isHeading())
        assertEquals("Tema", rule.onNodeWithTag(TemaSheetTags.TITULO).fetchSemanticsNode().falado())
        rule.onNodeWithTag(TemaSheetTags.FECHAR).assert(hasRole(Role.Button)).assertHeightIsAtLeast(48.dp)
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Claro)).assertIsSelected().assert(hasRole(Role.RadioButton))
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Auto)).assertIsNotSelected().assert(hasRole(Role.RadioButton))
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Escuro)).assertIsNotSelected().assertHeightIsAtLeast(48.dp)
        assertEquals("Automático, segue o aparelho", rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Auto)).fetchSemanticsNode().falado())
        assertEquals("Claro", rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Claro)).fetchSemanticsNode().falado())
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Claro)).assert(hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)))
        val comResourceId = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
        rule.onNodeWithTag(TemaSheetTags.TITULO).assert(comResourceId)
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Escuro)).assert(comResourceId)
    }

    @Test
    fun `sheet do tema - escolher manda a opcao e Fechar manda FechouSeletorTema`() {
        setContent(base.copy(escolhendoTema = true))
        rule.waitForIdle()
        rule.onNodeWithTag(TemaSheetTags.opcao(Tema.Escuro)).performClick()
        rule.waitForIdle()
        assertEquals(listOf<Action>(Action.EscolheuTema(Tema.Escuro)), acoes)
    }

    @Test
    fun `sheet do tema - Fechar`() {
        setContent(base.copy(escolhendoTema = true))
        rule.waitForIdle()
        rule.onNodeWithTag(TemaSheetTags.FECHAR).performClick()
        rule.waitForIdle()
        assertEquals(listOf<Action>(Action.FechouSeletorTema), acoes)
    }

    private fun abrirEFechar(leitorAtivo: Boolean, aberto: State, fechado: State, tag: String) {
        var state by mutableStateOf(base)
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
                VoceScreen(state = state, send = {})
            }
        }
        rule.onNodeWithTag(tag).performScrollTo()
        rule.waitForIdle()
        state = aberto
        rule.waitForIdle()
        state = fechado
        rule.waitForIdle()
    }

    private fun focado(tag: String) =
        rule.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

    @Test
    fun `com leitor ativo o foco volta ao Tema quando a sheet fecha, que fala o valor novo`() {
        val escuro = base.copy(preferencias = PreferenciasDoAparelho(tema = Tema.Escuro))
        abrirEFechar(leitorAtivo = true, aberto = base.copy(escolhendoTema = true), fechado = escuro, tag = VoceTags.TEMA)
        // O atraso do foco corre em tempo real (não no relógio virtual do teste).
        rule.waitUntil(timeoutMillis = 3_000) { focado(VoceTags.TEMA) }
        rule.onNodeWithTag(VoceTags.TEMA).assertIsFocused()
        assertEquals("Escuro", rule.onNodeWithTag(VoceTags.TEMA).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun `com leitor ativo o foco volta ao Apagar quando o dialogo fecha`() {
        abrirEFechar(leitorAtivo = true, aberto = base.copy(confirmandoApagar = true), fechado = base, tag = VoceTags.APAGAR)
        rule.waitUntil(timeoutMillis = 3_000) { focado(VoceTags.APAGAR) }
        rule.onNodeWithTag(VoceTags.APAGAR).assertIsFocused()
    }

    @Test
    fun `sem leitor o foco nao muda quando a sheet fecha`() {
        abrirEFechar(leitorAtivo = false, aberto = base.copy(escolhendoTema = true), fechado = base, tag = VoceTags.TEMA)
        Thread.sleep(700)
        rule.waitForIdle()
        assertFalse(focado(VoceTags.TEMA))
    }

    // --- Diálogo ---

    @Test
    fun `dialogo de apagar - titulo, texto, Cancelar e Apagar`() {
        setContent(base.copy(confirmandoApagar = true))
        rule.waitForIdle()
        rule.onNode(SemanticsMatcher("titulo") { it.falado() == "Apagar dados deste aparelho?" }).assertExists()
        rule.onNode(SemanticsMatcher("texto") { it.falado()?.startsWith("Apaga o cache, o estado escolhido no Explorar e as preferências desta tela.") == true }).assertExists()
        rule.onNodeWithTag(VoceTags.APAGAR_CANCELAR).assert(hasRole(Role.Button)).performClick()
        rule.onNodeWithTag(VoceTags.APAGAR_CONFIRMAR).assert(hasRole(Role.Button)).performClick()
        assertEquals(listOf(Action.CancelouApagar, Action.ConfirmouApagar), acoes)
    }

    // --- Fonte 200% e escuro ---

    @Test
    fun `fonte 200 por cento - interruptor e valor descem para a linha de baixo, sem sair da largura`() {
        setContent(fontScale = 2f, escuro = true)
        val largura = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        listOf(
            VoceTags.TITULO, VoceTags.CONTA, VoceTags.SEGUINDO, VoceTags.notificacao(Notificacao.Gastos), VoceTags.TAMANHO_TEXTO,
            VoceTags.MODO_DADOS, VoceTags.TEMA, VoceTags.APAGAR, VoceTags.leitura("como-usamos-ia"), VoceTags.VERSAO,
        ).forEach { tag ->
            val b = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag dentro da largura ($b, $largura)", b.left >= 0f && b.right <= largura + 0.5f)
        }
        // O interruptor desceu: a linha cresce além dos 60 dp de uma linha só.
        rule.onNodeWithTag(VoceTags.notificacao(Notificacao.Votos)).assertHeightIsAtLeast(100.dp)
        rule.onNodeWithTag(VoceTags.TAMANHO_TEXTO).assertHeightIsAtLeast(60.dp)
    }

    @Test
    fun `sem dado de seguidos nao ha linha nem divisoria orfa e nada mostra erro`() {
        setContent(base.copy(seguindo = null))
        assertNull(rule.onAllNodes(SemanticsMatcher("erro") { it.falado()?.contains("Não foi possível") == true }).fetchSemanticsNodes().firstOrNull())
    }
}
