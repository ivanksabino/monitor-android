package dev.monitorcidadao.feature.entenda.leitura

import app.cash.turbine.test
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.testing.AmostrasEntenda
import dev.monitorcidadao.core.testing.FakeEntendaRepository
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.Action
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.Efeito
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class LeituraViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val repo = FakeEntendaRepository()
    private val router = Router(Route.Entenda).apply { push(Route.Leitura("quem-resolve")) }

    private fun viewModel(r: FakeEntendaRepository = repo) = LeituraViewModel("quem-resolve", r, router)

    @Test
    fun `aparecer carrega a leitura uma vez`() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertTrue(vm.state.value.carregando)
        vm.send(Action.Apareceu)
        vm.send(Action.Apareceu)
        assertEquals("Quem resolve? Do buraco na rua ao INSS", vm.state.value.leitura?.titulo)
        assertFalse(vm.state.value.carregando)
        assertEquals(listOf("quem-resolve"), repo.leiturasPedidas)
    }

    @Test
    fun `leitura que nao existe vira erro e tentar de novo busca outra vez`() = runTest(main.dispatcher) {
        repo.revalidarLeituraCom = { throw AppException(AppError.NaoEncontrado) }
        val vm = viewModel().apply { send(Action.Apareceu) }
        assertEquals(AppError.NaoEncontrado, vm.state.value.erro)
        assertNull(vm.state.value.leitura)

        repo.revalidarLeituraCom = { AmostrasEntenda.leitura(it) }
        vm.send(Action.TocouTentarDeNovo)
        assertNull(vm.state.value.erro)
        assertEquals(2, repo.leiturasPedidas.size)
    }

    @Test
    fun `offline com cache mostra a leitura salva e o aviso`() = runTest(main.dispatcher) {
        val salva = AmostrasEntenda.leitura()
        val offline = FakeEntendaRepository(leiturasSalvas = mutableMapOf("quem-resolve" to salva)).apply {
            revalidarLeituraCom = { throw AppException(AppError.SemConexao) }
        }
        val vm = viewModel(offline).apply { send(Action.Apareceu) }
        assertEquals(salva, vm.state.value.leitura)
        assertTrue(vm.state.value.mostrandoDadosSalvos)
        assertNull(vm.state.value.erro)
    }

    @Test
    fun `fonte abre no navegador e voltar desempilha`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.efeitos.test {
            vm.send(Action.TocouFonte("https://www.planalto.gov.br"))
            assertEquals(Efeito.AbrirNoNavegador("https://www.planalto.gov.br"), awaitItem())
        }
        vm.send(Action.TocouVoltar)
        assertEquals(listOf<Route>(Route.Entenda), router.backStack.toList())
    }
}
