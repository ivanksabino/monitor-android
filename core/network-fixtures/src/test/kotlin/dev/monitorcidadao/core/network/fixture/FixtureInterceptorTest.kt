package dev.monitorcidadao.core.network.fixture

import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.core.network.HTTPClientConfig
import dev.monitorcidadao.core.network.HttpEndpoint
import dev.monitorcidadao.core.network.HttpMethod
import dev.monitorcidadao.core.network.NetworkError
import dev.monitorcidadao.core.network.interceptor.RetryPolicy
import dev.monitorcidadao.core.testing.Fixtures
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.time.Duration.Companion.milliseconds

class FixtureInterceptorTest {
    private val base = "https://api.monitorcidadao.invalid"

    @Nested
    inner class Rotas {
        private fun route(method: String, path: String) = FixtureRouter.route(method, "$base$path".toHttpUrl())

        @Test
        fun `rotas do api md`() {
            assertEquals(FixtureResponse.Json("seguindo.json"), route("GET", "/v1/seguindo"))
            assertEquals(FixtureResponse.Json("pessoa_cam-1001.json"), route("GET", "/v1/pessoas/cam-1001"))
            assertEquals(FixtureResponse.Json("posts_cam-1001_p1.json"), route("GET", "/v1/pessoas/cam-1001/posts"))
            assertEquals(FixtureResponse.Json("posts_sen-2001_p3.json"), route("GET", "/v1/pessoas/sen-2001/posts?cursor=p3"))
            assertEquals(FixtureResponse.NoContent, route("POST", "/v1/seguindo/cam-1001"))
            assertEquals(FixtureResponse.NoContent, route("DELETE", "/v1/seguindo/cam-1001"))
            assertEquals(FixtureResponse.NotFound, route("GET", "/v2/qualquer"))
            // D-32: cursor fora do formato pN não cai na página 1.
            assertEquals(FixtureResponse.NotFound, route("GET", "/v1/pessoas/cam-1001/posts?cursor=abc"))
            assertEquals(FixtureResponse.NotFound, route("GET", "/v1/pessoas/cam-1001/posts?cursor=p2x"))
            assertEquals(FixtureResponse.NotFound, route("PUT", "/v1/seguindo/cam-1001"))
        }

        @Test
        fun `rota da secao Dinheiro e suas variantes`() {
            assertEquals(FixtureResponse.Json("dinheiro_cam-1001.json"), route("GET", "/v1/pessoas/cam-1001/dinheiro"))
            assertEquals(
                FixtureResponse.Json("dinheiro_cam-1001_vazio.json", alternativa = "dinheiro_cam-1001.json"),
                FixtureRouter.route("GET", "$base/v1/pessoas/cam-1001/dinheiro".toHttpUrl(), VarianteDinheiro.Vazio),
            )
            assertEquals(
                FixtureResponse.Json("dinheiro_cam-1001_parcial.json", alternativa = "dinheiro_cam-1001.json"),
                FixtureRouter.route("GET", "$base/v1/pessoas/cam-1001/dinheiro".toHttpUrl(), VarianteDinheiro.Parcial),
            )
            assertEquals(
                FixtureResponse.Json("dinheiro_sen-2001.json"),
                FixtureRouter.route("GET", "$base/v1/pessoas/sen-2001/dinheiro".toHttpUrl(), VarianteDinheiro.Falha1),
            )
            assertEquals(FixtureResponse.NotFound, route("POST", "/v1/pessoas/cam-1001/dinheiro"))
            assertEquals(FixtureResponse.NotFound, route("GET", "/v1/pessoas/cam-1001/dinheiro/2027"))
            assertTrue(FixtureRouter.isDinheiro("GET", "$base/v1/pessoas/cam-1001/dinheiro".toHttpUrl()))
            assertFalse(FixtureRouter.isDinheiro("GET", "$base/v1/pessoas/cam-1001".toHttpUrl()))
        }

        @Test
        fun `chave fixtures_dinheiro com os valores do iOS`() {
            assertEquals(VarianteDinheiro.Vazio, VarianteDinheiro.de("vazio"))
            assertEquals(VarianteDinheiro.Parcial, VarianteDinheiro.de("parcial"))
            assertEquals(VarianteDinheiro.Falha1, VarianteDinheiro.de("falha_1"))
            assertNull(VarianteDinheiro.de("outra"))
            assertNull(VarianteDinheiro.de(null))
        }

        @Test
        fun `todo arquivo apontado pelas rotas existe nas fixtures`() {
            assertTrue(Fixtures.readOrNull("dinheiro_cam-1001_vazio.json") != null)
            assertTrue(Fixtures.readOrNull("dinheiro_cam-1001_parcial.json") != null)
            listOf("cam-1001", "cam-1002", "sen-2001").forEach { id ->
                listOf("pessoa_$id.json", "dinheiro_$id.json", "posts_${id}_p1.json", "posts_${id}_p2.json", "posts_${id}_p3.json")
                    .forEach { assertTrue(Fixtures.readOrNull(it) != null, "fixture $it") }
            }
        }
    }

    @Serializable
    data class Pagina(val itens: List<JsonObject>, val proximo_cursor: String? = null)

    private val latencySleeper = RecordingSleeper()
    private val retrySleeper = RecordingSleeper()
    private val settings = FixtureSettings()

