package dev.monitorcidadao.feature.perfil

import app.cash.turbine.test
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.featureflags.FeatureFlag
import dev.monitorcidadao.core.featureflags.LocalFeatureFlags
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Sheet
import dev.monitorcidadao.core.testing.Amostras
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.core.testing.FakeDinheiroRepository
import dev.monitorcidadao.core.testing.AmostrasPosts
import dev.monitorcidadao.core.testing.FakePaginator
import dev.monitorcidadao.core.testing.FakePessoaRepository
import dev.monitorcidadao.core.testing.FakeSeguindoRepository
import dev.monitorcidadao.core.testing.MainDispatcherExtension
import dev.monitorcidadao.core.testing.RecordingAnalyticsSink
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.Post
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.repository.EnvioSeguir
import dev.monitorcidadao.domain.repository.SeguindoRepository
import dev.monitorcidadao.domain.usecase.ObterPerfil
import dev.monitorcidadao.domain.usecase.SeguirPessoa
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Action
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Secao
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Segmento
import dev.monitorcidadao.feature.perfil.PerfilViewModel.Efeito
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class PerfilViewModelTest {
    @JvmField
    @RegisterExtension
    val main = MainDispatcherExtension()

    private val ana = Amostras.anaId
    private val pessoas = FakePessoaRepository().apply { revalidarCom = { Amostras.pessoa() } }
    private val seguindo = FakeSeguindoRepository()
    private val router = Router(Route.Inicio)
    private val paginator = FakePaginator(AmostrasPosts.paginas(quantas = 3, porPagina = 4), idOf = Post::id)
    private val analytics = RecordingAnalyticsSink()
    private val flags = LocalFeatureFlags()

    private val dinheiroRepo = FakeDinheiroRepository().apply { revalidarCom = { AmostrasDinheiro.dinheiro() } }
    private val dinheirosCriados = mutableListOf<PessoaId>()
    private val makeDinheiro: (PessoaId) -> DinheiroViewModel = { id ->
        dinheirosCriados += id
        DinheiroViewModel(id, dinheiroRepo, analytics)
    }

    private fun viewModel(
        pessoaRepo: FakePessoaRepository = pessoas,
        seguindoRepo: SeguindoRepository = seguindo,
        secaoInicial: PerfilSecao = PerfilSecao.Posts,
        modoDados: Boolean = false,
    ) = PerfilViewModel(
        id = ana,
        obterPerfil = ObterPerfil(pessoaRepo),
        seguir = SeguirPessoa(seguindo),
        seguindo = seguindoRepo,
        router = router,
        paginator = paginator,
        analytics = analytics,
        featureFlags = flags,
        secaoInicial = secaoInicial,
        makeDinheiro = makeDinheiro,
        modoDados = modoDados,
    )

    private fun PerfilViewModel.carregado() = apply { send(Action.Apareceu) }

    // --- Carregar ---

    @Test
    fun `carrega perfil e primeira pagina ao aparecer`() = runTest(main.dispatcher) {
        val vm = viewModel()
        assertTrue(vm.state.value.carregando)

        vm.send(Action.Apareceu)

        val s = vm.state.value
        assertEquals("Ana Ribeiro", s.pessoa?.nome)
        assertFalse(s.carregando)
        assertNull(s.erro)
        assertFalse(s.mostrandoDadosSalvos)
        assertEquals(4, s.posts.size)
        assertEquals(StatusPagina.Ocioso, s.paginacao)
        assertFalse(s.seguindo)
    }

    @Test
    fun `aparecer de novo nao recarrega`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.Apareceu)

        assertEquals(1, pessoas.revalidacoes.size)
        assertEquals(listOf(0), paginator.pedidas)
    }

    @Test
    fun `sem cache e sem rede mostra erro de tela cheia e tentar de novo recupera`() = runTest(main.dispatcher) {
        pessoas.revalidarCom = { throw AppException(AppError.ServidorIndisponivel) }
        val vm = viewModel().carregado()

        assertNull(vm.state.value.pessoa)
        assertEquals(AppError.ServidorIndisponivel, vm.state.value.erro)
        assertFalse(vm.state.value.carregando)

        pessoas.revalidarCom = { Amostras.pessoa() }
        vm.send(Action.TocouTentarDeNovo)

        assertEquals("Ana Ribeiro", vm.state.value.pessoa?.nome)
        assertNull(vm.state.value.erro)
    }

    @Test
    fun `com cache e offline mostra o cache e o aviso de dados salvos`() = runTest(main.dispatcher) {
        val comCache = FakePessoaRepository(mapOf(ana to Amostras.pessoa())).apply {
            revalidarCom = { throw AppException(AppError.SemConexao) }
        }
        val vm = viewModel(comCache).carregado()

        val s = vm.state.value
        assertEquals("Ana Ribeiro", s.pessoa?.nome)
        assertNull(s.erro) // erro de tela cheia só sem cache
        assertTrue(s.mostrandoDadosSalvos)
    }

    // --- Paginação ---

    @Test
    fun `pagina ate o fim chegando perto do ultimo post`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        var voltas = 0
        while (vm.state.value.paginacao != StatusPagina.Fim && voltas++ < 10) {
            vm.send(Action.ChegouPerto(vm.state.value.posts.last().id))
        }

        assertEquals(StatusPagina.Fim, vm.state.value.paginacao)
        assertEquals(12, vm.state.value.posts.size)
        assertEquals(12, vm.state.value.posts.map(Post::id).distinct().size)
        assertEquals(listOf(0, 1, 2), paginator.pedidas)
    }

    @Test
    fun `chegar perto de um post longe do fim nao pede pagina`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.ChegouPerto(vm.state.value.posts.last().id)) // 8 posts

        // Limiar 3 (D-07): o 4º de 8 tem 4 depois dele; o 5º tem 3 e pede.
        vm.send(Action.ChegouPerto(vm.state.value.posts[3].id))
        assertEquals(listOf(0, 1), paginator.pedidas)
        vm.send(Action.ChegouPerto(vm.state.value.posts[4].id))
        assertEquals(listOf(0, 1, 2), paginator.pedidas)
    }

    @Test
    fun `erro de pagina vai para o rodape e tentar de novo continua do mesmo ponto`() = runTest(main.dispatcher) {
        paginator.falhas += listOf(null, AppError.SemConexao)
        val vm = viewModel().carregado()

        vm.send(Action.ChegouPerto(vm.state.value.posts.last().id))

        assertEquals(StatusPagina.Erro(AppError.SemConexao, primeiraPagina = false), vm.state.value.paginacao)
        assertEquals(4, vm.state.value.posts.size)
        assertEquals("Ana Ribeiro", vm.state.value.pessoa?.nome) // o resto da tela continua

        vm.send(Action.TocouTentarDeNovoPagina)

        assertEquals(StatusPagina.Ocioso, vm.state.value.paginacao)
        assertEquals(8, vm.state.value.posts.size)
        assertEquals(listOf(0, 1, 1), paginator.pedidas)
    }

    // --- Seguir ---

    @Test
    fun `seguir e otimista e reverte com anuncio quando o servidor recusa`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        val segurar = CompletableDeferred<Unit>()
        seguindo.segurarEnvio = segurar
        seguindo.respostaDoServidor = AppError.ServidorIndisponivel

        vm.efeitos.test {
            vm.send(Action.TocouSeguir)
            assertTrue(vm.state.value.seguindo, "estado otimista antes da resposta")
            expectNoEvents()

            segurar.complete(Unit)

            assertEquals(Efeito.FalhaAoSeguir("Ana Ribeiro", seguir = true), awaitItem())
            assertFalse(vm.state.value.seguindo, "revertido")
        }
    }

    @Test
    fun `seguir com sucesso mantem o estado e nao anuncia`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        vm.efeitos.test {
            vm.send(Action.TocouSeguir)
            assertTrue(vm.state.value.seguindo)
            expectNoEvents()

            vm.send(Action.TocouSeguir)
            assertFalse(vm.state.value.seguindo)
            expectNoEvents()
        }
        assertTrue(seguindo.filaAtual.isEmpty())
    }

    @Test
    fun `deixar de seguir que falha anuncia com o verbo certo`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.TocouSeguir) // passa a seguir (sucesso)
        seguindo.respostaDoServidor = AppError.ServidorIndisponivel

        vm.efeitos.test {
            vm.send(Action.TocouSeguir)
            assertEquals(Efeito.FalhaAoSeguir("Ana Ribeiro", seguir = false), awaitItem())
        }
        assertTrue(vm.state.value.seguindo)
    }

    @Test
    fun `toque duplo antes do banco emitir alterna seguir e deixar de seguir`() = runTest(main.dispatcher) {
        // Banco "lento", como o Room: a emissão chega depois dos dois toques.
        val bancoLento = object : SeguindoRepository by seguindo {
            override fun observarSeguindo(id: PessoaId): Flow<Boolean> = seguindo.observarSeguindo(id).onEach { delay(100) }
        }
        val segurar = CompletableDeferred<Unit>()
        seguindo.segurarEnvio = segurar
        val vm = viewModel(seguindoRepo = bancoLento).carregado()
        advanceUntilIdle()

        vm.send(Action.TocouSeguir)
        assertTrue(vm.state.value.seguindo)
        vm.send(Action.TocouSeguir)
        assertFalse(vm.state.value.seguindo, "o segundo toque desfaz o primeiro")

        segurar.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.state.value.seguindo)
        assertFalse(seguindo.observarSeguindo(ana).first())
        assertEquals(EnvioSeguir(ana, seguir = false), seguindo.enviados.last())
    }

    @Test
    fun `seguir antes do perfil carregar e ignorado`() = runTest(main.dispatcher) {
        val vm = viewModel()
        vm.send(Action.TocouSeguir)
        assertTrue(seguindo.enviados.isEmpty())
    }

    // --- Segmento e seções ---

    @Test
    fun `troca de segmento e idempotente`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        vm.state.test {
            assertEquals(Segmento.Resumo, awaitItem().segmento)

            vm.send(Action.TocouSegmento(Segmento.EmNumeros))
            assertEquals(Segmento.EmNumeros, awaitItem().segmento)

            vm.send(Action.TocouSegmento(Segmento.EmNumeros))
            expectNoEvents() // tocar no já selecionado não muda nada nem recarrega
        }
        assertEquals(1, pessoas.revalidacoes.size)
        assertEquals(listOf(0), paginator.pedidas)
    }

    @Test
    fun `secao troca e volta para posts`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.TocouSecao(Secao.Votos))
        assertEquals(Secao.Votos, vm.state.value.secao)
        vm.send(Action.TocouSecao(Secao.Posts))
        assertEquals(Secao.Posts, vm.state.value.secao)
        assertEquals(4, vm.state.value.posts.size)
    }

    // --- Navegação e atualizar ---

    @Test
    fun `post, voltar, alertas e compartilhar passam pelo router`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        router.push(Route.Perfil(ana))
        val post = vm.state.value.posts.first().id

        vm.send(Action.TocouPost(post))
        assertEquals(Route.Post(post), router.current)

        vm.send(Action.TocouVoltar)
        assertEquals(Route.Perfil(ana), router.current)

        vm.send(Action.TocouAlertas)
        assertEquals(Sheet.Alertas(ana), router.sheet)

        vm.send(Action.TocouCompartilhar)
        assertEquals(Sheet.CompartilharPerfil(ana), router.sheet)
    }

    @Test
    fun `puxar para atualizar forca a rede no perfil e na primeira pagina`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.ChegouPerto(vm.state.value.posts.last().id)) // 8 posts

        vm.send(Action.PuxouParaAtualizar)

        assertFalse(vm.state.value.atualizando)
        assertEquals(listOf(ana to false, ana to true), pessoas.revalidacoes)
        assertEquals(listOf(0, 1, 0), paginator.pedidas)
        assertEquals(4, vm.state.value.posts.size)
    }

    // --- Casos que o iOS já cobria (D-20) ---

    @Test
    fun `cache e revalidando mostra o salvo na hora sem esqueleto e sem aviso`() = runTest(main.dispatcher) {
        val rede = CompletableDeferred<Unit>()
        val comCache = FakePessoaRepository(mapOf(ana to Amostras.pessoa())).apply {
            revalidarCom = { rede.await(); Amostras.pessoa() }
        }
        val vm = viewModel(comCache).carregado()

        vm.state.value.let { s ->
            assertEquals("Ana Ribeiro", s.pessoa?.nome)
            assertFalse(s.carregando)
            assertTrue(s.revalidando)
            assertFalse(s.mostrandoDadosSalvos)
            assertNull(s.erro)
        }

        rede.complete(Unit)

        assertFalse(vm.state.value.revalidando)
        assertFalse(vm.state.value.mostrandoDadosSalvos)
    }

    @Test
    fun `atualizar durante a revalidacao descarta a resposta velha`() = runTest(main.dispatcher) {
        val primeira = CompletableDeferred<Unit>()
        var chamadas = 0
        val comCache = FakePessoaRepository(mapOf(ana to Amostras.pessoa())).apply {
            revalidarCom = {
                if (chamadas++ == 0) {
                    primeira.await()
                    throw AppException(AppError.SemConexao)
                }
                Amostras.pessoa()
            }
        }
        val vm = viewModel(comCache).carregado()
        assertTrue(vm.state.value.revalidando)

        vm.send(Action.PuxouParaAtualizar)
        primeira.complete(Unit) // a carga velha "responde" com erro depois do refresh
        advanceUntilIdle()

        val s = vm.state.value
        assertEquals("Ana Ribeiro", s.pessoa?.nome)
        assertNull(s.erro)
        assertFalse(s.mostrandoDadosSalvos, "erro da carga velha não acende o aviso")
        assertFalse(s.revalidando)
        assertFalse(s.atualizando)
    }

    @Test
    fun `secao e idempotente e registra so a troca`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        vm.state.test {
            assertEquals(Secao.Posts, awaitItem().secao)
            vm.send(Action.TocouSecao(Secao.Posts))
            expectNoEvents()
            vm.send(Action.TocouSecao(Secao.Sobre))
            assertEquals(Secao.Sobre, awaitItem().secao)
        }
        assertEquals(listOf(AnalyticsEvent.TrocouSecao(Tela.Perfil, "sobre")), analytics.events)
    }

    @Test
    fun `cache apagado com o Perfil aberto mantem a pessoa na tela`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        assertEquals("Ana Ribeiro", vm.state.value.pessoa?.nome)

        pessoas.apagarCache()

        val s = vm.state.value
        assertEquals("Ana Ribeiro", s.pessoa?.nome)
        assertFalse(s.carregando)
        assertNull(s.erro)
    }

    // --- Modo dados (05-voce.md) ---

    @Test
    fun `modo dados ligado e flag ligada abre em Em numeros, sem evento`() = runTest(main.dispatcher) {
        val vm = viewModel(modoDados = true).carregado()
        assertEquals(Segmento.EmNumeros, vm.state.value.segmento)
        assertTrue(analytics.events.none { it is AnalyticsEvent.TrocouSegmento })
    }

    @Test
    fun `modo dados ligado com a flag desligada abre em Resumo`() = runTest(main.dispatcher) {
        flags.set(FeatureFlag.PerfilEmNumeros, false)
        assertEquals(Segmento.Resumo, viewModel(modoDados = true).state.value.segmento)
    }

    @Test
    fun `modo dados desligado abre em Resumo, com a flag ligada ou nao`() = runTest(main.dispatcher) {
        assertEquals(Segmento.Resumo, viewModel(modoDados = false).state.value.segmento)
        flags.set(FeatureFlag.PerfilEmNumeros, false)
        assertEquals(Segmento.Resumo, viewModel(modoDados = false).state.value.segmento)
    }

    @Test
    fun `com modo dados, trocar para Resumo dentro do Perfil vale so para a tela`() = runTest(main.dispatcher) {
        val vm = viewModel(modoDados = true).carregado()
        vm.send(Action.TocouSegmento(Segmento.Resumo))
        assertEquals(Segmento.Resumo, vm.state.value.segmento)
        assertEquals(listOf(AnalyticsEvent.TrocouSegmento(Tela.Perfil, "resumo")), analytics.events.filterIsInstance<AnalyticsEvent.TrocouSegmento>())
    }

    @Test
    fun `troca de segmento registra trocou_segmento uma vez`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        vm.send(Action.TocouSegmento(Segmento.Resumo))
        vm.send(Action.TocouSegmento(Segmento.EmNumeros))
        vm.send(Action.TocouSegmento(Segmento.EmNumeros))

        assertEquals(listOf(AnalyticsEvent.TrocouSegmento(Tela.Perfil, "numeros")), analytics.events)
    }

    @Test
    fun `seguir registra seguiu, deixou_de_seguir e falha_ao_seguir`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()

        vm.send(Action.TocouSeguir)
        vm.send(Action.TocouSeguir)
        seguindo.respostaDoServidor = AppError.ServidorIndisponivel
        vm.send(Action.TocouSeguir)

        assertEquals(
            listOf(
                AnalyticsEvent.Seguiu(ana.valor),
                AnalyticsEvent.DeixouDeSeguir(ana.valor),
                AnalyticsEvent.FalhaAoSeguir(ana.valor),
            ),
            analytics.events,
        )
    }

    @Test
    fun `explicacao, alertas e compartilhar registram o evento do catalogo`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        val post = vm.state.value.posts.first().id

        vm.send(Action.TocouPost(post))
        vm.send(Action.TocouAlertas)
        vm.send(Action.TocouCompartilhar)

        assertEquals(
            listOf(
                AnalyticsEvent.AbriuExplicacao(post.valor),
                AnalyticsEvent.AbriuAlertas(ana.valor),
                AnalyticsEvent.CompartilhouPerfil(ana.valor),
            ),
            analytics.events,
        )
    }

    @Test
    fun `flags ligadas por padrao e desligadas escondem em numeros, alertas e explicacao`() = runTest(main.dispatcher) {
        viewModel().state.value.let { s ->
            assertTrue(s.mostraEmNumeros)
            assertTrue(s.mostraAlertas)
            assertTrue(s.mostraExplicacao)
        }

        flags.set(FeatureFlag.PerfilEmNumeros, false)
        flags.set(FeatureFlag.Alertas, false)
        flags.set(FeatureFlag.ExplicacaoDoPost, false)

        viewModel().state.value.let { s ->
            assertFalse(s.mostraEmNumeros)
            assertFalse(s.mostraAlertas)
            assertFalse(s.mostraExplicacao)
        }
    }

    @Test
    fun `carregar sem cache passa por carregando e le o estado de seguir do banco`() = runTest(main.dispatcher) {
        seguindo.marcar(Amostras.resumo(), true)
        val rede = CompletableDeferred<Unit>()
        pessoas.revalidarCom = { rede.await(); Amostras.pessoa() }
        val vm = viewModel().carregado()

        assertTrue(vm.state.value.carregando)
        assertNull(vm.state.value.pessoa)

        rede.complete(Unit)

        assertFalse(vm.state.value.carregando)
        assertEquals("Ana Ribeiro", vm.state.value.pessoa?.nome)
        assertTrue(vm.state.value.seguindo)
        assertEquals(listOf(0), paginator.pedidas)
    }

    // --- Seção Dinheiro (02-dinheiro.md) ---

    @Test
    fun `secao Dinheiro e lazy - nada e criado nem pedido ate o chip abrir`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.TocouSecao(Secao.Votos))

        assertNull(vm.dinheiro.value)
        assertTrue(dinheirosCriados.isEmpty())
        assertTrue(dinheiroRepo.revalidacoes.isEmpty())

        vm.send(Action.TocouSecao(Secao.Dinheiro))
        val filho = vm.dinheiro.value!!
        assertEquals(listOf(ana), dinheirosCriados)
        filho.send(DinheiroViewModel.Action.Apareceu) // a seção apareceu na tela
        assertEquals(1, dinheiroRepo.revalidacoes.size)

        // Trocar de seção e voltar não recria nem recarrega.
        vm.send(Action.TocouSecao(Secao.Posts))
        vm.send(Action.TocouSecao(Secao.Dinheiro))
        filho.send(DinheiroViewModel.Action.Apareceu)
        assertSame(filho, vm.dinheiro.value)
        assertEquals(1, dinheirosCriados.size)
        assertEquals(1, dinheiroRepo.revalidacoes.size)
    }

    @Test
    fun `deep link abre ja em Dinheiro com o filho criado e sem trocou_secao`() = runTest(main.dispatcher) {
        val vm = viewModel(secaoInicial = PerfilSecao.Dinheiro).carregado()

        assertEquals(Secao.Dinheiro, vm.state.value.secao)
        assertEquals(listOf(ana), dinheirosCriados)
        assertTrue(analytics.events.none { it is AnalyticsEvent.TrocouSecao })
    }

    @Test
    fun `flag mostraDinheiro desligada mantem o chip em Em breve sem filho`() = runTest(main.dispatcher) {
        flags.set(FeatureFlag.MostraDinheiro, false)
        val vm = viewModel(secaoInicial = PerfilSecao.Dinheiro).carregado()
        vm.send(Action.TocouSecao(Secao.Posts))
        vm.send(Action.TocouSecao(Secao.Dinheiro))

        assertFalse(vm.state.value.mostraDinheiro)
        assertNull(vm.dinheiro.value)
        assertTrue(dinheirosCriados.isEmpty())
    }

    @Test
    fun `puxar para atualizar em Dinheiro revalida pessoa e dinheiro, nao os posts`() = runTest(main.dispatcher) {
        val vm = viewModel().carregado()
        vm.send(Action.TocouSecao(Secao.Dinheiro))
        val filho = vm.dinheiro.value!!.apply { send(DinheiroViewModel.Action.Apareceu) }
        filho.send(DinheiroViewModel.Action.TocouMes(AnoMes(2027, 3)))

        vm.send(Action.PuxouParaAtualizar)

        assertFalse(vm.state.value.atualizando)
        assertEquals(listOf(ana to false, ana to true), pessoas.revalidacoes)
        assertEquals(listOf(ana to false, ana to true), dinheiroRepo.revalidacoes)
        assertEquals(listOf(0), paginator.pedidas)
        assertEquals(AnoMes(2027, 3), filho.state.value.mesSelecionado)
    }
}
