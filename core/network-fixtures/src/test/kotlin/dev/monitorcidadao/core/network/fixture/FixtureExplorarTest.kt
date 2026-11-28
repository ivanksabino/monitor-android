package dev.monitorcidadao.core.network.fixture

import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.core.network.HTTPClientConfig
import dev.monitorcidadao.core.network.HttpEndpoint
import dev.monitorcidadao.core.network.NetworkError
import dev.monitorcidadao.core.testing.Fixtures
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Rotas do Explorar nas fixtures (api.md § Explorar): `/v1/bancada` e `/v1/busca`. */
class FixtureExplorarTest {
    private val base = "https://api.monitorcidadao.invalid"

    private fun route(path: String) = FixtureRouter.route("GET", "$base$path".toHttpUrl())

    @Test
    fun `bancada por arquivo, sem cursor e p1, e UF sem arquivo vira bancada vazia`() {
        assertEquals(
            FixtureResponse.Json("bancada_PB_camara_p1.json", corpoSeAusente = """{"uf":"PB","casa":"camara","total":0,"itens":[],"proximo_cursor":null}"""),
            route("/v1/bancada?uf=PB&casa=camara"),
        )
        assertEquals(FixtureResponse.Json("bancada_PB_camara_p2.json"), route("/v1/bancada?uf=PB&casa=camara&cursor=p2"))
        assertEquals(FixtureResponse.NotFound, route("/v1/bancada?uf=PB&casa=camara&cursor=abc"))
    }

    @Test
    fun `bancada com UF ou casa invalida responde 400 parametro_invalido`() {
        listOf("/v1/bancada?uf=XX&casa=camara", "/v1/bancada?uf=pb&casa=camara", "/v1/bancada?uf=PB&casa=assembleia", "/v1/bancada")
            .forEach { assertEquals(400, (route(it) as FixtureResponse.Erro).status, it) }
        assertEquals("parametro_invalido", (route("/v1/bancada?uf=PB") as FixtureResponse.Erro).codigo)
    }

    @Test
    fun `busca normaliza o termo e cai em busca__vazio`() {
        assertEquals(FixtureResponse.Json("busca_ana.json", alternativa = "busca__vazio.json"), route("/v1/busca?q=Ana"))
        assertEquals(FixtureResponse.Json("busca_lucia.json", alternativa = "busca__vazio.json"), route("/v1/busca?q=L%C3%BAcia"))
        assertEquals(FixtureResponse.Json("busca_paraiba.json", alternativa = "busca__vazio.json"), route("/v1/busca?q=%20Para%C3%ADba%20"))
        assertEquals("lucia_farias", FixtureRouter.normalizarTermo("  Lúcia   Farias "))
        assertEquals(FixtureResponse.Json("busca__vazio.json"), route("/v1/busca?q=..%2Fpessoa_cam-1001"))
    }

    @Test
    fun `busca com menos de 2 caracteres responde 400`() {
        assertEquals(400, (route("/v1/busca?q=a") as FixtureResponse.Erro).status)
        assertEquals(400, (route("/v1/busca?q=%20a%20") as FixtureResponse.Erro).status)
        assertEquals(400, (route("/v1/busca") as FixtureResponse.Erro).status)
    }

    @Test
    fun `todos os arquivos do Explorar existem`() {
        listOf(
            "bancada_PB_camara_p1.json", "bancada_PB_camara_p2.json", "bancada_PB_senado_p1.json",
            "bancada_PE_camara_p1.json", "bancada_PE_senado_p1.json", FixtureRouter.BUSCA_VAZIA,
        ).forEach { assertTrue(Fixtures.readOrNull(it) != null, it) }
        listOf("ana", "farias", "pex", "pernambuco", "lucia", "paraiba").forEach {
            assertTrue(Fixtures.readOrNull("busca_$it.json") != null, it)
        }
    }

    // --- Pela pilha real ---

    @Serializable
    data class BancadaEco(val uf: String, val casa: String, val total: Int, val itens: List<JsonObject>, val proximo_cursor: String? = null)

    @Serializable
    data class BuscaEco(val itens: List<JsonObject>)

    private val client = HTTPClient.create(
        HTTPClientConfig(
            baseUrl = base,
            userAgent = "teste",
            retryPolicy = null,
            extraInterceptors = listOf(FixtureInterceptor(FixtureSource { Fixtures.readOrNull(it) }, FixtureSettings(), RecordingSleeper())),
        ),
    )

    private fun bancada(uf: String, casa: String, cursor: String? = null) =
        HttpEndpoint("/v1/bancada", BancadaEco.serializer(), query = mapOf("uf" to uf, "casa" to casa, "cursor" to cursor))

    @Test
    fun `serve a bancada paginada e a UF sem arquivo vazia`() = runBlocking {
        val p1 = client.send(bancada("PB", "camara"))
        assertEquals(12, p1.total)
        assertEquals(8, p1.itens.size)
        val p2 = client.send(bancada("PB", "camara", p1.proximo_cursor))
        assertEquals(4, p2.itens.size)
        assertEquals(null, p2.proximo_cursor)

        val sp = client.send(bancada("SP", "senado"))
        assertEquals(BancadaEco("SP", "senado", 0, emptyList(), null), sp)

        val erro = assertThrows<NetworkError.Http> { client.send(bancada("XX", "camara")) }
        assertEquals(400, erro.status)
        assertEquals("parametro_invalido", erro.apiError?.codigo)
    }

    @Test
    fun `serve a busca e o vazio`() = runBlocking {
        val busca = { q: String -> HttpEndpoint("/v1/busca", BuscaEco.serializer(), query = mapOf("q" to q)) }
        assertEquals(2, client.send(busca("Farias")).itens.size)
        assertEquals(0, client.send(busca("fulano")).itens.size)
        assertEquals(400, assertThrows<NetworkError.Http> { client.send(busca("a")) }.status)
    }
}
