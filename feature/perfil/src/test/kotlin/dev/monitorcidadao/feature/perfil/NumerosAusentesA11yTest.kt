package dev.monitorcidadao.feature.perfil

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.NumerosMandato
import dev.monitorcidadao.domain.Patrimonio
import dev.monitorcidadao.domain.Pessoa
import dev.monitorcidadao.domain.ResumoMandato
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Segmento
import dev.monitorcidadao.feature.perfil.PerfilViewModel.State
import dev.monitorcidadao.feature.perfil.a11y.noDeAcessibilidade
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-39: número que o servidor ainda não tem some da tela e da árvore; zero continua sendo zero. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp")
class NumerosAusentesA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val ana = Amostras.pessoa()
    private val aviso = "Ainda não temos estes números."

    private fun abrir(pessoa: Pessoa, segmento: Segmento) = rule.setContent {
        MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            PerfilScreen(state = State(pessoa = pessoa, segmento = segmento), send = {})
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    /** Tudo o que o leitor fala, na ordem, entre o segmentado e os chips de seção. */
    private fun paradasDoSegmento(): List<String> {
        val nos = mutableListOf<SemanticsNode>()
        fun visitar(n: SemanticsNode) {
            nos += n
            n.children.forEach(::visitar)
        }
        visitar(rule.onNodeWithTag(PerfilTags.LISTA).fetchSemanticsNode())
        fun indice(tag: String) = nos.indexOfFirst { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
        return nos.subList(indice(PerfilTags.SEGMENTO_NUMEROS) + 1, indice(PerfilTags.secao(PerfilViewModel.Secao.Posts)))
            .mapNotNull { it.falado() }
    }

    private fun titulos() = rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() }

    @Test
    fun `chip do numero do mandato some da fala do grupo`() {
        abrir(ana.copy(mandato = ana.mandato.copy(numero = null)), Segmento.Resumo)
        rule.onNodeWithContentDescription("Em exercício, Mandato 2027–2031").assertExists()
    }

    @Test
    fun `Resumo so com o ano mostra uma parada com o aviso e mantem o segmentado`() {
        abrir(ana.copy(resumo = ResumoMandato(ano = 2027)), Segmento.Resumo)

        assertEquals(listOf(aviso), paradasDoSegmento())
        assertEquals("sem h2 do segmento", listOf("Ana Ribeiro", "Posts"), titulos())
        val no = rule.noDeAcessibilidade(PerfilTags.NUMEROS_INDISPONIVEIS)
        assertEquals(aviso, no.text?.toString())
        assertEquals("sem anúncio", 0, no.liveRegion)
        rule.onNodeWithTag(PerfilTags.SEGMENTO_RESUMO).assertExists()
        rule.onNodeWithTag(PerfilTags.SEGMENTO_NUMEROS).assertExists()
    }

    @Test
    fun `Em numeros so com fontes mostra uma parada com o aviso`() {
        abrir(ana.copy(numeros = NumerosMandato(fontes = listOf("TSE"))), Segmento.EmNumeros)

        assertEquals(listOf(aviso), paradasDoSegmento())
        rule.onNodeWithTag(PerfilTags.NUMEROS_INDISPONIVEIS).assertExists()
        rule.onNodeWithTag(PerfilTags.PRESENCA).assertDoesNotExist()
        rule.onNodeWithTag(PerfilTags.SEGMENTO_RESUMO).assertExists()
    }

    @Test
    fun `um segmento sem numeros nao afeta o outro`() {
        abrir(ana.copy(resumo = ResumoMandato()), Segmento.EmNumeros)
        rule.onNodeWithTag(PerfilTags.NUMEROS_INDISPONIVEIS).assertDoesNotExist()
        rule.onNodeWithTag(PerfilTags.PRESENCA).assertExists()
        // O ano da cota vem do resumo: sem ele a linha continua, sem o ano.
        rule.onNodeWithContentDescription("Cota parlamentar: 112 mil reais").assertExists()
    }

    @Test
    fun `Resumo com parte dos numeros mostra so os cards que existem, com o zero`() {
        abrir(ana.copy(resumo = ResumoMandato(ano = 2027, presencaPct = 0, projetosApresentados = 0)), Segmento.Resumo)

        assertEquals(
            listOf("Resumo do mandato em 2027", "0% de presença", "0 projetos apresentados"),
            paradasDoSegmento(),
        )
        rule.onNodeWithTag(PerfilTags.stat("cota")).assertDoesNotExist()
        rule.onNodeWithTag(PerfilTags.stat("emendas")).assertDoesNotExist()
    }

    @Test
    fun `cota sem o ano fala sem o ano`() {
        abrir(ana.copy(resumo = ResumoMandato(cota = Dinheiro(11_234_018))), Segmento.Resumo)
        rule.onNodeWithTag(PerfilTags.stat("cota")).assert(hasContentDescription("112 mil reais da cota"))
        assertEquals(listOf("Resumo do mandato", "112 mil reais da cota"), paradasDoSegmento())
    }

    @Test
    fun `emendas pagas de empenhadas numa linha so`() {
        abrir(
            ana.copy(numeros = NumerosMandato(emendasPagas = Dinheiro(310_000_000), emendasEmpenhadas = Dinheiro(840_000_000))),
            Segmento.EmNumeros,
        )
        assertEquals(
            listOf("Números do mandato", "Emendas pagas: 3,1 milhões de reais de 8,4 milhões de reais empenhados"),
            paradasDoSegmento(),
        )
    }

    @Test
    fun `Em numeros com parte das linhas nao deixa parada vazia`() {
        abrir(
            ana.copy(
                numeros = NumerosMandato(
                    emendasPagas = Dinheiro(310_000_000),
                    patrimonioTse = Patrimonio(2026, Dinheiro(124_000_000)),
                    votouComPartidoPct = 0,
                ),
            ),
            Segmento.EmNumeros,
        )

        assertEquals(
            listOf(
                "Números do mandato",
                "Emendas pagas: 3,1 milhões de reais",
                "Patrimônio declarado ao TSE em 2026: 1,2 milhão de reais",
                "Votou com o partido em 0% das votações",
            ),
            paradasDoSegmento(),
        )
        rule.onNodeWithTag(PerfilTags.PRESENCA).assertDoesNotExist()
    }

    @Test
    fun `Em numeros so com a presenca mostra a grade e as fontes`() {
        abrir(
            ana.copy(numeros = NumerosMandato(presencaUltimas = ana.numeros.presencaUltimas, fontes = listOf("TSE"))),
            Segmento.EmNumeros,
        )
        assertEquals(
            listOf(
                "Números do mandato",
                "Presente em 18 dos últimos 20 dias com sessão; ausente no 6º e no 15º",
                "Fontes: TSE",
            ),
            paradasDoSegmento(),
        )
    }

    /** D-46: o overline é decorativo (fora da árvore), então o texto é conferido no recurso. */
    @Test
    fun `titulo visual da presenca fala em dias com sessao`() {
        val recursos = RuntimeEnvironment.getApplication().resources
        fun titulo(dias: Int) = recursos
            .getQuantityString(R.plurals.perfil_numeros_presenca_overline, dias, dias)
            .uppercase(Locale.forLanguageTag("pt-BR"))

        assertEquals("PRESENÇA · ÚLTIMOS 20 DIAS COM SESSÃO", titulo(20))
        assertEquals("PRESENÇA · ÚLTIMO DIA COM SESSÃO", titulo(1))
    }

    @Test
    fun `Em numeros com um dia so fala o ultimo dia com sessao`() {
        abrir(ana.copy(numeros = NumerosMandato(presencaUltimas = listOf(false))), Segmento.EmNumeros)
        assertEquals(listOf("Números do mandato", "Ausente no último dia com sessão"), paradasDoSegmento())
    }
}
