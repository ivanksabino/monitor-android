package dev.monitorcidadao.feature.participe

import app.cash.turbine.test
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Action
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Destino
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Efeito
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** 06-participe.md § Critério de pronto: efeito de abrir cada URL + `abriu_link_externo(destino)`. */
@OptIn(ExperimentalCoroutinesApi::class)
class ParticipeViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val analytics = RecordingAnalyticsSink()

    @Test
    fun `cada link abre a URL oficial no navegador e registra o destino`() = runTest(main.dispatcher) {
        val vm = ParticipeViewModel(analytics)
        vm.efeitos.test {
            vm.send(Action.TocouLink(Destino.CamaraEnquete))
            assertEquals(Efeito.AbrirNoNavegador("https://www.camara.leg.br/"), awaitItem())
            vm.send(Action.TocouLink(Destino.SenadoECidadania))
            assertEquals(Efeito.AbrirNoNavegador("https://www12.senado.leg.br/ecidadania"), awaitItem())
        }
        assertEquals(
            listOf(
                AnalyticsEvent.AbriuLinkExterno(pessoaId = null, destino = "camara_enquete"),
                AnalyticsEvent.AbriuLinkExterno(pessoaId = null, destino = "senado_ecidadania"),
            ),
            analytics.events,
        )
    }

    @Test
    fun `destinos com as chaves do contrato e URLs https`() {
        assertEquals(listOf("camara_enquete", "senado_ecidadania"), Destino.entries.map { it.chave })
        Destino.entries.forEach { assert(it.url.startsWith("https://")) }
    }
}
