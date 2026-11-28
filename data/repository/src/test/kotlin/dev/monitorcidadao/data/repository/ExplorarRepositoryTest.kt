package dev.monitorcidadao.data.repository

import dev.monitorcidadao.core.database.MonitorDatabase
import dev.monitorcidadao.core.database.entity.BancadaEntity
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.PoliticaRede
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** [DefaultBancadaRepository] e [DefaultBuscaRepository] com Room real (em memória) + MockWebServer com as fixtures. */
@RunWith(RobolectricTestRunner::class)
class ExplorarRepositoryTest {
    private val server = MockWebServer()
    private val rotas = FixtureDispatcher()
    private lateinit var db: MonitorDatabase
    private lateinit var bancadas: DefaultBancadaRepository
    private lateinit var busca: DefaultBuscaRepository

    @Before
    fun setUp() {
        server.dispatcher = rotas
        server.start()
        db = MonitorDatabase.inMemory(RuntimeEnvironment.getApplication())
        bancadas = DefaultBancadaRepository(server.httpClient(), db.bancadaDao(), relogio = { 42L })
        busca = DefaultBuscaRepository(server.httpClient())
    }

    @After
    fun tearDown() {
        db.close()
        server.close()
    }

    @Test
    fun `revalidar traz a primeira pagina e grava no cache`() = runTest {
        assertNull(bancadas.bancadaSalva(UF.PB, Casa.Camara))

        val b = bancadas.revalidarBancada(UF.PB, Casa.Camara)

        assertEquals(12, b.total)
        assertEquals(8, b.pessoas.size)
        assertEquals("p2", b.proximoCursor)
        assertEquals(listOf("Ana Ribeiro", "Beatriz Farias", "Carlos Menezes"), b.pessoas.take(3).map { it.pessoa.nome })
        assertEquals(92, b.pessoas.first().presencaPct)
        assertEquals(b, bancadas.bancadaSalva(UF.PB, Casa.Camara))
        assertNull("as casas não se misturam", bancadas.bancadaSalva(UF.PB, Casa.Senado))
        assertEquals(listOf("GET /v1/bancada?uf=PB&casa=camara"), rotas.pedidos)
    }

    @Test
    fun `UF sem arquivo devolve a bancada vazia`() = runTest {
        val b = bancadas.revalidarBancada(UF.SP, Casa.Senado, PoliticaRede.IgnorarCache)
        assertEquals(0, b.total)
        assertTrue(b.pessoas.isEmpty())
        assertNull(b.atualizadoEm)
    }

    @Test
    fun `falha da rede vira AppException e nao apaga o cache`() = runTest {
        bancadas.revalidarBancada(UF.PB, Casa.Senado)
        rotas.falharCom = 503
        val erro = runCatching { bancadas.revalidarBancada(UF.PB, Casa.Senado) }.exceptionOrNull() as AppException
        assertEquals(AppError.ServidorIndisponivel, erro.erro)
        assertEquals(3, bancadas.bancadaSalva(UF.PB, Casa.Senado)?.total)
    }

    @Test
    fun `cache ilegivel e como se nao houvesse`() = runTest {
        db.bancadaDao().salvar(BancadaEntity("PB", "camara", 12, "{nao e json", null, null, 1L))
        assertNull(bancadas.bancadaSalva(UF.PB, Casa.Camara))
    }

    @Test
    fun `lista completa pagina ate o fim pelo cursor`() = runTest {
        val p = bancadas.bancadaCompleta(UF.PB, Casa.Camara)
        p.loadFirst()
        assertEquals(8, p.state.value.itens.size)
        assertEquals(StatusPagina.Ocioso, p.state.value.status)

        p.loadNextIfNeeded(p.state.value.itens.last().id)

        assertEquals(12, p.state.value.itens.size)
        assertEquals(StatusPagina.Fim, p.state.value.status)
        assertEquals(PessoaId("cam-1012"), p.state.value.itens.last().id)
        assertEquals(
            listOf("GET /v1/bancada?uf=PB&casa=camara", "GET /v1/bancada?uf=PB&casa=camara&cursor=p2"),
            rotas.pedidos,
        )
    }

    @Test
    fun `lista completa mostra o cache da primeira pagina e revalida`() = runTest {
        bancadas.revalidarBancada(UF.PB, Casa.Camara)
        rotas.falharCom = 503
        val p = bancadas.bancadaCompleta(UF.PB, Casa.Camara)
        p.loadFirst()

        assertEquals(8, p.state.value.itens.size)
        assertTrue(p.state.value.doCache)
        assertEquals(AppError.ServidorIndisponivel, p.state.value.erroRevalidacao)
    }

    @Test
    fun `busca devolve as pessoas, sem resultado vazio, e o termo sai sem espacos nas pontas`() = runTest {
        assertEquals(listOf("Beatriz Farias", "Lúcia Farias"), busca.buscar(" Farias ").map { it.pessoa.nome })
        assertTrue(busca.buscar("fulano").isEmpty())
        assertEquals(listOf("GET /v1/busca?q=Farias", "GET /v1/busca?q=fulano"), rotas.pedidos)
    }

    @Test
    fun `erro da busca vira AppException`() = runTest {
        rotas.falharCom = 503
        val erro = runCatching { busca.buscar("ana") }.exceptionOrNull()
        assertEquals(AppError.ServidorIndisponivel, (erro as AppException).erro)
        assertFalse(erro.message.orEmpty().contains("ana"))
    }
}
