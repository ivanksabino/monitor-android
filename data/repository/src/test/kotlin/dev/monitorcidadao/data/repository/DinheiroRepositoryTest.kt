package dev.monitorcidadao.data.repository

import android.database.sqlite.SQLiteFullException
import app.cash.turbine.test
import dev.monitorcidadao.core.database.MonitorDatabase
import dev.monitorcidadao.core.database.dao.DinheiroDao
import dev.monitorcidadao.core.database.entity.DinheiroEntity
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.repository.PoliticaRede
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** [DefaultDinheiroRepository] com Room real (em memória) + MockWebServer servindo as fixtures do contrato. */
@RunWith(RobolectricTestRunner::class)
class DinheiroRepositoryTest {
    private val ana = PessoaId("cam-1001")
    private val server = MockWebServer()
    private val rotas = FixtureDispatcher()
    private lateinit var db: MonitorDatabase
    private lateinit var repo: DefaultDinheiroRepository

    @Before
    fun setUp() {
        server.dispatcher = rotas
        server.start()
        db = MonitorDatabase.inMemory(RuntimeEnvironment.getApplication())
        repo = DefaultDinheiroRepository(server.httpClient(), db.dinheiroDao())
    }

    @After
    fun tearDown() {
        db.close()
        server.close()
    }

    @Test
    fun `revalidado vai para o banco e o fluxo observado recebe`() = runTest {
        repo.observarDinheiro(ana).test {
            assertNull(awaitItem())
            assertEquals(214, repo.revalidarDinheiro(ana).cota?.notasTotal)
            assertEquals(10, awaitItem()!!.cota?.meses?.size)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("GET /v1/pessoas/cam-1001/dinheiro"), rotas.pedidos)
    }

    @Test
    fun `dinheiroSalvo le o cache sem ir a rede`() = runTest {
        assertNull(repo.dinheiroSalvo(ana))
        repo.revalidarDinheiro(ana, PoliticaRede.IgnorarCache)
        val pedidos = rotas.pedidos.size
        assertEquals(ana, repo.dinheiroSalvo(ana)?.pessoaId)
        assertEquals(pedidos, rotas.pedidos.size)
    }

    @Test
    fun `offline com cache mantem o cache e a falha chega como AppException`() = runTest {
        repo.revalidarDinheiro(ana)
        rotas.falharCom = 503

        val erro = runCatching { repo.revalidarDinheiro(ana) }.exceptionOrNull()

        assertEquals(AppError.ServidorIndisponivel, (erro as AppException).erro)
        assertEquals(10, repo.dinheiroSalvo(ana)?.cota?.meses?.size)
    }

    @Test
    fun `pessoa sem dinheiro no servidor vira NaoEncontrado`() = runTest {
        val erro = runCatching { repo.revalidarDinheiro(PessoaId("nao-existe")) }.exceptionOrNull()
        assertEquals(AppError.NaoEncontrado, (erro as AppException).erro)
    }

    @Test
    fun `falha do banco ao gravar chega como AppException Desconhecido`() = runTest {
        val discoCheio = object : DinheiroDao by db.dinheiroDao() {
            override suspend fun salvar(dinheiro: DinheiroEntity) = throw SQLiteFullException("database or disk is full")
        }
        val erro = runCatching { DefaultDinheiroRepository(server.httpClient(), discoCheio).revalidarDinheiro(ana) }.exceptionOrNull()
        assertEquals(AppError.Desconhecido, (erro as AppException).erro)
    }

    @Test
    fun `cada pessoa tem sua linha no cache`() = runTest {
        repo.revalidarDinheiro(ana)
        repo.revalidarDinheiro(PessoaId("sen-2001"))
        assertEquals(176, repo.dinheiroSalvo(PessoaId("sen-2001"))?.cota?.notasTotal)
        assertTrue(repo.dinheiroSalvo(ana)?.cota?.notasUrl.orEmpty().contains("camara"))
    }
}
