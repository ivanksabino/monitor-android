package dev.monitorcidadao.feature.explorar

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.testing.FakeBancadaRepository
import dev.monitorcidadao.core.testing.FakeBuscaRepository
import dev.monitorcidadao.core.testing.FakeUfPreferidaRepository
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.UF
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Anúncios pelo helper único (a11y §10) com o ViewModel real: um anúncio por busca que chega (nunca a cada tecla) e
 * "Mostrando a bancada de …" depois de trocar a UF. O debounce do ViewModel roda no looper principal do Robolectric
 * (relógio parado): o teste o avança com [passar]; os atrasos da View correm em tempo real.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h5000dp")
class ExplorarAnunciosTest {
    @get:Rule
    val rule = createComposeRule()

    private val falas = CopyOnWriteArrayList<String>()
    private val busca = FakeBuscaRepository()

    private fun setContent() {
        val vm = ExplorarViewModel(
            FakeBancadaRepository(), busca, FakeUfPreferidaRepository(), Router(Route.Explorar), { }, RecordingAnalyticsSink(),
        )
        rule.setContent {
            MonitorTheme(darkTheme = false, reduceMotion = true, screenReaderEnabled = true, announcer = A11yAnnouncer { falas += it }) {
                ExplorarRoute(vm)
            }
        }
        rule.waitForIdle()
    }

    /** Avança o relógio do looper principal (onde o `viewModelScope` agenda o debounce). */
    private fun passar(ms: Long) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        rule.waitForIdle()
    }

    @Test
    fun `a busca que chega anuncia uma vez o numero de resultados`() {
        // O debounce tecla a tecla está no ExplorarViewModelTest (relógio virtual); aqui, a ponta até o anúncio.
        setContent()
        rule.onNodeWithTag(ExplorarTags.BUSCA).performTextInput("farias")
        passar(400)
        passar(1_000)

        assertEquals(listOf("2 resultados"), falas.toList())
        assertEquals(listOf("farias"), busca.termos)
    }

    @Test
    fun `sem resultado anuncia Nenhum resultado e 1 resultado no singular`() {
        setContent()
        rule.onNodeWithTag(ExplorarTags.BUSCA).performTextInput("fulano")
        passar(400)
        rule.onNodeWithTag(ExplorarTags.BUSCA_LIMPAR).performClick()
        rule.onNodeWithTag(ExplorarTags.BUSCA).performTextInput("ana")
        passar(400)
        assertEquals(listOf("Nenhum resultado", "1 resultado"), falas.toList())
    }

    @Test
    fun `trocar a UF anuncia a bancada nova depois que a sheet fecha`() {
        setContent()
        rule.onNodeWithTag(ExplorarTags.MUDAR_UF).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(UfSheetTags.uf(UF.PE)).performClick()
        rule.waitUntil(timeoutMillis = 4_000) { falas.isNotEmpty() }
        assertEquals(listOf("Mostrando a bancada de Pernambuco"), falas.toList())
        rule.onNodeWithTag(UfSheetTags.TITULO).assertDoesNotExist()
    }
}
