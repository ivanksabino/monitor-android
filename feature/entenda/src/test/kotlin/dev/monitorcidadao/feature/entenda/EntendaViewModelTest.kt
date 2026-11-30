package dev.monitorcidadao.feature.entenda

import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.core.testing.AmostrasEntenda
import dev.monitorcidadao.core.testing.FakeEntendaRepository
import dev.monitorcidadao.core.testing.FakePreferenciaDeUf
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.BlocoEntenda
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.EsferaDaSessao
import dev.monitorcidadao.domain.TipoBlocoEntenda
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import dev.monitorcidadao.feature.entenda.EntendaViewModel.Action
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class EntendaViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val analytics = RecordingAnalyticsSink()
    private val repo = FakeEntendaRepository()
    private val uf = FakePreferenciaDeUf()
    private val sessao = EsferaDaSessao()
    private val router = Router(Route.Entenda)
    private val abas = mutableListOf<Tab>()

    private fun viewModel(r: FakeEntendaRepository = repo, u: PreferenciaDeUF = uf, s: EsferaDaSessao = sessao) =
        EntendaViewModel(r, u, s, router, { abas += it }, analytics)

    private fun EntendaViewModel.aberto() = apply { send(Action.Apareceu) }

    // --- Carregar ---

    @Test
    fun `aparecer carrega o Entenda na esfera Federal`() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertTrue(vm.state.value.carregando)
        assertEquals(0, repo.revalidacoes)

        vm.send(Action.Apareceu)

        val s = vm.state.value
        assertFalse(s.carregando)
        assertNull(s.erro)
        assertEquals(Esfera.Federal, s.esfera)
        assertEquals("Brasil", s.daEsfera?.onde)
        assertEquals(listOf("Presidência da República", "Congresso Nacional", "STF, STJ e Justiça Federal"), s.daEsfera?.poderes?.map { it.nome })
        assertEquals(1, repo.revalidacoes)
    }

    @Test
    fun `aparecer de novo nao recarrega`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.Apareceu)
        assertEquals(1, repo.revalidacoes)
    }

    @Test
    fun `cache na hora e revalida sem aviso, depois a rede`() = runTest(main.dispatcher) {
        val antigo = AmostrasEntenda.conteudo(listOf(AmostrasEntenda.federal))
        val rede = CompletableDeferred<ConteudoEntenda>()
        val comCache = FakeEntendaRepository(salvo = antigo).apply { revalidarCom = { rede.await() } }
        val vm = viewModel(comCache).aberto()

        assertEquals(antigo, vm.state.value.conteudo)
        assertFalse(vm.state.value.carregando)
        assertTrue(vm.state.value.revalidando)
        assertFalse(vm.state.value.mostrandoDadosSalvos)

        rede.complete(AmostrasEntenda.conteudo())

        assertEquals(3, vm.state.value.conteudo?.esferas?.size)
        assertFalse(vm.state.value.revalidando)
    }

    // --- Esfera ---

    @Test
    fun `trocar esfera muda os cards, grava na sessao e registra o evento uma vez (idempotente)`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()

        vm.send(Action.TocouEsfera(Esfera.Municipal))
        vm.send(Action.TocouEsfera(Esfera.Municipal))

        assertEquals(Esfera.Municipal, vm.state.value.esfera)
        assertEquals(Esfera.Municipal, sessao.atual.value)
        assertEquals("Sua cidade", vm.state.value.daEsfera?.onde)
        assertFalse(vm.state.value.daEsfera!!.poderes.last().existe)
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.EntendaEsfera("municipal")), analytics.events)
        assertEquals(1, repo.revalidacoes, "trocar de esfera não vai à rede")
    }

    @Test
    fun `tocar na esfera ja selecionada nao faz nada`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouEsfera(Esfera.Federal))
        assertTrue(analytics.events.isEmpty())
        assertEquals(Esfera.Federal, vm.state.value.esfera)
    }

    @Test
    fun `esfera da sessao vale ao criar a tela e o deep link troca a tela aberta`() = runTest(main.dispatcher) {
        val s = EsferaDaSessao(Esfera.Estadual)
        val vm = viewModel(s = s).aberto()
        assertEquals(Esfera.Estadual, vm.state.value.esfera)

        s.escolher(Esfera.Municipal) // deep link entenda/municipal com a aba aberta

        assertEquals(Esfera.Municipal, vm.state.value.esfera)
        assertTrue(analytics.events.isEmpty(), "deep link não conta como toque")
    }

    // --- UF do Explorar no estadual ---

    @Test
    fun `UF salva no Explorar vai para o contexto e e relida a cada vez que a aba aparece`() = runTest(main.dispatcher) {
        val vm = viewModel(u = uf.apply { this.uf = UF.PE }).aberto()
        vm.send(Action.TocouEsfera(Esfera.Estadual))
        assertEquals(UF.PE, vm.state.value.uf)
        assertNull(vm.state.value.daEsfera?.onde, "o estadual não tem onde: a tela usa a UF")

        uf.uf = UF.PB // trocou no Explorar
        vm.send(Action.Apareceu)

        assertEquals(UF.PB, vm.state.value.uf)
        assertEquals(1, repo.revalidacoes)
    }

    @Test
    fun `sem UF salva o contexto fica sem UF (Seu estado) e preferencia ilegivel tambem`() = runTest(main.dispatcher) {
        assertNull(viewModel().aberto().state.value.uf)
        val quebrada = object : PreferenciaDeUF {
            override suspend fun ufSalva(): UF? = error("DataStore corrompido")
            override suspend fun salvar(uf: UF) = Unit
        }
        val vm = viewModel(u = quebrada).aberto()
        assertNull(vm.state.value.uf)
        assertFalse(vm.state.value.carregando)
    }

    // --- Erro, retry e offline ---

    @Test
    fun `erro sem cache e tentar de novo com sucesso`() = runTest(main.dispatcher) {
        repo.revalidarCom = { throw AppException(AppError.ServidorIndisponivel) }
        val vm = viewModel().aberto()
        assertEquals(AppError.ServidorIndisponivel, vm.state.value.erro)
        assertFalse(vm.state.value.carregando)
        assertNull(vm.state.value.conteudo)

        repo.revalidarCom = { AmostrasEntenda.conteudo() }
        vm.send(Action.TocouTentarDeNovo)

        assertNull(vm.state.value.erro)
        assertEquals("Brasil", vm.state.value.daEsfera?.onde)
        assertEquals(2, repo.revalidacoes)
    }

    @Test
    fun `tentar de novo sem erro nao faz nada`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()
        vm.send(Action.TocouTentarDeNovo)
        assertEquals(1, repo.revalidacoes)
    }

    @Test
    fun `offline com cache mostra o cache e o aviso de dados salvos, sem erro`() = runTest(main.dispatcher) {
        val antigo = AmostrasEntenda.conteudo()
        val offline = FakeEntendaRepository(salvo = antigo).apply { revalidarCom = FakeEntendaRepository.semConexao }
        val vm = viewModel(offline).aberto()

        val s = vm.state.value
        assertEquals(antigo, s.conteudo)
        assertTrue(s.mostrandoDadosSalvos)
        assertNull(s.erro)
        assertFalse(s.revalidando)
        assertFalse(s.carregando)
    }

    @Test
    fun `erro inesperado vira Desconhecido`() = runTest(main.dispatcher) {
        repo.revalidarCom = { error("bug") }
        assertEquals(AppError.Desconhecido, viewModel().aberto().state.value.erro)
    }

    // --- Tipo de bloco desconhecido ---

    /**
     * O tipo desconhecido é descartado no mapeamento do Data (`EntendaRepositoryTest`); aqui, o que chega à tela: um
     * card com só os blocos conhecidos (sem "Tem o dever de") e uma esfera ausente no documento não quebram o VM.
     */
    @Test
    fun `card com blocos faltando e esfera ausente nao quebram a tela`() = runTest(main.dispatcher) {
        val executivo = AmostrasEntenda.federal.poderes.first().copy(blocos = listOf(BlocoEntenda(TipoBlocoEntenda.Faz, "Executa.")))
        val federal = AmostrasEntenda.federal.copy(poderes = listOf(executivo))
        repo.revalidarCom = { AmostrasEntenda.conteudo(listOf(federal)) }
        val vm = viewModel().aberto()

        assertEquals(listOf(TipoBlocoEntenda.Faz), vm.state.value.daEsfera?.poderes?.single()?.blocos?.map { it.tipo })
        vm.send(Action.TocouEsfera(Esfera.Estadual))
        assertNull(vm.state.value.daEsfera)
        assertNull(vm.state.value.erro)
    }

    // --- Navegação ---

    @Test
    fun `link do card troca para o Explorar sem empilhar e leitura empilha`() = runTest(main.dispatcher) {
        val vm = viewModel().aberto()

        vm.send(Action.TocouLink(DestinoEntenda.Explorar))
        assertEquals(listOf(Tab.Explorar), abas)
        assertEquals(listOf<Route>(Route.Entenda), router.backStack.toList())

        vm.send(Action.TocouLeitura("quem-resolve"))
        assertEquals(listOf(Route.Entenda, Route.Leitura("quem-resolve")), router.backStack.toList())
        assertEquals(
            listOf(AnalyticsEvent.EntendaFoiExplorar, AnalyticsEvent.EntendaLeitura("quem-resolve")),
            analytics.events,
        )
    }
}
