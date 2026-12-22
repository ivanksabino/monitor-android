package dev.monitorcidadao.feature.perfil.dinheiro

import app.cash.turbine.test
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.core.testing.FakeDinheiroRepository
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Action
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Efeito
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.StatusDinheiro
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class DinheiroViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val ana = Amostras.anaId
    private val analytics = RecordingAnalyticsSink()
    private val repo = FakeDinheiroRepository().apply { revalidarCom = { AmostrasDinheiro.dinheiro() } }

    private fun viewModel(r: FakeDinheiroRepository = repo) = DinheiroViewModel(ana, r, analytics)

    private fun DinheiroViewModel.aberto() = apply { send(Action.Apareceu) }

    private val outubro = AnoMes(2027, 10)
    private val marco = AnoMes(2027, 3)

    // --- Carregar ---

    @Test
    fun `nada e pedido antes de aparecer e aparecer carrega com o ultimo mes selecionado`() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertEquals(StatusDinheiro.Carregando, vm.state.value.status)
        assertTrue(repo.revalidacoes.isEmpty())

        vm.send(Action.Apareceu)

        val s = vm.state.value
        assertEquals(StatusDinheiro.Conteudo, s.status)
        assertEquals(AmostrasDinheiro.dinheiro(), s.dinheiro)
        assertFalse(s.doCache)
        assertNull(s.erroRevalidacao)
        assertFalse(s.mostraAvisoCache)
        assertEquals(outubro, s.mesSelecionado)
        assertEquals("Notas de outubro ainda podem chegar nos próximos meses.", s.mesDetalhe?.nota)
        assertEquals(listOf(ana to false), repo.revalidacoes)
    }

    @Test
    fun `aparecer de novo nao recarrega`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Apareceu)
        assertEquals(1, repo.revalidacoes.size)
    }

    @Test
    fun `cache primeiro e depois a rede, sem aviso`() = runTest(main.dispatcher) {
        val antigo = AmostrasDinheiro.dinheiro(atualizadoEm = "2027-11-18T06:00:00-03:00")
        val rede = CompletableDeferred<DinheiroDaPessoa>()
        val comCache = FakeDinheiroRepository(mapOf(ana to antigo)).apply { revalidarCom = { rede.await() } }
        val vm = viewModel(comCache).aberto()

        // Cache na hora, revalidando (sem anúncio, sem aviso).
        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
        assertEquals(antigo, vm.state.value.dinheiro)
        assertTrue(vm.state.value.doCache)
        assertFalse(vm.state.value.mostraAvisoCache)

        rede.complete(AmostrasDinheiro.dinheiro())

        assertFalse(vm.state.value.doCache)
        assertEquals(AmostrasDinheiro.dinheiro(), vm.state.value.dinheiro)
    }

    @Test
    fun `erro de revalidacao com cache mantem o conteudo e liga o aviso, sem estado de erro`() = runTest(main.dispatcher) {
        val comCache = FakeDinheiroRepository(mapOf(ana to AmostrasDinheiro.dinheiro()))
        val vm = viewModel(comCache)

        vm.efeitos.test {
            vm.send(Action.Apareceu)
            expectNoEvents()
        }

        val s = vm.state.value
        assertEquals(StatusDinheiro.Conteudo, s.status)
        assertTrue(s.doCache)
        assertEquals(AppError.SemConexao, s.erroRevalidacao)
        assertTrue(s.mostraAvisoCache)
        assertEquals(listOf(AnalyticsEvent.ErroDeRede(Tela.Perfil, "sem_conexao")), analytics.events)
    }

    @Test
    fun `vazio quando os tres blocos estao vazios`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.vazio() }
        val vm = viewModel().aberto()

        assertEquals(StatusDinheiro.Vazio, vm.state.value.status)
        assertNull(vm.state.value.mesSelecionado)
    }

    @Test
    fun `bloco vazio continua conteudo`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(cota = AmostrasDinheiro.cota(meses = emptyList())) }
        val vm = viewModel().aberto()

        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
        assertTrue(vm.state.value.dinheiro!!.cota!!.vazia)
        assertNull(vm.state.value.mesSelecionado)
    }

    // --- Bloco ausente (D-41) e CPF (D-42) ---

    @Test
    fun `sem cota a secao e conteudo, sem mes selecionado, e tocar em mes ou notas nao faz nada`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(cota = null) }
        val vm = viewModel().aberto()

        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
        assertNull(vm.state.value.mesSelecionado)
        assertNull(vm.state.value.mesDetalhe)
        vm.efeitos.test {
            vm.send(Action.TocouMes(marco))
            vm.send(Action.TocouVerNotas)
            expectNoEvents()
        }
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `tres ausentes ou mistura de ausentes e vazios e o estado Vazio`() = runTest(main.dispatcher) {
        val semDado = AmostrasDinheiro.vazio()
        listOf(
            semDado.copy(cota = null, emendas = null, patrimonio = null),
            semDado.copy(cota = null),
            semDado.copy(emendas = null, patrimonio = null),
        ).forEach { d ->
            repo.revalidarCom = { d }
            assertEquals(StatusDinheiro.Vazio, viewModel().aberto().state.value.status)
        }
    }

    @Test
    fun `cota que some na revalidacao limpa o mes escolhido`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(cota = null) }

        vm.send(Action.PuxouParaAtualizar)

        assertNull(vm.state.value.mesSelecionado)
        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
    }

    @Test
    fun `nenhum evento de analytics leva o CPF do fornecedor`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.parcial() }
        val vm = viewModel().aberto()
        vm.send(Action.TocouMes(marco))
        vm.send(Action.TocouVerNotas)
        repo.revalidarCom = { throw AppException(AppError.SemConexao) }
        vm.send(Action.PuxouParaAtualizar)

        assertEquals(3, analytics.events.size)
        analytics.events.forEach { evento ->
            assertFalse(AmostrasDinheiro.CPF in "$evento ${evento.name} ${evento.params}")
        }
    }

    // --- Erro e Tentar de novo ---

    @Test
    fun `erro sem cache anuncia, tentar de novo que falha anuncia de novo e o sucesso sai do erro`() = runTest(main.dispatcher) {
        repo.revalidarCom = { throw AppException(AppError.ServidorIndisponivel) }
        val vm = viewModel()

        vm.efeitos.test {
            vm.send(Action.Apareceu)
            assertEquals(StatusDinheiro.Erro(AppError.ServidorIndisponivel), vm.state.value.status)
            assertEquals(Efeito.FalhouAoCarregar, awaitItem())

            // Falhou de novo: o botão continua (status segue em erro) e anuncia de novo.
            vm.send(Action.TocouTentarDeNovo)
            assertEquals(StatusDinheiro.Erro(AppError.ServidorIndisponivel), vm.state.value.status)
            assertEquals(Efeito.FalhouAoCarregar, awaitItem())

            repo.revalidarCom = { AmostrasDinheiro.dinheiro(id = PessoaId("cam-1002")) }
            vm.send(Action.TocouTentarDeNovo)
            assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
            assertEquals(Efeito.SaiuDoErro, awaitItem())
            expectNoEvents()
        }
        assertEquals(3, repo.revalidacoes.size)
        assertEquals(2, analytics.events.count { it == AnalyticsEvent.ErroDeRede(Tela.Perfil, "servidor_indisponivel") })
    }

    @Test
    fun `enquanto tenta de novo o erro continua na tela`() = runTest(main.dispatcher) {
        repo.revalidarCom = { throw AppException(AppError.SemConexao) }
        val vm = viewModel().aberto()
        val rede = CompletableDeferred<DinheiroDaPessoa>()
        repo.revalidarCom = { rede.await() }

        vm.send(Action.TocouTentarDeNovo)

        assertEquals(StatusDinheiro.Erro(AppError.SemConexao), vm.state.value.status)
        assertTrue(vm.state.value.atualizando)
        rede.complete(AmostrasDinheiro.dinheiro())
        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
        assertFalse(vm.state.value.atualizando)
    }

    // --- Meses ---

    @Test
    fun `tocar num mes troca, registra e anuncia uma vez, e tocar de novo nao faz nada`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()

        vm.efeitos.test {
            vm.send(Action.TocouMes(marco))
            assertEquals(marco, vm.state.value.mesSelecionado)
            val efeito = awaitItem() as Efeito.TrocouMes
            assertEquals("Divulgação", efeito.mes.maiorItem)
            assertEquals("Maior gasto do ano: impressão de informativo do mandato.", efeito.mes.nota)

            vm.send(Action.TocouMes(marco))
            vm.send(Action.TocouMes(AnoMes(2027, 12))) // fora da lista
            expectNoEvents()
        }
        assertEquals(marco, vm.state.value.mesSelecionado)
        assertEquals(listOf(AnalyticsEvent.SelecionouMesCota("cam-1001", "2027-03")), analytics.events)
    }

    @Test
    fun `refresh mantem o mes escolhido se ele ainda existe`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouMes(marco))

        vm.send(Action.PuxouParaAtualizar)

        assertEquals(marco, vm.state.value.mesSelecionado)
        assertEquals(listOf(ana to false, ana to true), repo.revalidacoes)
    }

    @Test
    fun `refresh sem o mes escolhido recai no ultimo`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouMes(AnoMes(2027, 9)))
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(cota = AmostrasDinheiro.cota(meses = AmostrasDinheiro.meses(ate = 6))) }

        vm.send(Action.PuxouParaAtualizar)

        assertEquals(AnoMes(2027, 6), vm.state.value.mesSelecionado)
    }

    @Test
    fun `refresh offline com conteudo liga o aviso`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        repo.revalidarCom = { throw AppException(AppError.SemConexao) }

        vm.send(Action.PuxouParaAtualizar)

        assertEquals(StatusDinheiro.Conteudo, vm.state.value.status)
        assertEquals(AppError.SemConexao, vm.state.value.erroRevalidacao)
        // O conteúdo veio da rede nesta sessão: não é "dados salvos" (o aviso é só para o que veio do aparelho).
        assertFalse(vm.state.value.mostraAvisoCache)
    }

    // --- Link externo ---

    @Test
    fun `ver notas abre o navegador e registra o destino`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()

        vm.efeitos.test {
            vm.send(Action.TocouVerNotas)
            assertEquals(Efeito.AbrirNoNavegador("https://www.camara.leg.br"), awaitItem())
        }
        assertEquals(listOf(AnalyticsEvent.AbriuLinkExterno("cam-1001", "notas_cota")), analytics.events)
    }

    @Test
    fun `sem url de notas o toque nao faz nada`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(cota = AmostrasDinheiro.cota(notasUrl = null)) }
        val vm = viewModel().aberto()

        vm.efeitos.test {
            vm.send(Action.TocouVerNotas)
            expectNoEvents()
        }
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `casa do senado chega no estado para os textos`() = runTest(main.dispatcher) {
        repo.revalidarCom = { AmostrasDinheiro.dinheiro(id = PessoaId("sen-2001"), casa = Casa.Senado) }
        val vm = viewModel().aberto()
        assertEquals(Casa.Senado, vm.state.value.dinheiro?.casa)
    }
}
