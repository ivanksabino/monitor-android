package dev.monitorcidadao.feature.explorar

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
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.testing.AmostrasExplorar
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Action
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Busca
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.State
import dev.monitorcidadao.feature.explorar.a11y.noDeAcessibilidade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Semântica da aba Explorar (03-explorar.md § Layout, Busca, Mudar estado e a11y-nativo.md §18), com estados fixos,
 * conferida na árvore do Compose e no nó real (`AccessibilityNodeInfo`, com o resource-id que o Trail usa).
 * Tela bem alta para a LazyColumn compor a tela inteira sem rolar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class ExplorarScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val conteudo = State(uf = UF.PB, casa = Casa.Camara, bancada = AmostrasExplorar.bancada(), carregando = false)
    private val acoes = mutableListOf<Action>()

    private fun setContent(
        state: State = conteudo,
        fontScale: Float = 1f,
        leitorAtivo: Boolean = false,
        escuro: Boolean = false,
    ) = rule.setContent {
        MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                // Como na raiz do app (MonitorApp): testTag vira resource-id para o Trail/uiautomator (a11y §17).
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    ExplorarScreen(state = state, send = { acoes += it })
                }
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun titulos(): List<String?> = rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() }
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

    /** Textos desenhados dentro do botão: a árvore não mesclada ainda traz os filhos do `clearAndSetSemantics`. */
    private fun textosVisiveis(tag: String): List<String> =
        rule.onAllNodes(hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    private fun bounds(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    // --- Hierarquia e cabeçalho ---

    @Test
    fun `titulos em ordem - h1 Explorar, h2 bancada, h3 do grupo, h2 temas e h2 listas`() {
        setContent()
        assertEquals(
            listOf("Explorar", "Sua bancada em Brasília", "Deputados federais, 12 da Paraíba", "Por tema", "Listas para fiscalizar"),
            titulos(),
        )
        rule.onNodeWithTag(ExplorarTags.TITULO).assert(isHeading())
    }

    @Test
    fun `campo de busca tem nome Buscar, aceita texto e o placeholder nao e falado em dobro`() {
        setContent()
        rule.onNodeWithTag(ExplorarTags.BUSCA)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Buscar")))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText))
        // Nó real: EditText editável com o resource-id e contentDescription vazio; o rótulo "Buscar" vai num filho do
        // campo, como o Compose faz com todo campo de texto (o mesmo do `TextField(label = …)` do Material 3).
        val campo = rule.noDeAcessibilidade(ExplorarTags.BUSCA)
        assertEquals("android.widget.EditText", campo.className?.toString())
        assertTrue(campo.isEditable)
        assertEquals(ExplorarTags.BUSCA, campo.viewIdResourceName)
        assertEquals(null, campo.contentDescription)
        rule.onNodeWithText("Deputado, senador, partido ou estado").assertDoesNotExist()
        rule.onNodeWithTag(ExplorarTags.BUSCA_LIMPAR).assertDoesNotExist()
    }

    @Test
    fun `Limpar busca aparece com texto, tem nome e devolve o foco ao campo`() {
        var state by mutableStateOf(conteudo.copy(termo = "ana"))
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    ExplorarScreen(state = state, send = { acoes += it; if (it == Action.LimpouBusca) state = state.copy(termo = "") })
                }
            }
        }
        rule.onNodeWithTag(ExplorarTags.BUSCA_LIMPAR).assert(hasRole(Role.Button)).assertHeightIsAtLeast(48.dp)
        no(ExplorarTags.BUSCA_LIMPAR, "Limpar busca", "android.widget.Button")

        rule.onNodeWithTag(ExplorarTags.BUSCA_LIMPAR).performClick()

        assertEquals(listOf<Action>(Action.LimpouBusca), acoes)
        rule.onNodeWithTag(ExplorarTags.BUSCA).assertIsFocused()
        rule.onNodeWithTag(ExplorarTags.BUSCA_LIMPAR).assertDoesNotExist()
    }

    @Test
    fun `Seu estado e Mudar estado sao duas paradas, o botao com 48 dp`() {
        setContent()
        no(ExplorarTags.UF, "Seu estado: Paraíba")
        no(ExplorarTags.MUDAR_UF, "Mudar estado", "android.widget.Button")
        rule.onNodeWithTag(ExplorarTags.MUDAR_UF).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouMudarUf), acoes)
    }

    // --- Segmentado Câmara | Senado ---

    @Test
    fun `segmentado segue o contrato de abas com o nome do grupo e a troca e idempotente`() {
        setContent()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Casa do Congresso")))
        rule.onNodeWithTag(ExplorarTags.CASA_CAMARA).assert(hasRole(Role.Tab)).assertIsSelected().assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithTag(ExplorarTags.CASA_SENADO).assert(hasRole(Role.Tab)).assertIsNotSelected().performClick()
        assertEquals(listOf<Action>(Action.TocouCasa(Casa.Senado)), acoes)

        val camara = rule.noDeAcessibilidade(ExplorarTags.CASA_CAMARA)
        assertEquals("Câmara", camara.text?.toString())
        assertTrue(camara.isSelected)
        assertEquals(0, camara.childCount)
        assertEquals(ExplorarTags.CASA_SENADO, rule.noDeAcessibilidade(ExplorarTags.CASA_SENADO).viewIdResourceName)
    }

    // --- Card do grupo ---

    @Test
    fun `card - cabecalho unico, 3 linhas com uma parada cada e Ver todos com o total`() {
        setContent()
        no(ExplorarTags.GRUPO_TITULO, "Deputados federais, 12 da Paraíba")
        rule.onNodeWithTag(ExplorarTags.GRUPO_TITULO).assert(isHeading())
        no(ExplorarTags.pessoa("cam-1001"), "Ana Ribeiro, Deputada federal, PEX, 92% de presença", "android.widget.Button")
        no(ExplorarTags.pessoa("cam-1003"), "Beatriz Farias, Deputada federal, PLV, 95% de presença")
        no(ExplorarTags.pessoa("cam-1002"), "Carlos Menezes, Deputado federal, PLV, 79% de presença")
        rule.onNodeWithTag(ExplorarTags.pessoa("cam-1004")).assertDoesNotExist()
        rule.onNodeWithTag(ExplorarTags.pessoa("cam-1001")).assertHeightIsAtLeast(64.dp)
        // Número e rótulo não são paradas soltas.
        rule.onNodeWithText("92%").assertDoesNotExist()
        rule.onAllNodesWithText("presença").assertCountEqualsZero()

        no(ExplorarTags.VER_TODOS, "Ver os 12 deputados da Paraíba", "android.widget.Button")
        rule.onNodeWithTag(ExplorarTags.VER_TODOS).assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithTag(ExplorarTags.pessoa("cam-1001")).performClick()
        assertEquals(listOf(Action.TocouVerTodos, Action.TocouPessoa(AmostrasExplorar.ana.id, OrigemPerfilExplorar.Bancada)), acoes)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEqualsZero() =
        assertEquals(0, fetchSemanticsNodes().size)

    @Test
    fun `senado - Senadores e Ver os 3 senadores, com cargo no feminino`() {
        setContent(conteudo.copy(casa = Casa.Senado, bancada = AmostrasExplorar.bancada(casa = Casa.Senado)))
        no(ExplorarTags.GRUPO_TITULO, "Senadores, 3 da Paraíba")
        no(ExplorarTags.pessoa("sen-2001"), "Lúcia Farias, Senadora, PEX, 97% de presença")
        no(ExplorarTags.VER_TODOS, "Ver os 3 senadores da Paraíba")
        rule.onNodeWithTag(ExplorarTags.CASA_SENADO).assertIsSelected()
    }

    @Test
    fun `pessoa sem presenca mostra so nome e cargo`() {
        val semPresenca = AmostrasExplorar.pessoa("cam-1099", "Nara Lins", Cargo.DeputadaFederal, "PNM", presencaPct = null)
        setContent(conteudo.copy(bancada = AmostrasExplorar.bancada(pessoas = listOf(semPresenca), total = 1, proximoCursor = null)))
        no(ExplorarTags.pessoa("cam-1099"), "Nara Lins, Deputada federal, PNM")
        no(ExplorarTags.VER_TODOS, "Ver o único deputado da Paraíba")
    }

    @Test
    fun `UF sem bancada mostra a frase e nao oferece Ver todos`() {
        setContent(conteudo.copy(uf = UF.SP, bancada = AmostrasExplorar.vazia(UF.SP)))
        no(ExplorarTags.GRUPO_TITULO, "Deputados federais, 0 de São Paulo")
        rule.onNodeWithText("Nenhum parlamentar encontrado para este estado.").assertExists()
        rule.onNodeWithTag(ExplorarTags.VER_TODOS).assertDoesNotExist()
    }

    // --- Estados da aba ---

    @Test
    fun `carregando e um elemento so e o resto da tela continua`() {
        setContent(conteudo.copy(bancada = null, carregando = true))
        no(ExplorarTags.CARREGANDO, "Carregando a bancada")
        rule.onNodeWithTag(ExplorarTags.ENTENDA).assertExists()
        rule.onNodeWithTag(ExplorarTags.tema(Tema.Saude)).assertExists()
    }

    @Test
    fun `erro sem cache no lugar do card com Tentar de novo, e o resto continua`() {
        setContent(conteudo.copy(bancada = null, carregando = false, erro = AppError.SemConexao))
        no(ExplorarTags.ERRO, "Não foi possível carregar a bancada.")
        rule.onNodeWithTag(ExplorarTags.ERRO).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        rule.onNodeWithTag(ExplorarTags.ERRO_TENTAR).assert(hasRole(Role.Button)).performClick()
        assertEquals(listOf<Action>(Action.TocouTentarDeNovo), acoes)
        rule.onNodeWithTag(ExplorarTags.GRUPO_TITULO).assertDoesNotExist()
        rule.onNodeWithTag(ExplorarTags.lista(ListaFiscalizar.Faltas)).assertExists()
    }

    @Test
    fun `offline com cache mostra o aviso como um elemento`() {
        setContent(conteudo.copy(mostrandoDadosSalvos = true))
        no(ExplorarTags.DADOS_SALVOS, "Mostrando dados salvos")
        rule.onNodeWithTag(ExplorarTags.GRUPO_TITULO).assertExists()
    }

    // --- Entenda, temas e listas ---

    @Test
    fun `card do Entenda e um botao com titulo e texto`() {
        setContent()
        no(
            ExplorarTags.ENTENDA,
            "E o vereador? E o deputado estadual? O Monitor acompanha só o Congresso. Para entender o que cada um faz e como cobrar, veja o Entenda.",
            "android.widget.Button",
        )
        rule.onNodeWithTag(ExplorarTags.ENTENDA).performClick()
        assertEquals(listOf<Action>(Action.TocouEntenda), acoes)
    }

    @Test
    fun `temas sao 6 botoes com nome e em breve e abrem Em breve`() {
        setContent()
        val esperado = mapOf(
            Tema.Saude to "Saúde, em breve",
            Tema.Educacao to "Educação, em breve",
            Tema.Transporte to "Transporte, em breve",
            Tema.Seguranca to "Segurança, em breve",
            Tema.MeioAmbiente to "Meio ambiente, em breve",
            Tema.Impostos to "Impostos, em breve",
        )
        esperado.forEach { (tema, nome) -> no(ExplorarTags.tema(tema), nome, "android.widget.Button") }
        assertEquals("explorar_tema_meio_ambiente", ExplorarTags.tema(Tema.MeioAmbiente))
        rule.onNodeWithTag(ExplorarTags.tema(Tema.Saude)).performClick()
        assertEquals(listOf<Action>(Action.TocouTema("Saúde")), acoes)
        // 2 colunas em fonte normal.
        assertEquals(bounds(ExplorarTags.tema(Tema.Saude)).top, bounds(ExplorarTags.tema(Tema.Educacao)).top)
    }

    @Test
    fun `listas falam titulo e fonte sem ponto medio, com a UF escolhida, e abrem Em breve`() {
        setContent(conteudo.copy(uf = UF.PE))
        no(ExplorarTags.lista(ListaFiscalizar.Faltas), "Quem mais faltou. Deputados de Pernambuco, Câmara, em breve", "android.widget.Button")
        no(ExplorarTags.lista(ListaFiscalizar.Gastos), "Maiores gastos da cota. Deputados de Pernambuco, Câmara, em breve")
        no(ExplorarTags.lista(ListaFiscalizar.Projetos), "Projetos que andaram na semana. Câmara e Senado, em breve")
        no(
            ExplorarTags.lista(ListaFiscalizar.Emendas),
            "Para onde foram as emendas da bancada. Por área, bancada de Pernambuco, Portal da Transparência, em breve",
        )
        no(ExplorarTags.LISTAS_NOTA, "As listas mostram o dado como saiu da fonte, sem nota nem selo de bom ou ruim. Cada número abre a origem.")
        // Slugs dos ids iguais aos do iOS.
        assertEquals(
            listOf("explorar_lista_faltas_outubro", "explorar_lista_gastos_cota", "explorar_lista_projetos_semana", "explorar_lista_emendas_bancada"),
            ListaFiscalizar.entries.map(ExplorarTags::lista),
        )
        rule.onNodeWithTag(ExplorarTags.lista(ListaFiscalizar.Faltas)).assertHeightIsAtLeast(64.dp).performClick()
        assertEquals(listOf<Action>(Action.TocouLista("Quem mais faltou")), acoes)
    }

    @Test
    fun `temas e listas nao mostram nem falam numero ou data de atualizacao (D-43)`() {
        setContent()
        val visiveis = Tema.entries.associate { ExplorarTags.tema(it) to textosVisiveis(ExplorarTags.tema(it)) } +
            ListaFiscalizar.entries.associate { ExplorarTags.lista(it) to textosVisiveis(ExplorarTags.lista(it)) }
        assertEquals(
            mapOf(
                "explorar_tema_saude" to listOf("Saúde", "Em breve"),
                "explorar_tema_educacao" to listOf("Educação", "Em breve"),
                "explorar_tema_transporte" to listOf("Transporte", "Em breve"),
                "explorar_tema_seguranca" to listOf("Segurança", "Em breve"),
                "explorar_tema_meio_ambiente" to listOf("Meio ambiente", "Em breve"),
                "explorar_tema_impostos" to listOf("Impostos", "Em breve"),
                "explorar_lista_faltas_outubro" to listOf("Quem mais faltou", "Deputados da Paraíba · Câmara · em breve"),
                "explorar_lista_gastos_cota" to listOf("Maiores gastos da cota", "Deputados da Paraíba · Câmara · em breve"),
                "explorar_lista_projetos_semana" to listOf("Projetos que andaram na semana", "Câmara e Senado · em breve"),
                "explorar_lista_emendas_bancada" to
                    listOf("Para onde foram as emendas da bancada", "Por área, bancada da Paraíba · Portal da Transparência · em breve"),
            ),
            visiveis,
        )
        val ficticio = Regex("\\d|atualizad", RegexOption.IGNORE_CASE)
        visiveis.forEach { (tag, textos) ->
            val falado = rule.onNodeWithTag(tag).fetchSemanticsNode().falado().orEmpty()
            assertTrue("$tag tem nome", falado.isNotEmpty())
            (textos + falado).forEach { assertFalse("$tag: $it", ficticio.containsMatchIn(it)) }
        }
    }

    // --- Busca ---

    @Test
    fun `resultados substituem o conteudo, com a UF no nome de cada linha`() {
        setContent(conteudo.copy(termo = "farias", busca = Busca.Resultados("farias", listOf(AmostrasExplorar.beatriz, AmostrasExplorar.lucia))))
        no(ExplorarTags.resultado("cam-1003"), "Beatriz Farias, Deputada federal, PLV, Paraíba, 95% de presença", "android.widget.Button")
        no(ExplorarTags.resultado("sen-2001"), "Lúcia Farias, Senadora, PEX, Paraíba, 97% de presença")
        rule.onNodeWithTag(ExplorarTags.GRUPO_TITULO).assertDoesNotExist()
        rule.onNodeWithTag(ExplorarTags.ENTENDA).assertDoesNotExist()
        rule.onNodeWithTag(ExplorarTags.TITULO).assertExists() // o cabeçalho fica
        assertEquals(listOf("Explorar", "Resultados da busca"), titulos())
        rule.onNodeWithTag(ExplorarTags.resultado("sen-2001")).performClick()
        assertEquals(listOf<Action>(Action.TocouPessoa(AmostrasExplorar.lucia.id, OrigemPerfilExplorar.Busca)), acoes)
    }

    @Test
    fun `buscando e um elemento, sem live region (o anuncio e o do resultado)`() {
        setContent(conteudo.copy(termo = "ana", busca = Busca.Buscando))
        no(ExplorarTags.BUSCANDO, "Buscando")
        rule.onNodeWithTag(ExplorarTags.BUSCANDO).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun `sem resultado cita o termo e explica a busca`() {
        setContent(conteudo.copy(termo = "fulano", busca = Busca.Resultados("fulano", emptyList())))
        no(ExplorarTags.BUSCA_VAZIO, "Ninguém encontrado para “fulano”. A busca é por nome, partido ou estado.")
    }

    @Test
    fun `erro da busca com Tentar de novo`() {
        setContent(conteudo.copy(termo = "ana", busca = Busca.Erro(AppError.SemConexao)))
        no(ExplorarTags.BUSCA_ERRO, "Não foi possível buscar.")
        rule.onNodeWithTag(ExplorarTags.BUSCA_ERRO_TENTAR).assert(hasRole(Role.Button)).performClick()
        assertEquals(listOf<Action>(Action.TocouTentarDeNovoBusca), acoes)
    }

    // --- Sheet "Seu estado" ---

    @Test
    fun `sheet tem h1, Fechar e as 27 UFs com o selecionado na semantica e resource-id`() {
        setContent(conteudo.copy(escolhendoUf = true))
        rule.waitForIdle()
        rule.onNodeWithTag(UfSheetTags.TITULO).assert(isHeading())
        assertEquals("Seu estado", rule.onNodeWithTag(UfSheetTags.TITULO).fetchSemanticsNode().falado())
        rule.onNodeWithTag(UfSheetTags.FECHAR).assert(hasRole(Role.Button)).assertHeightIsAtLeast(48.dp)
        rule.onNodeWithTag(UfSheetTags.uf(UF.PB)).assertIsSelected().assert(hasRole(Role.Button))
        rule.onNodeWithTag(UfSheetTags.uf(UF.PE)).assertIsNotSelected()
        // O label não muda com o estado (a11y §6).
        assertEquals("Paraíba", rule.onNodeWithTag(UfSheetTags.uf(UF.PB)).fetchSemanticsNode().falado())
        // A sheet é outra janela: precisa ligar testTagsAsResourceId na raiz dela (BUG-004).
        val comResourceId = hasAnyAncestor(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
        rule.onNodeWithTag(UfSheetTags.TITULO).assert(comResourceId)
        rule.onNodeWithTag(UfSheetTags.uf(UF.TO)).assert(comResourceId)
        // Ordem por nome: Amapá antes de Amazonas (AP vem antes de AM), Acre primeiro.
        assertTrue(bounds(UfSheetTags.uf(UF.AC)).top < bounds(UfSheetTags.uf(UF.AP)).top)
        assertTrue(bounds(UfSheetTags.uf(UF.AP)).top < bounds(UfSheetTags.uf(UF.AM)).top)
    }

    @Test
    fun `tocar numa UF fecha a sheet e manda a escolha`() {
        setContent(conteudo.copy(escolhendoUf = true))
        rule.waitForIdle()
        rule.onNodeWithTag(UfSheetTags.uf(UF.PE)).performClick()
        rule.waitForIdle()
        assertEquals(listOf<Action>(Action.EscolheuUf(UF.PE)), acoes)
    }

    @Test
    fun `Fechar manda FechouSeletorUf`() {
        setContent(conteudo.copy(escolhendoUf = true))
        rule.waitForIdle()
        rule.onNodeWithTag(UfSheetTags.FECHAR).performClick()
        rule.waitForIdle()
        assertEquals(listOf<Action>(Action.FechouSeletorUf), acoes)
    }

    private fun abrirEFecharSheet(leitorAtivo: Boolean) {
        var state by mutableStateOf(conteudo)
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
                ExplorarScreen(state = state, send = {})
            }
        }
        rule.waitForIdle()
        state = conteudo.copy(escolhendoUf = true)
        rule.waitForIdle()
        state = conteudo.copy(escolhendoUf = false, uf = UF.PE)
        rule.waitForIdle()
    }

    private fun focado(tag: String) =
        rule.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

    @Test
    fun `com leitor ativo o foco volta ao Mudar estado quando a sheet fecha, com a UF nova no texto`() {
        abrirEFecharSheet(leitorAtivo = true)
        // O atraso de 350 ms do foco corre em tempo real (não no relógio virtual do teste).
        rule.waitUntil(timeoutMillis = 3_000) { focado(ExplorarTags.MUDAR_UF) }
        rule.onNodeWithTag(ExplorarTags.MUDAR_UF).assertIsFocused()
        assertEquals("Seu estado: Pernambuco", rule.onNodeWithTag(ExplorarTags.UF).fetchSemanticsNode().falado())
    }

    @Test
    fun `sem leitor o foco nao muda quando a sheet fecha`() {
        abrirEFecharSheet(leitorAtivo = false)
        Thread.sleep(700)
        rule.waitForIdle()
        rule.onNodeWithTag(ExplorarTags.MUDAR_UF).assertIsNotFocused()
    }

    // --- Fonte 200% e temas claro/escuro ---

    @Test
    fun `em fonte 200 por cento temas viram 1 coluna, Mudar estado desce e o cabecalho do grupo empilha sem sair da tela`() {
        setContent(fontScale = 2f)
        val saude = bounds(ExplorarTags.tema(Tema.Saude))
        val educacao = bounds(ExplorarTags.tema(Tema.Educacao))
        assertTrue("temas em 1 coluna", educacao.top >= saude.bottom)
        assertTrue("Mudar estado abaixo de Seu estado", bounds(ExplorarTags.MUDAR_UF).top >= bounds(ExplorarTags.UF).bottom)
        val largura = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        listOf(ExplorarTags.pessoa("cam-1001"), ExplorarTags.VER_TODOS, ExplorarTags.ENTENDA, ExplorarTags.lista(ListaFiscalizar.Emendas))
            .forEach { assertTrue("$it dentro da largura", bounds(it).right <= largura + 0.5f) }
        // O texto cresce: a linha da pessoa passa dos 64 dp.
        assertTrue(bounds(ExplorarTags.pessoa("cam-1001")).height > 64f)
        no(ExplorarTags.GRUPO_TITULO, "Deputados federais, 12 da Paraíba")
    }

    @Test
    fun `tema escuro desenha a mesma arvore`() {
        setContent(escuro = true)
        assertEquals(
            listOf("Explorar", "Sua bancada em Brasília", "Deputados federais, 12 da Paraíba", "Por tema", "Listas para fiscalizar"),
            titulos(),
        )
        no(ExplorarTags.tema(Tema.Impostos), "Impostos, em breve")
    }
}
