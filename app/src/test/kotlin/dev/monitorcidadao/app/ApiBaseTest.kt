package dev.monitorcidadao.app

import dev.monitorcidadao.core.featureflags.LocalFeatureFlags
import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.data.api.Endpoints
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** D-40: `api_base` troca as fixtures pela API real, na pilha de rede do app (servidor de mentira no lugar do backend). */
@RunWith(RobolectricTestRunner::class)
class ApiBaseTest {
    private val server = MockWebServer()
    private val rede = BuildNetwork(RuntimeEnvironment.getApplication(), LocalFeatureFlags())
    private val http = HTTPClient.create(appHttpClientConfig("teste", null, rede.interceptors))

    @Before
    fun setUp() {
        server.start()
        rede.aplicar(ExtrasDeDebug(fixturesLatenciaMs = 0))
    }

    @After
    fun tearDown() = server.close()

    private suspend fun pessoa() = http.send(Endpoints.pessoa("cam-1001"))

    private fun responder() = server.enqueue(MockResponse.Builder().body(PESSOA).build())

    @Test
    fun `com api_base a rota vai para a URL e responde sem os numeros`() = runTest {
        responder()
        rede.aplicar(ExtrasDeDebug(apiBase = server.url("/").toString()))

        val p = pessoa()

        assertEquals("Fulana da API", p.nome)
        assertNull(p.resumo)
        assertNull(p.numeros)
        assertNull(p.mandato.numero)
        assertEquals("/v1/pessoas/cam-1001", server.takeRequest().target)
    }

    @Test
    fun `caminho da base e query da rota sao mantidos`() = runTest {
        server.enqueue(MockResponse.Builder().body("""{"itens":[],"proximo_cursor":null}""").build())
        rede.aplicar(ExtrasDeDebug(apiBase = server.url("/api").toString()))

        http.send(Endpoints.postsDaPessoa("cam-1001", cursor = "a b"))

        assertEquals("/api/v1/pessoas/cam-1001/posts?cursor=a%20b", server.takeRequest().target)
    }

    /** A chave vence as outras das fixtures, na ordem que vierem. */
    @Test
    fun `api_base continua valendo com as chaves das fixtures`() = runTest {
        responder()
        rede.aplicar(ExtrasDeDebug(apiBase = server.url("/").toString()))
        rede.aplicar(ExtrasDeDebug(fixtures = true, fixturesFalha = true))

        assertEquals("Fulana da API", pessoa().nome)
    }

    @Test
    fun `sem a chave, ou com URL invalida, respondem as fixtures`() = runTest {
        assertNotNull(pessoa().resumo)
        rede.aplicar(ExtrasDeDebug(apiBase = "isto nao e url"))
        assertNotNull(pessoa().resumo)
        assertEquals(0, server.requestCount)
    }

    /** HTTP sem TLS só nos três hosts do contrato; o manifest principal (o do Release) não libera nada. */
    @Test
    fun `texto claro so nos hosts locais e so no manifest de debug`() {
        val permitidos = mutableListOf<String>()
        val base = mutableListOf<String>()
        RuntimeEnvironment.getApplication().resources.getXml(R.xml.network_security_config_debug).use { xml ->
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType != XmlPullParser.START_TAG) continue
                when (xml.name) {
                    "base-config" -> base += xml.getAttributeValue(null, "cleartextTrafficPermitted")
                    "domain" -> {
                        assertEquals("false", xml.getAttributeValue(null, "includeSubdomains"))
                        permitidos += xml.nextText()
                    }
                }
            }
        }
        assertEquals(listOf("false"), base)
        assertEquals(listOf("localhost", "127.0.0.1", "10.0.2.2"), permitidos)

        val principal = File("src/main/AndroidManifest.xml").readText()
        assertFalse(principal.contains("networkSecurityConfig") || principal.contains("usesCleartextTraffic"))
        assertFalse("Release sem manifest próprio", File("src/release/AndroidManifest.xml").exists())
    }

    private companion object {
        /** Forma da resposta real de hoje: sem `resumo`, `numeros` nem `mandato.numero` (D-39). */
        const val PESSOA = """{"id":"cam-1001","nome":"Fulana da API","cargo":"deputada_federal","partido":"PEX","uf":"PB",
            "iniciais":"FA","em_exercicio":true,"mandato":{"inicio":2027,"fim":2031},"atualizado_em":"2027-03-12T18:40:00-03:00"}"""
    }
}
