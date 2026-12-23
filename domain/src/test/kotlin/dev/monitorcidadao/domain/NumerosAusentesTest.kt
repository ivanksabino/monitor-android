package dev.monitorcidadao.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-39: o que conta como número em cada segmento do Perfil. */
class NumerosAusentesTest {
    private val zero = Dinheiro(0)

    @Test
    fun `sem nada, ou so com ano e fontes, nao ha numero`() {
        assertFalse(ResumoMandato().temNumero)
        assertFalse(ResumoMandato(ano = 2027).temNumero)
        assertFalse(NumerosMandato().temNumero)
        assertFalse(NumerosMandato(fontes = listOf("TSE")).temNumero)
    }

    @Test
    fun `zero do servidor e numero`() {
        assertTrue(ResumoMandato(presencaPct = 0).temNumero)
        assertTrue(ResumoMandato(projetosApresentados = 0).temNumero)
        assertTrue(ResumoMandato(cota = zero).temNumero)
        assertTrue(ResumoMandato(emendasEmpenhadas = zero).temNumero)
        assertTrue(NumerosMandato(cota = zero).temNumero)
        assertTrue(NumerosMandato(emendasPagas = zero).temNumero)
        assertTrue(NumerosMandato(patrimonioTse = Patrimonio(2026, zero)).temNumero)
        assertTrue(NumerosMandato(votouComPartidoPct = 0).temNumero)
    }

    @Test
    fun `presenca sozinha e numero mas nao e linha`() {
        val n = NumerosMandato(presencaUltimas = listOf(false, true))
        assertTrue(n.temNumero)
        assertFalse(n.temLinha)
        assertEquals(1, n.presencas)
        assertEquals(listOf(1), n.faltas)
    }

    /** As empenhadas só completam a linha das pagas: sozinhas não têm onde aparecer. */
    @Test
    fun `emendas empenhadas sem as pagas nao contam em numeros`() {
        assertFalse(NumerosMandato(emendasEmpenhadas = Dinheiro(840_000_000)).temNumero)
    }
}
