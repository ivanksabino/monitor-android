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

/** Rotas do Entenda nas fixtures (api.md § Entenda): `/v1/entenda` e `/v1/entenda/leituras/{id}`. */
class FixtureEntendaTest {
    private val base = "https://api.monitorcidadao.invalid"

    private fun route(path: String) = FixtureRouter.route("GET", "$base$path".toHttpUrl())

    @Test
    fun `entenda e leituras por arquivo, id inseguro ou outro metodo e 404`() {
        assertEquals(FixtureResponse.Json("entenda.json"), route("/v1/entenda"))
        assertEquals(FixtureResponse.Json("entenda.json"), route("/v1/entenda/"))
        assertEquals(FixtureResponse.Json("leitura_quem-resolve.json"), route("/v1/entenda/leituras/quem-resolve"))
        assertEquals(FixtureResponse.NotFound, route("/v1/entenda/leituras/..%2Fpessoa_cam-1001"))
        assertEquals(FixtureResponse.NotFound, route("/v1/entenda/leituras"))
        assertEquals(FixtureResponse.NotFound, FixtureRouter.route("POST", "$base/v1/entenda".toHttpUrl()))
    }

    @Test
    fun `todos os arquivos do Entenda existem`() {
        listOf("entenda.json", "leitura_direitos-e-deveres.json", "leitura_lei-de-acesso.json", "leitura_quem-resolve.json")
            .forEach { assertTrue(Fixtures.readOrNull(it) != null, it) }
    }

    @Serializable
    data class EntendaEco(val esferas: List<JsonObject>, val leituras: List<JsonObject>)

    @Serializable
    data class LeituraEco(val titulo: String)

    private val client = HTTPClient.create(
        HTTPClientConfig(
            baseUrl = base,
            userAgent = "teste",
            retryPolicy = null,
            extraInterceptors = listOf(FixtureInterceptor(FixtureSource { Fixtures.readOrNull(it) }, FixtureSettings(), RecordingSleeper())),
        ),
    )

    @Test
    fun `serve o Entenda, a leitura e 404 para leitura que nao existe`() = runBlocking {
        val e = client.send(HttpEndpoint("/v1/entenda", EntendaEco.serializer()))
        assertEquals(3, e.esferas.size)
        assertEquals(3, e.leituras.size)
        assertEquals("Quem resolve? Do buraco na rua ao INSS", client.send(HttpEndpoint("/v1/entenda/leituras/quem-resolve", LeituraEco.serializer())).titulo)
        val erro = assertThrows<NetworkError.Http> { client.send(HttpEndpoint("/v1/entenda/leituras/nao-existe", LeituraEco.serializer())) }
        assertEquals(404, erro.status)
    }
}
