package dev.monitorcidadao.feature.explorar

import app.cash.turbine.test
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.core.testing.AmostrasExplorar
import dev.monitorcidadao.core.testing.FakeBancadaRepository
import dev.monitorcidadao.core.testing.FakeBuscaRepository
import dev.monitorcidadao.core.testing.FakePreferenciaDeUf
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Action
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Busca
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Efeito
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorarViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val analytics = RecordingAnalyticsSink()
    private val bancadas = FakeBancadaRepository()
    private val busca = FakeBuscaRepository()
    private val uf = FakePreferenciaDeUf()
    private val router = Router(Route.Explorar)
    private val abas = mutableListOf<Tab>()

    private fun viewModel(b: FakeBancadaRepository = bancadas, u: FakePreferenciaDeUf = uf) =
        ExplorarViewModel(b, busca, u, router, { abas += it }, analytics)

    private fun ExplorarViewModel.aberto() = apply { send(Action.Apareceu) }

    // --- Carregar bancada ---

    @Test
    fun `aparecer le a UF padrao e carrega a bancada da Camara com as 3 primeiras no card`() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertTrue(vm.state.value.carregando)
        assertTrue(bancadas.revalidacoes.isEmpty())

        vm.send(Action.Apareceu)

        val s = vm.state.value
        assertEquals(UF.PB, s.uf)
        assertEquals(Casa.Camara, s.casa)
        assertFalse(s.carregando)
        assertNull(s.erro)
        assertEquals(12, s.bancada?.total)
        assertEquals(listOf("Ana Ribeiro", "Beatriz Farias", "Carlos Menezes"), s.pessoasDoCard.map { it.pessoa.nome })
        assertEquals(listOf(Triple(UF.PB, Casa.Camara, false)), bancadas.revalidacoes)
    }

    @Test
    fun `UF salva no aparelho e a usada`() = runTest(main.dispatcher) {
        val vm = viewModel(u = FakePreferenciaDeUf(UF.PE)).aberto()
        assertEquals(UF.PE, vm.state.value.uf)
        assertEquals(UF.PE, bancadas.revalidacoes.single().first)
    }

    @Test
    fun `aparecer de novo nao recarrega`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Apareceu)
        assertEquals(1, bancadas.revalidacoes.size)
    }

    @Test
    fun `aparecer de novo com a UF apagada na aba Voce volta ao padrao e recarrega, sem anuncio nem evento`() = runTest(main.dispatcher) {
        val salva = FakePreferenciaDeUf(UF.PE)
        val vm = viewModel(u = salva).aberto()
        assertEquals(UF.PE, vm.state.value.uf)

        vm.efeitos.test {
            salva.uf = null // "Apagar dados deste aparelho"
            vm.send(Action.Apareceu)
            expectNoEvents()
        }

        assertEquals(UF.PB, vm.state.value.uf)
        assertEquals(listOf(UF.PE, UF.PB), bancadas.revalidacoes.map { it.first })
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `cache na hora e revalidando sem aviso, depois a rede`() = runTest(main.dispatcher) {
        val antiga = AmostrasExplorar.bancada(total = 11)
        val rede = CompletableDeferred<Bancada>()
        val comCache = FakeBancadaRepository(mapOf((UF.PB to Casa.Camara) to antiga)).apply { revalidarCom = { _, _ -> rede.await() } }
        val vm = viewModel(comCache).aberto()

        assertEquals(antiga, vm.state.value.bancada)
        assertTrue(vm.state.value.revalidando)
        assertFalse(vm.state.value.carregando)
        assertFalse(vm.state.value.mostrandoDadosSalvos)

        rede.complete(AmostrasExplorar.bancada())

        assertEquals(12, vm.state.value.bancada?.total)
        assertFalse(vm.state.value.revalidando)
    }

    @Test
    fun `offline com cache mostra o cache e o aviso de dados salvos, sem erro`() = runTest(main.dispatcher) {
        val antiga = AmostrasExplorar.bancada()
        val offline = FakeBancadaRepository(mapOf((UF.PB to Casa.Camara) to antiga)).apply {
            revalidarCom = { _, _ -> throw AppException(AppError.SemConexao) }
        }
        val vm = viewModel(offline).aberto()

        val s = vm.state.value
        assertEquals(antiga, s.bancada)
        assertTrue(s.mostrandoDadosSalvos)
        assertNull(s.erro)
        assertFalse(s.revalidando)
    }

    @Test
    fun `erro sem cache e tentar de novo com sucesso`() = runTest(main.dispatcher) {
        bancadas.revalidarCom = { _, _ -> throw AppException(AppError.ServidorIndisponivel) }
        val vm = viewModel().aberto()
        assertEquals(AppError.ServidorIndisponivel, vm.state.value.erro)
        assertFalse(vm.state.value.carregando)
        assertNull(vm.state.value.bancada)

        bancadas.revalidarCom = { u, c -> AmostrasExplorar.bancada(u, c) }
        vm.send(Action.TocouTentarDeNovo)

        assertNull(vm.state.value.erro)
        assertEquals(12, vm.state.value.bancada?.total)
        assertEquals(2, bancadas.revalidacoes.size)
    }

    @Test
    fun `UF sem bancada chega vazia, sem erro`() = runTest(main.dispatcher) {
        bancadas.revalidarCom = { u, c -> AmostrasExplorar.vazia(u, c) }
        val vm = viewModel(u = FakePreferenciaDeUf(UF.SP)).aberto()
        assertEquals(0, vm.state.value.bancada?.total)
        assertTrue(vm.state.value.pessoasDoCard.isEmpty())
        assertNull(vm.state.value.erro)
    }

    // --- Casa (contrato de abas) ---

    @Test
    fun `trocar casa recarrega e registra, e tocar na casa ja selecionada nao faz nada`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()

        vm.send(Action.TocouCasa(Casa.Senado))
        vm.send(Action.TocouCasa(Casa.Senado))

        assertEquals(Casa.Senado, vm.state.value.casa)
        assertEquals(3, vm.state.value.bancada?.total)
        assertEquals(listOf(Triple(UF.PB, Casa.Camara, false), Triple(UF.PB, Casa.Senado, false)), bancadas.revalidacoes)
        assertEquals(listOf(AnalyticsEvent.ExplorarCasa("senado")), analytics.events)

        vm.send(Action.TocouCasa(Casa.Camara))
        assertEquals(3, bancadas.revalidacoes.size)
        vm.send(Action.TocouCasa(Casa.Camara))
        assertEquals(3, bancadas.revalidacoes.size)
    }

    // --- UF (sheet) ---

    @Test
    fun `trocar UF salva, fecha a sheet, recarrega e anuncia uma vez`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.efeitos.test {
            vm.send(Action.TocouMudarUf)
            assertTrue(vm.state.value.escolhendoUf)

            vm.send(Action.EscolheuUf(UF.PE))

            assertEquals(Efeito.MostrandoBancadaDe(UF.PE), awaitItem())
            expectNoEvents()
        }
        val s = vm.state.value
        assertFalse(s.escolhendoUf)
        assertEquals(UF.PE, s.uf)
        assertEquals(listOf(UF.PE), uf.salvas)
        assertEquals(Triple(UF.PE, Casa.Camara, false), bancadas.revalidacoes.last())
        assertEquals(UF.PE, s.bancada?.uf)
        assertEquals(listOf(AnalyticsEvent.ExplorarMudouUf("PE")), analytics.events)
    }

    @Test
    fun `escolher a UF que ja estava so fecha a sheet`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.efeitos.test {
            vm.send(Action.TocouMudarUf)
            vm.send(Action.EscolheuUf(UF.PB))
            expectNoEvents()
        }
        assertFalse(vm.state.value.escolhendoUf)
        assertTrue(uf.salvas.isEmpty())
        assertEquals(1, bancadas.revalidacoes.size)
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `fechar a sheet sem escolher nao muda a UF`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouMudarUf)
        vm.send(Action.FechouSeletorUf)
        assertFalse(vm.state.value.escolhendoUf)
        assertEquals(UF.PB, vm.state.value.uf)
    }

    @Test
    fun `trocar UF mantem a casa escolhida`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouCasa(Casa.Senado))
        vm.send(Action.EscolheuUf(UF.PE))
        assertEquals(Triple(UF.PE, Casa.Senado, false), bancadas.revalidacoes.last())
    }

    // --- Busca ---

    @Test
    fun `busca espera 300 ms depois da ultima tecla e anuncia uma vez`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.efeitos.test {
            vm.send(Action.Digitou("a"))
            assertEquals(Busca.Inativa, vm.state.value.busca)
            vm.send(Action.Digitou("an"))
            advanceTimeBy(200)
            vm.send(Action.Digitou("ana"))
            advanceTimeBy(299)
            runCurrent()
            assertTrue(busca.termos.isEmpty(), "nada sai antes do debounce")

            advanceTimeBy(2)
            runCurrent()

            assertEquals(listOf("ana"), busca.termos)
            assertEquals(Busca.Resultados("ana", listOf(AmostrasExplorar.ana)), vm.state.value.busca)
            assertEquals(Efeito.ResultadosDaBusca(1), awaitItem())
            expectNoEvents()
        }
        assertEquals(listOf(AnalyticsEvent.ExplorarBusca(tamanhoTermo = 3, resultados = 1)), analytics.events)
        assertTrue(analytics.events.none { e -> e.params.values.any { "ana" in it } }, "o termo nunca vai para analytics")
    }

    @Test
    fun `menos de 2 caracteres nao busca e volta ao conteudo normal`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Digitou("ana"))
        advanceTimeBy(301)
        runCurrent()
        vm.send(Action.Digitou("a"))
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(Busca.Inativa, vm.state.value.busca)
        assertEquals("a", vm.state.value.termo)
        assertEquals(listOf("ana"), busca.termos)
        vm.send(Action.EnviouBusca) // teclado com 1 caractere: nada
        assertEquals(listOf("ana"), busca.termos)
    }

    @Test
    fun `mostra Buscando enquanto espera a resposta`() = runTest(main.dispatcher) {
        val resposta = CompletableDeferred<Unit>()
        busca.buscarCom = { resposta.await(); emptyList() }
        val vm = viewModel().aberto()
        vm.send(Action.Digitou("pex"))
        advanceTimeBy(301)
        runCurrent()
        assertEquals(Busca.Buscando, vm.state.value.busca)
        resposta.complete(Unit)
        assertEquals(Busca.Resultados("pex", emptyList()), vm.state.value.busca)
    }

    @Test
    fun `sem resultado guarda o termo buscado e anuncia Nenhum resultado`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.efeitos.test {
            vm.send(Action.Digitou("  fulano "))
            advanceTimeBy(301)
            runCurrent()
            assertEquals(Efeito.ResultadosDaBusca(0), awaitItem())
        }
        assertEquals(Busca.Resultados("fulano", emptyList()), vm.state.value.busca)
        assertEquals(listOf("fulano"), busca.termos)
        assertEquals(listOf(AnalyticsEvent.ExplorarBusca(6, 0)), analytics.events)
    }

    @Test
    fun `erro da busca nao anuncia resultado e tentar de novo busca o mesmo termo`() = runTest(main.dispatcher) {
        busca.buscarCom = FakeBuscaRepository.semConexao
        val vm = viewModel().aberto()
        vm.efeitos.test {
            vm.send(Action.Digitou("farias"))
            advanceTimeBy(301)
            runCurrent()
            assertEquals(Busca.Erro(AppError.SemConexao), vm.state.value.busca)
            expectNoEvents()

            busca.buscarCom = { listOf(AmostrasExplorar.beatriz, AmostrasExplorar.lucia) }
            vm.send(Action.TocouTentarDeNovoBusca)

            assertEquals(Efeito.ResultadosDaBusca(2), awaitItem())
        }
        assertEquals(listOf("farias", "farias"), busca.termos)
        assertTrue(analytics.events.none { it is AnalyticsEvent.ExplorarBusca && it.resultados != 2 })
    }

    @Test
    fun `Buscar do teclado busca na hora`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Digitou("ana"))
        vm.send(Action.EnviouBusca)
        assertEquals(listOf("ana"), busca.termos)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf("ana"), busca.termos, "o debounce pendente foi cancelado")
    }

    @Test
    fun `limpar volta ao conteudo normal e cancela a busca pendente`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Digitou("ana"))
        vm.send(Action.LimpouBusca)
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals("", vm.state.value.termo)
        assertEquals(Busca.Inativa, vm.state.value.busca)
        assertTrue(busca.termos.isEmpty())
    }

    // --- Navegação ---

    @Test
    fun `pessoa abre o Perfil na pilha da aba com a origem`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouPessoa(AmostrasExplorar.ana.id, OrigemPerfilExplorar.Bancada))
        assertEquals(Route.Perfil(AmostrasExplorar.ana.id), router.current)
        router.pop()
        vm.send(Action.TocouPessoa(AmostrasExplorar.lucia.id, OrigemPerfilExplorar.Busca))
        assertEquals(
            listOf(AnalyticsEvent.ExplorarAbriuPerfil(OrigemPerfilExplorar.Bancada), AnalyticsEvent.ExplorarAbriuPerfil(OrigemPerfilExplorar.Busca)),
            analytics.events,
        )
    }

    @Test
    fun `Ver todos empilha a Bancada da UF e casa atuais`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouCasa(Casa.Senado))
        vm.send(Action.TocouVerTodos)
        assertEquals(Route.Bancada("PB", Casa.Senado), router.current)
    }

    @Test
    fun `Entenda troca de aba sem empilhar, temas e listas abrem Em breve`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouEntenda)
        assertEquals(listOf(Tab.Entenda), abas)
        assertEquals(listOf<Route>(Route.Explorar), router.backStack.toList())

        vm.send(Action.TocouTema("Saúde"))
        assertEquals(Route.EmBreve("Saúde"), router.current)
        router.pop()
        vm.send(Action.TocouLista("Quem mais faltou em outubro"))
        assertEquals(Route.EmBreve("Quem mais faltou em outubro"), router.current)
    }
}
