package dev.monitorcidadao.feature.perfil.dinheiro

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.DeclaracaoBens
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.feature.perfil.PerfilScreen
import dev.monitorcidadao.feature.perfil.PerfilTags
import dev.monitorcidadao.feature.perfil.PerfilViewModel
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Secao
import dev.monitorcidadao.feature.perfil.a11y.noDeAcessibilidade
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Action
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.State
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.StatusDinheiro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Semântica da seção Dinheiro dentro da PerfilScreen (02-dinheiro.md § A11y e casos de QA), com estados fixos,
 * conferida na árvore do Compose e no nó real (`AccessibilityNodeInfo`, com o resource-id que o Trail usa).
 * Tela bem alta para a LazyColumn compor a seção inteira sem rolar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class DinheiroSecaoA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val outubro = AnoMes(2027, 10)
    private val perfil = PerfilViewModel.State(pessoa = Amostras.pessoa(), secao = Secao.Dinheiro)
    private val conteudo = State(StatusDinheiro.Conteudo, AmostrasDinheiro.dinheiro(), mesSelecionado = outubro)
    private val acoes = mutableListOf<Action>()

    private fun setContent(
        dinheiro: State? = conteudo,
        perfilState: PerfilViewModel.State = perfil,
        fontScale: Float = 1f,
        escala: () -> Float = { fontScale },
        leitorAtivo: Boolean = false,
        focar: () -> Int = { 0 },
    ) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = leitorAtivo, announcer = A11yAnnouncer.None) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, escala())) {
                // Como na raiz do app (MonitorApp): testTag vira resource-id para o Trail/uiautomator (a11y §17).
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    PerfilScreen(
                        state = perfilState,
                        send = {},
                        dinheiro = dinheiro,
                        sendDinheiro = { acoes += it },
                        focarTituloDinheiro = focar(),
                    )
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
    private fun no(tag: String, nome: String): AccessibilityNodeInfo {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals("resource-id de $tag", tag, no.viewIdResourceName)
        assertEquals("nome de $tag", nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
        return no
    }

    // --- Hierarquia e Gherkin "Árvore de acessibilidade da seção" ---

    @Test
    fun `h2 oculto Dinheiro seguido dos h3 dos cards, e o Como ler nao e cabecalho`() {
        setContent()

        assertEquals(
            listOf(
                "Ana Ribeiro", "Resumo do mandato em 2027", "Dinheiro", "Cota parlamentar em 2027", "Para onde foi",
                "Quem mais recebeu", "Emendas", "Patrimônio declarado",
            ),
            titulos(),
        )
        no(DinheiroTags.COMO_LER, "Como ler. Cota não é salário. É reembolso de despesa do mandato, sempre com nota fiscal. O salário é igual para todos os deputados e não entra nesta conta.")
    }

    @Test
    fun `cota - total e media num elemento, resumo do grafico como imagem e meses no contrato de abas`() {
        setContent()

        no(DinheiroTags.COTA_TOTAL, "112,3 mil reais; média de 11,2 mil reais por mês, de janeiro a outubro")
        rule.onNodeWithText("R$ 112,3 mil").assertDoesNotExist()
        val resumo = "Gasto da cota por mês em 2027, de janeiro a outubro. Maior em março, 14,2 mil reais; menor em janeiro, 6,1 mil reais."
        rule.onNodeWithTag(DinheiroTags.COTA_RESUMO_GRAFICO).assert(hasRole(Role.Image))
        no(DinheiroTags.COTA_RESUMO_GRAFICO, resumo)

        val outubroNo = no(DinheiroTags.mes("2027-10"), "Outubro, 12,7 mil reais")
        assertTrue(outubroNo.isSelected)
        assertEquals("posição 10 de 10", 9, outubroNo.collectionItemInfo.let { maxOf(it.rowIndex, it.columnIndex) })
        rule.onNodeWithTag(DinheiroTags.mes("2027-10")).assertIsSelected().assert(hasRole(Role.Tab))
        rule.onNodeWithTag(DinheiroTags.mes("2027-03")).assertIsNotSelected()
        assertEquals("Escolha um mês", rule.noDeAcessibilidade(DinheiroTags.COTA_MESES).contentDescription?.toString())

        no(DinheiroTags.COTA_DETALHE, "Outubro: 12,7 mil reais. Maior item: Passagens aéreas. Notas de outubro ainda podem chegar nos próximos meses.")
        // Siglas dos meses fora da árvore.
        rule.onAllNodesWithText("O").assertCountEquals(0)
        rule.onAllNodesWithText("J").assertCountEquals(0)
    }

    @Test
    fun `tocar num mes manda TocouMes e tocar no selecionado nao manda nada`() {
        setContent()

        rule.onNodeWithTag(DinheiroTags.mes("2027-10")).performClick()
        assertTrue(acoes.isEmpty())
        rule.onNodeWithTag(DinheiroTags.mes("2027-03")).performClick()
        assertEquals(listOf<Action>(Action.TocouMes(AnoMes(2027, 3))), acoes)
    }

    @Test
    fun `mes selecionado mostra o detalhe dele`() {
        setContent(conteudo.copy(mesSelecionado = AnoMes(2027, 3)))

        no(DinheiroTags.COTA_DETALHE, "Março: 14,2 mil reais. Maior item: Divulgação. Maior gasto do ano: impressão de informativo do mandato.")
        rule.onNodeWithTag(DinheiroTags.mes("2027-03")).assertIsSelected()
        rule.onNodeWithTag(DinheiroTags.mes("2027-10")).assertIsNotSelected()
    }

    @Test
    fun `listas com uma parada por linha e barras de categoria fora da arvore`() {
        setContent()

        no(DinheiroTags.categoria("passagens"), "Passagens aéreas, 48,1 mil reais, 43% da cota")
        no(DinheiroTags.categoria("outros"), "Outros, 6,2 mil reais, 6% da cota")
        no(DinheiroTags.fornecedor("forn-cam-1001-01"), "Agência Voa Mais Ltda, passagens, 31 notas, 29,7 mil reais")
        no(DinheiroTags.emenda("1"), "Paraíba, saúde, 2,4 milhões de reais pagos")
        no(DinheiroTags.emenda("2"), "Paraíba, educação, 200 mil reais pagos")
        no("dinheiro_emenda_3", "Vários estados, assistência social, 100 mil reais pagos")
        no(DinheiroTags.EMENDAS_OUTROS, "Outros 2 destinos, 400 mil reais pagos")
        rule.onAllNodesWithText("Passagens aéreas").assertCountEquals(0)
        rule.onAllNodes(hasRole(Role.Image)).fetchSemanticsNodes().map { it.falado() }.let { imagens ->
            // Só o resumo do gráfico e o progresso das emendas são imagens (as barras de categoria são decorativas).
            assertEquals(2, imagens.size)
        }
    }

    @Test
    fun `ver notas e link com o texto primeiro e Abre fora do app no fim (D-33) e papel de botao`() {
        setContent()

        val link = no(DinheiroTags.VER_NOTAS, "Ver as 214 notas na Câmara. Abre fora do app")
        assertEquals("android.widget.Button", link.className?.toString())
        assertEquals(null, link.actionList.first { it.id == AccessibilityNodeInfo.ACTION_CLICK }.label)
        rule.onNodeWithTag(DinheiroTags.VER_NOTAS).performClick()
        assertEquals(listOf<Action>(Action.TocouVerNotas), acoes)
    }

    @Test
    fun `emendas com destaques D-22, progresso como imagem e legenda`() {
        setContent()

        no(DinheiroTags.EMENDAS_EMPENHADAS, "8,4 milhões de reais, empenhados em emendas")
        no(DinheiroTags.EMENDAS_PAGAS, "3,1 milhões de reais, já pagos")
        rule.onNodeWithTag(DinheiroTags.EMENDAS_PROGRESSO).assert(hasRole(Role.Image))
        no(DinheiroTags.EMENDAS_PROGRESSO, "37% do valor empenhado em emendas já foi pago")
        rule.onNodeWithTag(DinheiroTags.EMENDAS_LEGENDA).assert(hasText("37% pago. O resto depende do governo federal liberar."))
        naoExistem(DinheiroTags.EMENDAS_NOTA)
    }

    @Test
    fun `nota aparece tambem quando nada foi empenhado`() {
        val emendas = AmostrasDinheiro.emendas(0).copy(nota = "Nota do servidor.")
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(emendas = emendas)))

        rule.onNodeWithTag(DinheiroTags.EMENDAS_VAZIO).assertExists()
        rule.onNodeWithTag(DinheiroTags.EMENDAS_NOTA).assert(hasText("Nota do servidor."))
    }

    @Test
    fun `nota das emendas e uma parada depois da lista`() {
        val nota = "Inclui 1 emenda reindicada, de autoria original de Carlos Menezes."
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(emendas = AmostrasDinheiro.emendas().copy(nota = nota))))

        rule.onNodeWithTag("dinheiro_emendas_nota").assert(hasText(nota))
        rule.onAllNodesWithText(nota).assertCountEquals(1)
        val fimDaLista = rule.onNodeWithTag(DinheiroTags.EMENDAS_OUTROS).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(rule.onNodeWithTag(DinheiroTags.EMENDAS_NOTA).fetchSemanticsNode().boundsInRoot.top >= fimDaLista)
    }

    @Test
    fun `patrimonio com valor primeiro, alta e quem declara no feminino, e fontes por extenso sem ponto medio`() {
        setContent()

        no(DinheiroTags.patrimonio(2022), "980 mil reais, declarado ao TSE na eleição de 2022")
        no(DinheiroTags.patrimonio(2026), "1,24 milhão de reais, declarado ao TSE na eleição de 2026")
        rule.onNodeWithTag(DinheiroTags.PATRIMONIO_NOTA)
            .assert(hasText("Alta de 27%. Quem declara é a própria candidata; o TSE publica, mas não confere os valores."))
        no(
            DinheiroTags.FONTES,
            "Fontes: Câmara dos Deputados (cota, atualizada em 19 de novembro de 2027), Portal da Transparência (emendas, semanal) e TSE (patrimônio, a cada eleição)",
        )
    }

    @Test
    fun `senadora - notas no Senado, um bloco so de patrimonio sem alta e Como ler fala em senadores`() {
        val lucia = AmostrasDinheiro.dinheiro(
            id = PessoaId("sen-2001"),
            casa = Casa.Senado,
            cota = AmostrasDinheiro.cota().copy(notasTotal = 176),
            patrimonio = AmostrasDinheiro.patrimonio(listOf(DeclaracaoBens(2026, Dinheiro(98_000_000))), null),
        )
        val senadora = Amostras.pessoa(id = PessoaId("sen-2001"), nome = "Lúcia Farias").copy(cargo = Cargo.Senadora)
        setContent(conteudo.copy(dinheiro = lucia), perfil.copy(pessoa = senadora))

        no(DinheiroTags.VER_NOTAS, "Ver as 176 notas no Senado. Abre fora do app")
        no(DinheiroTags.patrimonio(2026), "980 mil reais, declarado ao TSE na eleição de 2026")
        rule.onNodeWithTag(DinheiroTags.patrimonio(2022)).assertDoesNotExist()
        rule.onNodeWithTag(DinheiroTags.PATRIMONIO_NOTA)
            .assert(hasText("Quem declara é a própria candidata; o TSE publica, mas não confere os valores."))
        assertTrue(rule.noDeAcessibilidade(DinheiroTags.COMO_LER).contentDescription.toString().contains("todos os senadores"))
    }

    @Test
    fun `deputado - baixa e quem declara no masculino`() {
        val carlos = Amostras.pessoa(id = PessoaId("cam-1002"), nome = "Carlos Menezes").copy(cargo = Cargo.DeputadoFederal)
        setContent(
            conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(patrimonio = AmostrasDinheiro.patrimonio(variacaoPct = -4))),
            perfil.copy(pessoa = carlos),
        )

        rule.onNodeWithTag(DinheiroTags.PATRIMONIO_NOTA)
            .assert(hasText("Baixa de 4%. Quem declara é o próprio candidato; o TSE publica, mas não confere os valores."))
    }

    // --- Estados ---

    @Test
    fun `carregando e um elemento so e os chips continuam usaveis`() {
        setContent(State())

        assertTrue("Dinheiro" in titulos())
        rule.onNodeWithTag(DinheiroTags.CARREGANDO).assert(hasContentDescription("Carregando dinheiro"))
        rule.onNodeWithTag(DinheiroTags.COTA_TITULO).assertDoesNotExist()
        rule.onNodeWithTag(PerfilTags.secao(Secao.Posts)).assertIsNotSelected()
    }

    @Test
    fun `erro sem cache tem a mensagem e Tentar de novo`() {
        setContent(State(status = StatusDinheiro.Erro(AppError.ServidorIndisponivel)))

        rule.onNodeWithTag(DinheiroTags.ERRO).assert(hasText("Não foi possível carregar os dados de dinheiro."))
        no(DinheiroTags.ERRO_TENTAR, "Tentar de novo")
        rule.onNodeWithTag(DinheiroTags.ERRO_TENTAR).performClick()
        assertEquals(listOf<Action>(Action.TocouTentarDeNovo), acoes)
    }

    @Test
    fun `vazio mostra a frase e as fontes, sem os cards`() {
        setContent(State(StatusDinheiro.Vazio, AmostrasDinheiro.vazio()))

        rule.onNodeWithTag(DinheiroTags.VAZIO).assert(hasText("Ainda não há dados de dinheiro desta pessoa em 2027."))
        rule.onNodeWithTag(DinheiroTags.FONTES).assertExists()
        listOf(DinheiroTags.COTA_TITULO, DinheiroTags.EMENDAS_TITULO, DinheiroTags.PATRIMONIO_TITULO, DinheiroTags.COMO_LER)
            .forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
        assertEquals(listOf("Ana Ribeiro", "Resumo do mandato em 2027", "Dinheiro"), titulos())
    }

    @Test
    fun `blocos vazios - cota sem meses some com categorias e fornecedores, emendas e patrimonio com frase`() {
        val d = AmostrasDinheiro.dinheiro(
            cota = AmostrasDinheiro.cota(meses = emptyList()),
            emendas = AmostrasDinheiro.emendas(empenhadas = 0),
            patrimonio = AmostrasDinheiro.patrimonio(emptyList(), null),
        ).copy(patrimonio = AmostrasDinheiro.patrimonio())
        setContent(State(StatusDinheiro.Conteudo, d))

        rule.onNodeWithTag(DinheiroTags.COTA_VAZIO).assert(hasText("Nenhum gasto da cota registrado em 2027 até agora."))
        rule.onNodeWithTag(DinheiroTags.CATEGORIAS_TITULO).assertDoesNotExist()
        rule.onNodeWithTag(DinheiroTags.FORNECEDORES_TITULO).assertDoesNotExist()
        rule.onNodeWithTag(DinheiroTags.EMENDAS_VAZIO).assert(hasText("Nenhuma emenda empenhada em 2027."))
        assertEquals(
            listOf("Ana Ribeiro", "Resumo do mandato em 2027", "Dinheiro", "Cota parlamentar em 2027", "Emendas", "Patrimônio declarado"),
            titulos(),
        )
    }

    @Test
    fun `patrimonio sem declaracoes tem a frase propria`() {
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(patrimonio = AmostrasDinheiro.patrimonio(emptyList(), null))))
        rule.onNodeWithTag(DinheiroTags.PATRIMONIO_VAZIO).assert(hasText("Nenhuma declaração de bens encontrada no TSE."))
    }

    // --- Bloco ausente (D-41) e CPF do fornecedor (D-42) ---

    private val cabecalhoDaTela = listOf("Ana Ribeiro", "Resumo do mandato em 2027", "Dinheiro")

    private fun naoExistem(vararg tags: String) = tags.forEach { rule.onNodeWithTag(it).assertDoesNotExist() }

    @Test
    fun `parcial - emendas somem inteiras, com a fonte delas, e o resto fica`() {
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.parcial()))

        assertEquals(
            cabecalhoDaTela + listOf("Cota parlamentar em 2027", "Para onde foi", "Quem mais recebeu", "Patrimônio declarado"),
            titulos(),
        )
        naoExistem(DinheiroTags.EMENDAS_TITULO, DinheiroTags.EMENDAS_VAZIO, DinheiroTags.EMENDAS_EMPENHADAS, DinheiroTags.EMENDAS_PROGRESSO)
        rule.onNodeWithTag(DinheiroTags.COMO_LER).assertExists()
        no(DinheiroTags.FONTES, "Fontes: Câmara dos Deputados (cota, atualizada em 19 de novembro de 2027) e TSE (patrimônio, a cada eleição)")
    }

    @Test
    fun `cota ausente leva junto categorias, fornecedores e Como ler`() {
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(cota = null), mesSelecionado = null))

        assertEquals(cabecalhoDaTela + listOf("Emendas", "Patrimônio declarado"), titulos())
        naoExistem(DinheiroTags.COTA_VAZIO, DinheiroTags.COTA_TOTAL, DinheiroTags.VER_NOTAS, DinheiroTags.COMO_LER)
        no(DinheiroTags.FONTES, "Fontes: Portal da Transparência (emendas, semanal) e TSE (patrimônio, a cada eleição)")
    }

    @Test
    fun `patrimonio ausente some, e emendas presentes e vazias mantem a frase`() {
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.dinheiro(emendas = AmostrasDinheiro.emendas(0), patrimonio = null)))

        naoExistem(DinheiroTags.PATRIMONIO_TITULO, DinheiroTags.PATRIMONIO_VAZIO, DinheiroTags.PATRIMONIO_NOTA)
        rule.onNodeWithTag(DinheiroTags.EMENDAS_VAZIO).assert(hasText("Nenhuma emenda empenhada em 2027."))
    }

    @Test
    fun `cota presente e vazia mantem a frase e o Como ler`() {
        setContent(State(StatusDinheiro.Conteudo, AmostrasDinheiro.dinheiro(cota = AmostrasDinheiro.cota(meses = emptyList()), emendas = null)))

        rule.onNodeWithTag(DinheiroTags.COTA_VAZIO).assertExists()
        rule.onNodeWithTag(DinheiroTags.COMO_LER).assertExists()
        naoExistem(DinheiroTags.EMENDAS_TITULO)
    }

    @Test
    fun `os tres ausentes mostram so a frase de vazio`() {
        setContent(State(StatusDinheiro.Vazio, AmostrasDinheiro.dinheiro(cota = null, emendas = null, patrimonio = null)))

        assertEquals(cabecalhoDaTela, titulos())
        rule.onNodeWithTag(DinheiroTags.VAZIO).assert(hasText("Ainda não há dados de dinheiro desta pessoa em 2027."))
        naoExistem(DinheiroTags.COMO_LER, DinheiroTags.FONTES)
    }

    @Test
    fun `fornecedor com CPF continua uma parada so, tambem em fonte 200 por cento`() {
        var escala by mutableFloatStateOf(1f)
        setContent(conteudo.copy(dinheiro = AmostrasDinheiro.parcial()), escala = { escala })

        val comCpf = "Joana Teles Prado, CPF 111.222.333-00, divulgação, 9 notas, 18,2 mil reais"
        no(DinheiroTags.fornecedor("forn-cam-1001-02"), comCpf)
        no(DinheiroTags.fornecedor("forn-cam-1001-01"), "Agência Voa Mais Ltda, passagens, 31 notas, 29,7 mil reais")
        rule.onAllNodesWithText("CPF 111.222.333-00").assertCountEquals(0) // visível, mas sem parada própria

        escala = 2f
        rule.waitForIdle()
        no(DinheiroTags.fornecedor("forn-cam-1001-02"), comCpf)
    }

    @Test
    fun `aviso de cache com a data por extenso, e so um aviso por tela`() {
        setContent(conteudo.copy(doCache = true, erroRevalidacao = AppError.SemConexao, mostraAvisoCache = true))
        no(DinheiroTags.AVISO_CACHE, "Mostrando dados salvos de 19 de novembro de 2027")
    }

    @Test
    fun `com o aviso do Perfil visivel o da secao nao aparece`() {
        setContent(
            conteudo.copy(doCache = true, erroRevalidacao = AppError.SemConexao, mostraAvisoCache = true),
            perfil.copy(mostrandoDadosSalvos = true),
        )
        rule.onNodeWithTag(PerfilTags.DADOS_SALVOS).assertExists()
        rule.onNodeWithTag(DinheiroTags.AVISO_CACHE).assertDoesNotExist()
    }

    @Test
    fun `flag desligada mantem o chip Dinheiro em Em breve`() {
        setContent(perfilState = perfil.copy(mostraDinheiro = false))
        rule.onNodeWithTag(DinheiroTags.TITULO).assertDoesNotExist()
        rule.onNodeWithText("Em breve").assertExists()
    }

    // --- Fonte 200% (D-27 e a11y §13) ---

    @Test
    fun `em fonte 200 por cento o grafico vira lista de meses e o patrimonio fica em uma coluna`() {
        setContent(fontScale = 2f)

        val outubroNo = no(DinheiroTags.mes("2027-10"), "Outubro, 12,7 mil reais")
        assertTrue(outubroNo.isSelected)
        rule.onAllNodesWithText("Outubro").assertCountEquals(0) // nome visível, mas uma parada por mês
        val t2022 = rule.onNodeWithTag(DinheiroTags.patrimonio(2022)).fetchSemanticsNode().boundsInRoot
        val t2026 = rule.onNodeWithTag(DinheiroTags.patrimonio(2026)).fetchSemanticsNode().boundsInRoot
        assertTrue("tiles empilhados", t2026.top >= t2022.bottom)
        val empenhado = rule.onNodeWithTag(DinheiroTags.EMENDAS_EMPENHADAS).fetchSemanticsNode().boundsInRoot
        val pago = rule.onNodeWithTag(DinheiroTags.EMENDAS_PAGAS).fetchSemanticsNode().boundsInRoot
        assertTrue("Empenhado | Já pago empilha", pago.top >= empenhado.bottom)
    }

    // --- Foco (exceção do a11y §1) ---

    @Test
    fun `com leitor ativo o foco vai para o h2 Dinheiro quando o erro se resolve`() {
        var focar by mutableIntStateOf(0)
        setContent(leitorAtivo = true, focar = { focar })
        rule.waitForIdle()

        focar = 1
        rule.waitUntil(timeoutMillis = 3_000) {
            rule.onNodeWithTag(DinheiroTags.TITULO).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true
        }
        rule.onNodeWithTag(DinheiroTags.TITULO).assertIsFocused()
    }
}
