package dev.monitorcidadao.data.api

import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.core.network.HTTPClientConfig
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.core.network.Priority
import dev.monitorcidadao.core.testing.Fixtures
import dev.monitorcidadao.data.api.dto.BancadaDto
import dev.monitorcidadao.data.api.dto.BuscaDto
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** DTOs e endpoints do Explorar (api.md § Explorar) contra as fixtures do contrato. */
class ExplorarApiTest {
    private val server = MockWebServer()
    private lateinit var http: HTTPClient

    @BeforeEach
    fun setUp() {
        server.start()
        http = HTTPClient.create(HTTPClientConfig(baseUrl = server.url("/").toString(), userAgent = "Teste/1.0", retryPolicy = null))
    }

    @AfterEach
    fun tearDown() = server.close()

    private inline fun <reified T> decode(nome: String): T = NetworkJson.decodeFromString(Fixtures.read(nome))

    @Test
    fun `todas as bancadas decodificam com total, itens e presenca`() {
        val esperado = mapOf(
            "bancada_PB_camara_p1.json" to Triple(12, 8, "p2"),
            "bancada_PB_camara_p2.json" to Triple(12, 4, null),
            "bancada_PB_senado_p1.json" to Triple(3, 3, null),
            "bancada_PE_camara_p1.json" to Triple(5, 5, null),
            "bancada_PE_senado_p1.json" to Triple(3, 3, null),
        )
        esperado.forEach { (arquivo, e) ->
            val b = decode<BancadaDto>(arquivo)
            assertEquals(e, Triple(b.total, b.itens.size, b.proximoCursor), arquivo)
            assertTrue(b.itens.all { it.presencaPct != null }, arquivo)
        }
        val ana = decode<BancadaDto>("bancada_PB_camara_p1.json").itens.first()
        assertEquals(listOf("cam-1001", "Ana Ribeiro", "deputada_federal", "PEX", "PB", "AR"), listOf(ana.id, ana.nome, ana.cargo, ana.partido, ana.uf, ana.iniciais))
        assertEquals(92, ana.presencaPct)
    }

    @Test
    fun `buscas decodificam e a vazia nao tem itens`() {
        mapOf("ana" to 1, "farias" to 2, "lucia" to 1, "pex" to 8, "pernambuco" to 8, "paraiba" to 15).forEach { (t, n) ->
            assertEquals(n, decode<BuscaDto>("busca_$t.json").itens.size, t)
        }
        assertEquals(0, decode<BuscaDto>("busca__vazio.json").itens.size)
    }

    @Test
    fun `presenca ausente e campo desconhecido sao tolerados`() {
        val b = NetworkJson.decodeFromString<BancadaDto>(
            """{"uf":"PB","casa":"camara","total":1,"novo":true,"itens":[{"id":"x","nome":"X","cargo":"senador","partido":"P","uf":"PB","iniciais":"X"}]}""",
        )
        assertNull(b.itens.single().presencaPct)
        assertNull(b.atualizadoEm)
    }

    @Test
    fun `bancada leva UF, casa e cursor na query, com prioridade por pagina`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("bancada_PB_camara_p1.json")).build())
        server.enqueue(MockResponse.Builder().body(Fixtures.read("bancada_PB_camara_p2.json")).build())

        val p1 = http.send(Endpoints.bancada("PB", "camara"))
        http.send(Endpoints.bancada("PB", "camara", cursor = p1.proximoCursor))

        assertEquals("/v1/bancada?uf=PB&casa=camara", server.takeRequest().target)
        assertEquals("/v1/bancada?uf=PB&casa=camara&cursor=p2", server.takeRequest().target)
        assertEquals(Priority.Alta, Endpoints.bancada("PB", "camara").priority)
        assertEquals(Priority.Utilidade, Endpoints.bancada("PB", "camara", "p2").priority)
    }

    @Test
    fun `busca leva o termo codificado em q`() = runTest {
        server.enqueue(MockResponse.Builder().body(Fixtures.read("busca_lucia.json")).build())
        assertEquals(1, http.send(Endpoints.busca("Lúcia")).itens.size)
        assertEquals("/v1/busca?q=L%C3%BAcia", server.takeRequest().target)
    }
}
