package dev.monitorcidadao.feature.perfil.dinheiro

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.featureflags.LocalFeatureFlags
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.core.testing.AmostrasPosts
import dev.monitorcidadao.core.testing.FakeDinheiroRepository
import dev.monitorcidadao.core.testing.FakePaginator
import dev.monitorcidadao.core.testing.FakePessoaRepository
import dev.monitorcidadao.core.testing.FakeSeguindoRepository
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Post
import dev.monitorcidadao.domain.usecase.ObterPerfil
import dev.monitorcidadao.domain.usecase.SeguirPessoa
import dev.monitorcidadao.feature.perfil.PerfilRoute
import dev.monitorcidadao.feature.perfil.PerfilViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * PerfilRoute com os ViewModels reais e repositórios falsos: o deep link abre já em Dinheiro, o filho carrega
 * sozinho e os efeitos chegam à tela (anúncio da troca de mês e do erro, navegador para as notas).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class DinheiroEfeitosTest {
    @get:Rule
    val rule = createComposeRule()

    private val anuncios = mutableListOf<String>()
    private val abertos = mutableListOf<String>()
    private val dinheiros = FakeDinheiroRepository().apply { revalidarCom = { AmostrasDinheiro.dinheiro() } }

    private fun abrirPerfilEmDinheiro() {
        val pessoas = FakePessoaRepository().apply { revalidarCom = { Amostras.pessoa() } }
        val seguindo = FakeSeguindoRepository()
        val analytics = RecordingAnalyticsSink()
        val vm = PerfilViewModel(
            id = Amostras.anaId,
            obterPerfil = ObterPerfil(pessoas),
            seguir = SeguirPessoa(seguindo),
            seguindo = seguindo,
            router = Router(Route.Inicio),
            paginator = FakePaginator(AmostrasPosts.paginas(quantas = 1, porPagina = 1), idOf = Post::id),
            analytics = analytics,
            featureFlags = LocalFeatureFlags(),
            secaoInicial = PerfilSecao.Dinheiro,
            makeDinheiro = { id -> DinheiroViewModel(id, dinheiros, analytics) },
        )
        val uri = object : UriHandler {
            override fun openUri(uri: String) {
                abertos += uri
            }
        }
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer { anuncios += it }) {
                CompositionLocalProvider(LocalUriHandler provides uri) { PerfilRoute(vm, sheetAberta = null) }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `deep link carrega a secao e a troca de mes anuncia so o resto do detalhe`() {
        abrirPerfilEmDinheiro()

        rule.onNodeWithTag(DinheiroTags.mes("2027-10")).assertIsSelected()
        assertEquals("sem anúncio na primeira renderização", emptyList<String>(), anuncios)

        rule.onNodeWithTag(DinheiroTags.mes("2027-03")).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(DinheiroTags.mes("2027-03")).assertIsSelected()
        assertEquals(listOf("Maior item: Divulgação. Maior gasto do ano: impressão de informativo do mandato."), anuncios)
    }

    @Test
    fun `ver notas abre o navegador com a url do servidor`() {
        abrirPerfilEmDinheiro()

        rule.onNodeWithTag(DinheiroTags.VER_NOTAS).performClick()
        rule.waitForIdle()

        assertEquals(listOf("https://www.camara.leg.br"), abertos)
    }

    @Test
    fun `erro na primeira carga e anunciado e Tentar de novo recupera`() {
        dinheiros.revalidarCom = { throw AppException(AppError.ServidorIndisponivel) }
        abrirPerfilEmDinheiro()

        rule.onNodeWithTag(DinheiroTags.ERRO_TENTAR).assertExists()
        assertEquals(listOf("Não foi possível carregar os dados de dinheiro."), anuncios)

        dinheiros.revalidarCom = { AmostrasDinheiro.dinheiro() }
        rule.onNodeWithTag(DinheiroTags.ERRO_TENTAR).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(DinheiroTags.ERRO_TENTAR).assertDoesNotExist()
        rule.onNodeWithTag(DinheiroTags.COTA_TOTAL).assertExists()
    }
}
