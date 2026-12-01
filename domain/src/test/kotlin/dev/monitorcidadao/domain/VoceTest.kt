package dev.monitorcidadao.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 05-voce.md: valores guardados, padrões de fábrica e o tema vencendo o aparelho (D-37). */
class VoceTest {
    @Test
    fun `chaves do contrato e valor desconhecido do tema volta ao automatico`() {
        assertEquals(listOf("auto", "claro", "escuro"), Tema.entries.map { it.chave })
        assertEquals(listOf("votos", "gastos", "resumo"), Notificacao.entries.map { it.chave })
        assertEquals(Tema.Escuro, Tema.de("escuro"))
        assertEquals(Tema.Auto, Tema.de("sepia"))
        assertEquals(Tema.Auto, Tema.de(null))
    }

    @Test
    fun `padroes de fabrica votos e gastos ligados, resumo e modo dados desligados, tema automatico`() {
        val p = PreferenciasDoAparelho()
        assertTrue(p.notificacao(Notificacao.Votos))
        assertTrue(p.notificacao(Notificacao.Gastos))
        assertFalse(p.notificacao(Notificacao.Resumo))
        assertFalse(p.modoDados)
        assertEquals(Tema.Auto, p.tema)
        assertTrue(PreferenciasDoAparelho(notificacoes = emptyMap()).notificacao(Notificacao.Votos))
    }

    @Test
    fun `claro e escuro vencem o aparelho e automatico segue`() {
        assertTrue(Tema.Auto.escuro(aparelhoEscuro = true))
        assertFalse(Tema.Auto.escuro(aparelhoEscuro = false))
        assertFalse(Tema.Claro.escuro(aparelhoEscuro = true))
        assertTrue(Tema.Escuro.escuro(aparelhoEscuro = false))
    }
}
