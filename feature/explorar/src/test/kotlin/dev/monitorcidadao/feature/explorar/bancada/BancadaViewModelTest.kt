package dev.monitorcidadao.feature.explorar.bancada

import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.testing.AmostrasExplorar
import dev.monitorcidadao.core.testing.FakePaginator
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaComPresenca
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel.Action
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class BancadaViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val analytics = RecordingAnalyticsSink()
    private val router = Router(Route.Explorar).apply { push(Route.Bancada("PB", Casa.Camara)) }
    private val paginator = FakePaginator(AmostrasExplorar.deputadosPb().chunked(8), limiar = 3, idOf = PessoaComPresenca::id)

    private fun viewModel() = BancadaViewModel(UF.PB, Casa.Camara, paginator, router, analytics)

    @Test
    fun `pagina ate o fim pelo item perto do fim e para de pedir`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.Apareceu)
        assertEquals(8, vm.state.value.itens.size)
        assertEquals(StatusPagina.Ocioso, vm.state.value.paginacao)

        vm.send(Action.ChegouPerto(vm.state.value.itens.first().id)) // longe do fim: nada
        assertEquals(listOf(0), paginator.pedidas)

        vm.send(Action.ChegouPerto(vm.state.value.itens[4].id)) // posição 4 >= 8 - 1 - 3
        assertEquals(12, vm.state.value.itens.size)
        assertEquals(StatusPagina.Fim, vm.state.value.paginacao)

        vm.send(Action.ChegouPerto(vm.state.value.itens.last().id))
        assertEquals(listOf(0, 1), paginator.pedidas)
    }

    @Test
    fun `aparecer de novo nao recarrega`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.Apareceu)
        vm.send(Action.Apareceu)
        assertEquals(listOf(0), paginator.pedidas)
    }

    @Test
    fun `erro de pagina fica no rodape e tentar de novo continua do mesmo ponto`() = runTest(main.dispatcher) {
        paginator.falhas.addAll(listOf(null, AppError.SemConexao))
        val vm = viewModel()
        vm.send(Action.Apareceu)
        vm.send(Action.ChegouPerto(vm.state.value.itens.last().id))

        assertEquals(StatusPagina.Erro(AppError.SemConexao, primeiraPagina = false), vm.state.value.paginacao)
        assertEquals(8, vm.state.value.itens.size)

        vm.send(Action.TocouTentarDeNovo)

        assertEquals(12, vm.state.value.itens.size)
        assertEquals(StatusPagina.Fim, vm.state.value.paginacao)
        assertEquals(listOf(0, 1, 1), paginator.pedidas)
    }

    @Test
    fun `erro da primeira pagina e tentar de novo`() = runTest(main.dispatcher) {
        paginator.falhas.add(AppError.ServidorIndisponivel)
        val vm = viewModel()
        vm.send(Action.Apareceu)
        assertEquals(StatusPagina.Erro(AppError.ServidorIndisponivel, primeiraPagina = true), vm.state.value.paginacao)

        vm.send(Action.TocouTentarDeNovo)

        assertEquals(8, vm.state.value.itens.size)
        assertEquals(StatusPagina.Ocioso, vm.state.value.paginacao)
    }

    @Test
    fun `linha abre o Perfil com origem lista_completa e voltar desempilha`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.Apareceu)
        vm.send(Action.TocouPessoa(AmostrasExplorar.ana.id))
        assertEquals(Route.Perfil(AmostrasExplorar.ana.id), router.current)
        assertEquals(listOf(AnalyticsEvent.ExplorarAbriuPerfil(OrigemPerfilExplorar.ListaCompleta)), analytics.events)

        router.pop()
        vm.send(Action.TocouVoltar)
        assertEquals(listOf<Route>(Route.Explorar), router.backStack.toList())
    }
}
