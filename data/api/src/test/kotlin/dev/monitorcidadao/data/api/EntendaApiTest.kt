package dev.monitorcidadao.data.api

import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.core.network.Priority
import dev.monitorcidadao.core.testing.Fixtures
import dev.monitorcidadao.data.api.dto.EntendaDto
import dev.monitorcidadao.data.api.dto.LeituraDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** DTOs e endpoints do Entenda (api.md § Entenda) contra as fixtures do contrato. */
class EntendaApiTest {
    private inline fun <reified T> decode(nome: String): T = NetworkJson.decodeFromString(Fixtures.read(nome))

    @Test
    fun `entenda decodifica as 3 esferas, os poderes, o mito e as leituras`() {
        val e = decode<EntendaDto>("entenda.json")
        assertEquals(listOf("federal", "estadual", "municipal"), e.esferas.map { it.esfera })
        assertEquals("Brasil", e.esferas[0].onde)
        assertNull(e.esferas[1].onde)
        assertTrue(e.esferas.all { it.poderes.size == 3 && it.mito != null })
        val legislativo = e.esferas[0].poderes[1]
        assertEquals("explorar", legislativo.link?.destino)
        val judiciarioMunicipal = e.esferas[2].poderes[2]
        assertEquals(false, judiciarioMunicipal.existe)
        assertEquals(listOf("faz", "voce_pode"), judiciarioMunicipal.blocos.map { it.tipo })
        assertEquals(listOf("direitos-e-deveres", "lei-de-acesso", "quem-resolve"), e.leituras.map { it.id })
    }

    @Test
    fun `as 3 leituras decodificam com titulo, blocos e fontes`() {
        listOf("direitos-e-deveres", "lei-de-acesso", "quem-resolve").forEach { id ->
            val l = decode<LeituraDto>("leitura_$id.json")
            assertTrue(l.titulo.isNotBlank(), id)
            assertTrue(l.blocos.isNotEmpty(), id)
            assertTrue(l.fontes.all { it.url.startsWith("https://") }, id)
        }
    }

    @Test
    fun `endpoints do Entenda com a prioridade da tela e id codificado`() {
        assertEquals("/v1/entenda", Endpoints.entenda().path)
        assertEquals(Priority.Alta, Endpoints.entenda().priority)
        assertEquals("/v1/entenda/leituras/quem-resolve", Endpoints.leitura("quem-resolve").path)
        assertEquals("/v1/entenda/leituras/a%2Fb", Endpoints.leitura("a/b").path)
    }
}