    private fun client(retry: RetryPolicy? = RetryPolicy()) = HTTPClient.create(
        HTTPClientConfig(
            baseUrl = base,
            userAgent = "teste",
            retryPolicy = retry,
            retrySleeper = retrySleeper,
            extraInterceptors = listOf(
                FixtureInterceptor(FixtureSource { Fixtures.readOrNull(it) }, settings, latencySleeper, kotlin.random.Random(1)),
            ),
        ),
    )

    @Test
    fun `serve as paginas pela pilha real com latencia`() = runBlocking {
        val endpoint = { cursor: String? ->
            HttpEndpoint("/v1/pessoas/cam-1001/posts", Pagina.serializer(), query = mapOf("cursor" to cursor))
        }
        val client = client()
        val p1 = client.send(endpoint(null))
        val p2 = client.send(endpoint(p1.proximo_cursor))
        val p3 = client.send(endpoint(p2.proximo_cursor))

        assertEquals(listOf("p2", "p3", null), listOf(p1.proximo_cursor, p2.proximo_cursor, p3.proximo_cursor))
        assertEquals(3, latencySleeper.sleeps.size)
        assertTrue(latencySleeper.sleeps.all { it in 400.milliseconds..900.milliseconds })
    }

    @Serializable
    data class DinheiroEco(val pessoa_id: String, val cota: JsonObject, val emendas: JsonObject? = null)

    private fun dinheiroEndpoint(id: String) = HttpEndpoint("/v1/pessoas/$id/dinheiro", DinheiroEco.serializer())

    @Test
    fun `serve a secao Dinheiro`() = runBlocking {
        val resposta = client().send(dinheiroEndpoint("sen-2001"))
        assertEquals("sen-2001", resposta.pessoa_id)
    }

    @Test
    fun `variante vazio serve o arquivo _vazio e cai no normal quando ele nao existe`() = runBlocking {
        settings.dinheiro = VarianteDinheiro.Vazio
        val vazio = client().send(dinheiroEndpoint("cam-1001"))
        assertEquals("[]", vazio.cota["meses"].toString())
        val semVariante = client().send(dinheiroEndpoint("cam-1002"))
        assertTrue(semVariante.cota["meses"].toString().contains("2027-10"))
    }

    @Test
    fun `variante parcial serve o arquivo _parcial e cai no normal quando ele nao existe`() = runBlocking {
        settings.dinheiro = VarianteDinheiro.Parcial
        val parcial = client().send(dinheiroEndpoint("cam-1001"))
        assertNull(parcial.emendas)
        assertTrue(parcial.cota["fornecedores"].toString().contains("cpf"))
        val normal = client().send(dinheiroEndpoint("cam-1002"))
        assertTrue(normal.emendas != null)
    }

    @Test
    fun `falha_1 derruba so a primeira chamada da rota, com as novas tentativas dela`() = runBlocking {
        settings.dinheiro = VarianteDinheiro.Falha1
        val client = client()
        // As outras rotas não são afetadas.
        assertEquals("cam-1002", client.send(HttpEndpoint("/v1/pessoas/cam-1002", PessoaEco.serializer())).id)
        val error = assertThrows<NetworkError.Http> { client.send(dinheiroEndpoint("cam-1002")) }
        assertEquals(503, error.status)
        assertEquals(2, retrySleeper.sleeps.size, "o retry automático tentou de novo e falhou junto")
        assertEquals("cam-1002", client.send(dinheiroEndpoint("cam-1002")).pessoa_id)
        assertEquals("cam-1001", client.send(dinheiroEndpoint("cam-1001")).pessoa_id)
    }

    @Serializable
    data class PessoaEco(val id: String)

    @Test
    fun `seguir responde 204`() = runBlocking {
        client().send(semCorpo("/v1/seguindo/cam-1001", HttpMethod.POST))
    }

    @Test
    fun `fail=1 responde 503 com corpo de erro`() = runBlocking {
        val error = assertThrows<NetworkError.Http> {
            client().send(HttpEndpoint("/v1/seguindo/cam-1001", kotlinx.serialization.serializer<Unit>(), HttpMethod.POST, query = mapOf("fail" to "1")))
        }
        assertEquals(503, error.status)
        assertEquals("indisponivel", error.apiError?.codigo)
        assertTrue(retrySleeper.sleeps.isEmpty(), "POST não repete")
    }

    @Test
    fun `modo falha passa pelo retry de verdade em GET`() = runBlocking {
        settings.failureMode = true
        val error = assertThrows<NetworkError.Http> { client().send(ecoEndpoint("/v1/seguindo")) }
        assertEquals(503, error.status)
        assertEquals(2, retrySleeper.sleeps.size)
        assertEquals(3, latencySleeper.sleeps.size)
    }

    @Test
    fun `pessoa inexistente responde 404`() = runBlocking {
        val error = assertThrows<NetworkError.Http> { client(retry = null).send(ecoEndpoint("/v1/pessoas/nao-existe")) }
        assertEquals(404, error.status)
        assertEquals("nao_encontrado", error.apiError?.codigo)
    }

    @Test
    fun `fixtures desligadas seguem para a rede sem latencia artificial`() = runBlocking {
        settings.enabled = false
        val error = assertThrows<NetworkError> { client(retry = null).send(ecoEndpoint("/v1/seguindo")) }
        assertTrue(error !is NetworkError.Http, "não respondeu fixture: foi à rede ($error)")
        assertTrue(latencySleeper.sleeps.isEmpty())
    }
}
