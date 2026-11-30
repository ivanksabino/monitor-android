package dev.monitorcidadao.domain

import dev.monitorcidadao.core.testing.AmostrasEntenda
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** 04-entenda.md / api.md § Entenda: valores do contrato e esfera guardada só na sessão. */
class EntendaTest {
    @Test
    fun `valores do contrato e desconhecido vira null`() {
        assertEquals(listOf("federal", "estadual", "municipal"), Esfera.entries.map { it.valorApi })
        assertEquals(listOf("executivo", "legislativo", "judiciario"), Poder.entries.map { it.valorApi })
        assertEquals(listOf("faz", "nao_faz", "deve", "voce_pode"), TipoBlocoEntenda.entries.map { it.valorApi })
        assertEquals(Esfera.Estadual, Esfera.de("estadual"))
        assertNull(Esfera.de("distrital"))
        assertNull(Poder.de("moderador"))
        assertNull(TipoBlocoEntenda.de("curiosidade"))
        assertNull(DestinoEntenda.de("perfil"))
    }

    @Test
    fun `esfera da sessao comeca em Federal e guarda a escolha`() {
        val sessao = EsferaDaSessao()
        assertEquals(Esfera.Federal, sessao.atual.value)
        sessao.escolher(Esfera.Municipal)
        assertEquals(Esfera.Municipal, sessao.atual.value)
    }

    @Test
    fun `conteudo acha a esfera pedida`() {
        val c = AmostrasEntenda.conteudo(listOf(AmostrasEntenda.federal))
        assertEquals("Brasil", c.esfera(Esfera.Federal)?.onde)
        assertNull(c.esfera(Esfera.Municipal))
    }
}
