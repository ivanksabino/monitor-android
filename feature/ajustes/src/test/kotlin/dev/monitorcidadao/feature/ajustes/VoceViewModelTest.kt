package dev.monitorcidadao.feature.ajustes

import app.cash.turbine.test
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.FakeDadosDoAparelho
import dev.monitorcidadao.core.testing.FakePreferenciasRepository
import dev.monitorcidadao.core.testing.FakeSeguindoRepository
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Action
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Efeito
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** 05-voce.md § Critério de pronto: preferências, tema, apagar, contagem de seguidos e navegação. */
@OptIn(ExperimentalCoroutinesApi::class)
class VoceViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val analytics = RecordingAnalyticsSink()
    private val prefs = FakePreferenciasRepository()
    private val dados = FakeDadosDoAparelho(aoApagar = { prefs.voltarAoPadrao() })
    private val seguindo = FakeSeguindoRepository()
    private val router = Router(Route.Voce)
    private val abas = mutableListOf<Tab>()
    private val versao = VersaoDoApp("0.1.0", 1)

    private fun viewModel() = VoceViewModel(prefs, dados, seguindo, router, { abas += it }, analytics, versao)

    private suspend fun seguir(vararg ids: String) = ids.forEach { seguindo.marcar(Amostras.resumo(PessoaId(it), "Pessoa $it"), true) }

    // --- Preferências ---

    @Test
    fun `padroes de fabrica - votos e gastos ligados, resumo e modo dados desligados, tema automatico, versao real`() = runTest(main.dispatcher) {
        val s = viewModel().state.value
        assertEquals(PreferenciasDoAparelho(), s.preferencias)
        assertTrue(s.preferencias.notificacao(Notificacao.Votos))
        assertTrue(s.preferencias.notificacao(Notificacao.Gastos))
        assertFalse(s.preferencias.notificacao(Notificacao.Resumo))
        assertFalse(s.preferencias.modoDados)
        assertEquals(Tema.Auto, s.preferencias.tema)
        assertEquals(versao, s.versao)
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `abre com o que esta salvo e acompanha mudancas`() = runTest(main.dispatcher) {
        prefs.salvarTema(Tema.Escuro)
        val vm = viewModel()
        assertEquals(Tema.Escuro, vm.state.value.preferencias.tema)
        prefs.salvarModoDados(true)
        assertTrue(vm.state.value.preferencias.modoDados)
    }

    @Test
    fun `alternar cada aviso salva e registra voce_notificacao`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.AlternouNotificacao(Notificacao.Votos, false))
        vm.send(Action.AlternouNotificacao(Notificacao.Gastos, false))
        vm.send(Action.AlternouNotificacao(Notificacao.Resumo, true))

        val salvas = prefs.preferencias.value
        assertFalse(salvas.notificacao(Notificacao.Votos))
        assertFalse(salvas.notificacao(Notificacao.Gastos))
        assertTrue(salvas.notificacao(Notificacao.Resumo))
        assertEquals(salvas, vm.state.value.preferencias)
        assertEquals(
            listOf(
                AnalyticsEvent.VoceNotificacao("votos", false),
                AnalyticsEvent.VoceNotificacao("gastos", false),
                AnalyticsEvent.VoceNotificacao("resumo", true),
            ),
            analytics.events,
        )
    }

    @Test
    fun `alternar para o valor atual nao salva nem registra`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.AlternouNotificacao(Notificacao.Votos, true))
        vm.send(Action.AlternouModoDados(false))
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `modo dados salva e registra voce_modo_dados`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.AlternouModoDados(true))
        assertTrue(prefs.preferencias.value.modoDados)
        assertTrue(vm.state.value.preferencias.modoDados)
        vm.send(Action.AlternouModoDados(false))
        assertEquals(listOf(AnalyticsEvent.VoceModoDados(true), AnalyticsEvent.VoceModoDados(false)), analytics.events)
    }

    @Test
    fun `disco com erro - o interruptor volta ao que esta salvo`() = runTest(main.dispatcher) {
        prefs.falharAoSalvar = true
        val vm = viewModel()
        vm.send(Action.AlternouNotificacao(Notificacao.Resumo, true))
        assertFalse(vm.state.value.preferencias.notificacao(Notificacao.Resumo))
        vm.send(Action.AlternouModoDados(true))
        assertFalse(vm.state.value.preferencias.modoDados)
    }

    // --- Tema ---

    @Test
    fun `tema - abrir o seletor, escolher salva, registra, fecha e o botao mostra o valor novo`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.TocouTema)
        assertTrue(vm.state.value.escolhendoTema)

        vm.send(Action.EscolheuTema(Tema.Escuro))

        assertFalse(vm.state.value.escolhendoTema)
        assertEquals(Tema.Escuro, vm.state.value.preferencias.tema)
        assertEquals(Tema.Escuro, prefs.preferencias.value.tema)
        assertEquals(listOf(AnalyticsEvent.VoceTema("escuro")), analytics.events)
    }

    @Test
    fun `tema - escolher o atual ou fechar so fecha`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.TocouTema)
        vm.send(Action.EscolheuTema(Tema.Auto))
        assertFalse(vm.state.value.escolhendoTema)
        vm.send(Action.TocouTema)
        vm.send(Action.FechouSeletorTema)
        assertFalse(vm.state.value.escolhendoTema)
        assertEquals(Tema.Auto, prefs.preferencias.value.tema)
        assertTrue(analytics.events.isEmpty())
    }

    // --- Apagar dados ---

    @Test
    fun `apagar - confirmar limpa, volta tudo ao padrao, mantem seguindo, registra e anuncia`() = runTest(main.dispatcher) {
        seguir("cam-1001", "cam-1002")
        prefs.salvarTema(Tema.Escuro)
        prefs.salvarModoDados(true)
        prefs.salvarNotificacao(Notificacao.Votos, false)
        val vm = viewModel()
        vm.send(Action.Apareceu)

        vm.efeitos.test {
            vm.send(Action.TocouApagar)
            assertTrue(vm.state.value.confirmandoApagar)
            vm.send(Action.ConfirmouApagar)
            assertEquals(Efeito.DadosApagados, awaitItem())
        }

        val s = vm.state.value
        assertFalse(s.confirmandoApagar)
        assertFalse(s.apagando)
        assertEquals(PreferenciasDoAparelho(), s.preferencias)
        assertEquals(1, dados.vezes)
        assertEquals(2, s.seguindo)
        assertEquals(listOf(AnalyticsEvent.VoceApagouDados), analytics.events)
    }

    @Test
    fun `apagar - cancelar nao muda nada`() = runTest(main.dispatcher) {
        prefs.salvarTema(Tema.Claro)
        val vm = viewModel()
        vm.send(Action.TocouApagar)
        vm.send(Action.CancelouApagar)
        assertFalse(vm.state.value.confirmandoApagar)
        assertEquals(0, dados.vezes)
        assertEquals(Tema.Claro, vm.state.value.preferencias.tema)
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `apagar - falha anuncia e nao registra`() = runTest(main.dispatcher) {
        dados.aoApagar = { error("disco") }
        val vm = viewModel()
        vm.efeitos.test {
            vm.send(Action.TocouApagar)
            vm.send(Action.ConfirmouApagar)
            assertEquals(Efeito.FalhaAoApagar, awaitItem())
        }
        assertFalse(vm.state.value.apagando)
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `apagar - toque duplo no confirmar apaga uma vez so`() = runTest(main.dispatcher) {
        val segura = CompletableDeferred<Unit>()
        dados.aoApagar = { segura.await() }
        val vm = viewModel()
        vm.send(Action.TocouApagar)
        vm.send(Action.ConfirmouApagar)
        vm.send(Action.ConfirmouApagar)
        vm.send(Action.TocouApagar)
        assertTrue(vm.state.value.apagando)
        assertFalse(vm.state.value.confirmandoApagar)
        segura.complete(Unit)
        assertEquals(1, dados.vezes)
        assertFalse(vm.state.value.apagando)
    }

    // --- Pessoas que você segue ---

    @Test
    fun `contagem de quem voce segue vem da lista local e acompanha`() = runTest(main.dispatcher) {
        seguir("cam-1001", "cam-1002", "cam-1003")
        val vm = viewModel()
        assertNull(vm.state.value.seguindo)
        vm.send(Action.Apareceu)
        assertEquals(3, vm.state.value.seguindo)
        seguindo.definirSeguindo(PessoaId("cam-1003"), false)
        assertEquals(2, vm.state.value.seguindo)
    }

    @Test
    fun `lista vazia com a importacao feita mostra 0`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.Apareceu)
        assertEquals(0, vm.state.value.seguindo)
    }

    @Test
    fun `sem dado a linha some - carregando ou erro sem nada no aparelho`() = runTest(main.dispatcher) {
        val importacao = CompletableDeferred<Unit>()
        seguindo.importarCom = { importacao.await() }
        val vm = viewModel()
        vm.send(Action.Apareceu)
        assertNull(vm.state.value.seguindo, "carregando")
        importacao.completeExceptionally(AppException(AppError.SemConexao))
        assertNull(vm.state.value.seguindo, "erro sem cache")
    }

    @Test
    fun `erro na importacao com gente no aparelho ainda mostra a contagem`() = runTest(main.dispatcher) {
        seguir("cam-1001")
        seguindo.importarCom = { throw AppException(AppError.SemConexao) }
        val vm = viewModel()
        vm.send(Action.Apareceu)
        assertEquals(1, vm.state.value.seguindo)
    }

    @Test
    fun `aparecer de novo nao importa de novo`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.Apareceu)
        vm.send(Action.Apareceu)
        assertEquals(1, seguindo.importacoes)
    }

    // --- Navegação ---

    @Test
    fun `pessoas que voce segue seleciona a aba Inicio sem empilhar e registra voce_foi_inicio`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.TocouSeguindo)
        assertEquals(listOf(Tab.Inicio), abas)
        assertEquals(listOf(Route.Voce), router.backStack.toList())
        assertEquals(listOf(AnalyticsEvent.VoceFoiInicio), analytics.events)
    }

    @Test
    fun `Sobre empilha a pagina de leitura na pilha da aba Voce e registra voce_leitura`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.TocouLeitura(VoceViewModel.LEITURA_FONTES))
        assertEquals(listOf(Route.Voce, Route.Leitura("fontes-e-metodologia")), router.backStack.toList())
        router.pop()
        vm.send(Action.TocouLeitura(VoceViewModel.LEITURA_IA))
        assertEquals(listOf(Route.Voce, Route.Leitura("como-usamos-ia")), router.backStack.toList())
        assertEquals(
            listOf(AnalyticsEvent.VoceLeitura("fontes-e-metodologia"), AnalyticsEvent.VoceLeitura("como-usamos-ia")),
            analytics.events,
        )
    }
}
