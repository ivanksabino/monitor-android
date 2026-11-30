package dev.monitorcidadao.feature.entenda

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.testing.AmostrasEntenda
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.Poder
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.entenda.EntendaViewModel.Action
import dev.monitorcidadao.feature.entenda.EntendaViewModel.State
import dev.monitorcidadao.feature.entenda.a11y.noDeAcessibilidade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Semântica da aba Entenda (04-entenda.md § Layout e a11y-nativo.md §18) com estados fixos, conferida na árvore do
 * Compose e no nó real (`AccessibilityNodeInfo`, com o resource-id que o Trail usa). Tela bem alta para a LazyColumn
 * compor tudo sem rolar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h6000dp")
class EntendaScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val conteudo = State(conteudo = AmostrasEntenda.conteudo(), carregando = false)
    private val acoes = mutableListOf<Action>()

    private fun setContent(state: State = conteudo, fontScale: Float = 1f, escuro: Boolean = false) = rule.setContent {
        MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                // Como na raiz do app (MonitorApp): testTag vira resource-id para o Trail/uiautomator (a11y §17).
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    EntendaScreen(state = state, send = { acoes += it })
                }
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun titulos(): List<String?> = rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() }
    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
    private fun bounds(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** Nó real: id (resource-id), nome e nenhum filho falso. */
    private fun no(tag: String, nome: String, classe: String? = null): AccessibilityNodeInfo {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals("resource-id de $tag", tag, no.viewIdResourceName)
        assertEquals("nome de $tag", nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
        classe?.let { assertEquals("papel de $tag", it, no.className?.toString()) }
        return no
    }

    /** Nós (fora da árvore mesclada) com o texto exato. */
    private fun nosComTexto(texto: String) = rule.onAllNodes(
        SemanticsMatcher("texto ou nome = $texto") { it.falado() == texto },
    ).fetchSemanticsNodes()

    private val titulosFederal = listOf(
        "Entenda",
        "Executivo: Presidência da República",
        "Legislativo: Congresso Nacional",
        "Judiciário: STF, STJ e Justiça Federal",
        "Mito ou verdade? Deputado federal traz dinheiro para a cidade?",
        "Para saber mais",
    )

    // --- Hierarquia ---

    @Test
    fun `titulos - h1 Entenda, um h2 por card (overline e nome num no so), mito e Para saber mais`() {
        setContent()
        assertEquals(titulosFederal, titulos())
        no(EntendaTags.TITULO, "Entenda")
        no(EntendaTags.poder(Poder.Executivo), "Executivo: Presidência da República")
        rule.onNodeWithTag(EntendaTags.poder(Poder.Executivo)).assert(isHeading())
        // O overline em caixa alta e a letra decorativa não são paradas soltas.
        assertTrue(nosComTexto("EXECUTIVO").isEmpty())
        assertTrue(nosComTexto("E").isEmpty())
    }

    // --- Blocos ---

    @Test
    fun `cada bloco e um elemento com rotulo e texto juntos, sem o rotulo em caixa alta`() {
        setContent()
        val esperados = listOf(
            "Faz: Executa as políticas nacionais e o orçamento federal. Propõe leis, sanciona ou veta.",
            "Não faz: Cuidar do posto de saúde do seu bairro: isso é da prefeitura.",
            "Tem o dever de: Publicar os gastos no Portal da Transparência e prestar contas ao Congresso, com ajuda do TCU.",
            "Você pode: Pedir qualquer informação pública pelo Fala.BR. A resposta tem prazo de 20 dias, prorrogável por mais 10.",
        )
        esperados.forEach { texto ->
            val nos = nosComTexto(texto)
            assertEquals(texto, 1, nos.size)
            assertTrue("$texto com mergeDescendants", nos.single().config.isMergingSemanticsOfDescendants)
            assertTrue("$texto sem filhos na árvore", nos.single().children.isEmpty())
        }
        listOf("FAZ", "NÃO FAZ", "TEM O DEVER DE", "VOCÊ PODE").forEach { assertTrue(it, nosComTexto(it).isEmpty()) }
        // Texto do bloco não aparece sozinho (não é falado em dobro).
        assertTrue(nosComTexto("Executar obras ou contratar serviços.").isEmpty())
    }

    // --- Segmentado ---

    @Test
    fun `segmentado segue o contrato de abas com o nome do grupo e a troca e idempotente`() {
        setContent()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Esfera de governo")))
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Federal)).assert(hasRole(Role.Tab)).assertIsSelected().assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Estadual)).assert(hasRole(Role.Tab)).assertIsNotSelected().performClick()
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Municipal)).assertIsNotSelected()
        assertEquals(listOf<Action>(Action.TocouEsfera(Esfera.Estadual)), acoes)
        // Fonte normal: os três lado a lado.
        assertEquals(bounds(EntendaTags.esfera(Esfera.Federal)).top, bounds(EntendaTags.esfera(Esfera.Municipal)).top)

        val federal = rule.noDeAcessibilidade(EntendaTags.esfera(Esfera.Federal))
        assertEquals("Federal", federal.text?.toString())
        assertTrue(federal.isSelected)
        assertEquals(0, federal.childCount)
        assertEquals(EntendaTags.esfera(Esfera.Municipal), rule.noDeAcessibilidade(EntendaTags.esfera(Esfera.Municipal)).viewIdResourceName)
    }

    @Test
    fun `trocar de esfera troca os cards e o segmentado continua o mesmo no (o foco fica nele)`() {
        var state by mutableStateOf(conteudo)
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                EntendaScreen(state = state, send = { a -> if (a is Action.TocouEsfera) state = state.copy(esfera = a.esfera) })
            }
        }
        val antes = rule.onNodeWithTag(EntendaTags.esfera(Esfera.Municipal)).fetchSemanticsNode().id
        val topoAntes = bounds(EntendaTags.esfera(Esfera.Municipal)).top

        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Municipal)).performClick()
        rule.waitForIdle()

        // Mesmo nó semântico (o id virtual que o TalkBack segura) e no mesmo lugar: nada rolou nem foi recriado.
        assertEquals(antes, rule.onNodeWithTag(EntendaTags.esfera(Esfera.Municipal)).fetchSemanticsNode().id)
        assertEquals(topoAntes, bounds(EntendaTags.esfera(Esfera.Municipal)).top)
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Municipal)).assertIsSelected()
        assertEquals(
            listOf(
                "Entenda",
                "Executivo: Prefeitura",
                "Legislativo: Câmara Municipal",
                "Judiciário: Não existe Judiciário municipal",
                "Mito ou verdade? Vereador pode tapar o buraco da minha rua?",
                "Para saber mais",
            ),
            titulos(),
        )
    }

    // --- Linha de contexto ---

    @Test
    fun `contexto e um elemento com onde e nota, e o estadual usa a UF do Explorar ou Seu estado`() {
        var state by mutableStateOf(conteudo)
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) { EntendaScreen(state = state, send = {}) }
            }
        }
        no(EntendaTags.CONTEXTO, "Brasil. É o nível que o Monitor acompanha: Câmara e Senado.")
        state = conteudo.copy(esfera = Esfera.Estadual, uf = UF.PE)
        rule.waitForIdle()
        no(EntendaTags.CONTEXTO, "Pernambuco. Aqui é para entender e saber onde cobrar. O Monitor acompanha só o Congresso.")
        state = conteudo.copy(esfera = Esfera.Estadual, uf = null)
        rule.waitForIdle()
        no(EntendaTags.CONTEXTO, "Seu estado. Aqui é para entender e saber onde cobrar. O Monitor acompanha só o Congresso.")
        state = conteudo.copy(esfera = Esfera.Municipal, uf = UF.PE)
        rule.waitForIdle()
        no(EntendaTags.CONTEXTO, "Sua cidade. Aqui é para entender e saber onde cobrar. O Monitor acompanha só o Congresso.")
    }

    // --- Link, card não existe, mito, para saber mais ---

    @Test
    fun `link do Legislativo e um botao de 48 dp que leva ao Explorar, e so ele tem link`() {
        setContent()
        no(EntendaTags.link(Poder.Legislativo), "Ver a bancada do seu estado", "android.widget.Button")
        rule.onNodeWithTag(EntendaTags.link(Poder.Legislativo)).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouLink(DestinoEntenda.Explorar)), acoes)
        rule.onNodeWithTag(EntendaTags.link(Poder.Executivo)).assertDoesNotExist()
        rule.onNodeWithTag(EntendaTags.link(Poder.Judiciario)).assertDoesNotExist()
    }

    @Test
    fun `card nao existe tem h2 proprio, o texto e Voce pode como um elemento`() {
        setContent(conteudo.copy(esfera = Esfera.Municipal))
        no(EntendaTags.poder(Poder.Judiciario), "Judiciário: Não existe Judiciário municipal")
        rule.onNodeWithTag(EntendaTags.poder(Poder.Judiciario)).assert(isHeading())
        assertEquals(1, nosComTexto("Casos da cidade vão para a Justiça estadual (Tribunal de Justiça).").size)
        assertEquals(1, nosComTexto("Você pode: Procurar o Juizado Especial da sua comarca.").size)
    }

    @Test
    fun `mito e um cabecalho com overline e pergunta, e a resposta vem logo depois`() {
        setContent()
        no(EntendaTags.MITO, "Mito ou verdade? Deputado federal traz dinheiro para a cidade?")
        rule.onNodeWithTag(EntendaTags.MITO).assert(isHeading())
        assertEquals(1, nosComTexto("Em parte. Ele indica emendas ao orçamento; quem executa o gasto é o governo federal, o estado ou a prefeitura.").size)
        assertTrue(nosComTexto("MITO OU VERDADE?").isEmpty())
        assertTrue(bounds(EntendaTags.MITO).top > bounds(EntendaTags.poder(Poder.Judiciario)).top)
    }

    @Test
    fun `Para saber mais - cada linha e um botao com o titulo, de pelo menos 52 dp, que abre a leitura`() {
        setContent()
        no(EntendaTags.leitura("direitos-e-deveres"), "Seus direitos e deveres como cidadão", "android.widget.Button")
        no(EntendaTags.leitura("lei-de-acesso"), "Como pedir informação pública (Lei de Acesso)")
        no(EntendaTags.leitura("quem-resolve"), "Quem resolve? Do buraco na rua ao INSS")
        rule.onNodeWithTag(EntendaTags.leitura("quem-resolve")).assertHeightIsAtLeast(52.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouLeitura("quem-resolve")), acoes)
    }

    // --- Estados ---

    @Test
    fun `carregando e um elemento so, com o cabecalho e o segmentado na tela`() {
        setContent(State())
        no(EntendaTags.CARREGANDO, "Carregando o Entenda")
        rule.onNodeWithTag(EntendaTags.TITULO).assertExists()
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Federal)).assertIsSelected()
        rule.onNodeWithTag(EntendaTags.CONTEXTO).assertDoesNotExist()
    }

    @Test
    fun `erro sem cache com Tentar de novo`() {
        setContent(State(carregando = false, erro = AppError.SemConexao))
        no(EntendaTags.ERRO, "Não foi possível carregar o Entenda.")
        rule.onNodeWithTag(EntendaTags.ERRO).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        rule.onNodeWithTag(EntendaTags.ERRO_TENTAR).assert(hasRole(Role.Button)).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouTentarDeNovo), acoes)
        rule.onNodeWithTag(EntendaTags.CARREGANDO).assertDoesNotExist()
    }

    @Test
    fun `offline com cache mostra o aviso como um elemento e o conteudo`() {
        setContent(conteudo.copy(mostrandoDadosSalvos = true))
        no(EntendaTags.DADOS_SALVOS, "Mostrando dados salvos")
        rule.onNodeWithTag(EntendaTags.poder(Poder.Executivo)).assertExists()
    }

    // --- Fonte 200% e temas ---

    @Test
    fun `em fonte 200 por cento nada sai da largura nem corta texto`() {
        setContent(fontScale = 2f)
        val largura = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        (Poder.entries.map(EntendaTags::poder) + listOf(EntendaTags.CONTEXTO, EntendaTags.MITO, EntendaTags.link(Poder.Legislativo), EntendaTags.leitura("quem-resolve")) +
            Esfera.entries.map(EntendaTags::esfera))
            .forEach { assertTrue("$it dentro da largura", bounds(it).right <= largura + 0.5f) }
        // Nenhum texto com corte: todo Text que ainda tem layout na árvore quebra linha sem limite e sem reticências
        // (a medida do Robolectric não serve para "coube": a fonte dele é falsa).
        val comLayout = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(comLayout.isNotEmpty())
        comLayout.forEach { n ->
            val resultados = mutableListOf<TextLayoutResult>()
            n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(resultados)
            resultados.forEach {
                assertEquals("sem limite de linhas: ${n.falado()}", Int.MAX_VALUE, it.layoutInput.maxLines)
                assertTrue("quebra linha: ${n.falado()}", it.layoutInput.softWrap)
                assertFalse("sem reticências: ${n.falado()}", it.layoutInput.overflow == TextOverflow.Ellipsis)
            }
        }
        // Segmentado empilhado: cada esfera numa linha, na largura toda (nada de "Estadua/l"), e o contrato de abas fica.
        val federal = bounds(EntendaTags.esfera(Esfera.Federal))
        val estadual = bounds(EntendaTags.esfera(Esfera.Estadual))
        val municipal = bounds(EntendaTags.esfera(Esfera.Municipal))
        assertTrue("esferas empilhadas", estadual.top >= federal.bottom && municipal.top >= estadual.bottom)
        assertTrue("esfera na largura toda", federal.width > largura * 0.8f)
        rule.onNodeWithTag(EntendaTags.esfera(Esfera.Federal)).assertIsSelected().assert(hasRole(Role.Tab))
        // Texto cresce: o link passa dos 48 dp e continua um nó só.
        no(EntendaTags.link(Poder.Legislativo), "Ver a bancada do seu estado")
        no(EntendaTags.poder(Poder.Executivo), "Executivo: Presidência da República")
    }

    @Test
    fun `tema escuro desenha a mesma arvore`() {
        setContent(escuro = true)
        assertEquals(titulosFederal, titulos())
        no(EntendaTags.MITO, "Mito ou verdade? Deputado federal traz dinheiro para a cidade?")
        no(EntendaTags.leitura("lei-de-acesso"), "Como pedir informação pública (Lei de Acesso)")
    }
}
