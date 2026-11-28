package dev.monitorcidadao.core.network

import dev.monitorcidadao.core.network.interceptor.LoggingInterceptor
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** O termo da busca do Explorar (`q`) nunca vai para o log (03-explorar.md, api.md § Explorar). */
class LoggingInterceptorTest {
    @Test
    fun `mascara o valor de q e mantem o resto da URL`() {
        val url = "https://api.monitorcidadao.invalid/v1/busca?q=ana%20ribeiro&x=1".toHttpUrl()
        assertEquals("https://api.monitorcidadao.invalid/v1/busca?q=***&x=1", LoggingInterceptor.paraLog(url))
        val semQ = "https://api.monitorcidadao.invalid/v1/bancada?uf=PB&casa=camara".toHttpUrl()
        assertEquals(semQ.toString(), LoggingInterceptor.paraLog(semQ))
    }

    @Test
    fun `nenhuma linha do log de uma chamada real leva o termo`() {
        val linhas = mutableListOf<String>()
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().code(200).body("{}").build())
            server.start()
            val client = OkHttpClient.Builder().addInterceptor(LoggingInterceptor(linhas::add)).build()
            client.newCall(Request.Builder().url(server.url("/v1/busca?q=farias")).build()).execute().close()
        }
        assertEquals(2, linhas.size)
        assertTrue(linhas.all { "q=***" in it })
        assertFalse(linhas.any { "farias" in it })
    }
}
