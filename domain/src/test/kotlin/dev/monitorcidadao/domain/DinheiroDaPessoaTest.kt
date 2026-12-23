package dev.monitorcidadao.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class DinheiroDaPessoaTest {
    @Test
    fun `AnoMes le e escreve AAAA-MM e ordena no tempo`() {
        assertEquals(AnoMes(2027, 3), AnoMes.de("2027-03"))
        assertEquals("2027-03", AnoMes(2027, 3).texto)
        assertNull(AnoMes.de("2027-13"))
        assertNull(AnoMes.de("2027-3"))
        assertNull(AnoMes.de("março"))
        assertTrue(AnoMes(2026, 12) < AnoMes(2027, 1))
    }

    @Test
    fun `casa e frequencia desconhecidas nao quebram`() {
        assertEquals(Casa.Senado, Casa.from("senado"))
        assertEquals(Casa.Camara, Casa.from("assembleia"))
        assertEquals(FonteDado.Frequencia.PorEleicao, FonteDado.Frequencia.de("por_eleicao"))
        assertEquals(FonteDado.Frequencia.Desconhecida("mensal"), FonteDado.Frequencia.de("mensal"))
    }

    @Test
    fun `vazio so quando os tres blocos estao vazios`() {
        val vazio = dinheiro(meses = emptyList(), empenhadas = 0, declaracoes = emptyList())
        assertTrue(vazio.vazio)
        assertFalse(dinheiro(meses = emptyList(), empenhadas = 1, declaracoes = emptyList()).vazio)
        val comMes = dinheiro(meses = listOf(MesCota(AnoMes(2027, 1), Dinheiro(10), null, null)), empenhadas = 0, declaracoes = emptyList())
        assertFalse(comMes.vazio)
        assertEquals(Dinheiro(10), comMes.cota?.mes(AnoMes(2027, 1))?.valor)
    }

    /** D-41: ausente (`null`) não é vazio, mas sem nenhum dado a seção inteira fica vazia. */
    @Test
    fun `vazio com os tres ausentes ou com a mistura de ausentes e vazios`() {
        val semDado = dinheiro(meses = emptyList(), empenhadas = 0, declaracoes = emptyList())
        assertTrue(semDado.copy(cota = null, emendas = null, patrimonio = null).vazio)
        assertTrue(semDado.copy(cota = null).vazio)
        assertTrue(semDado.copy(emendas = null, patrimonio = null).vazio)
    }

    @Test
    fun `um bloco com dado basta para nao ser vazio, com os outros ausentes`() {
        val cheio = dinheiro(
            meses = listOf(MesCota(AnoMes(2027, 1), Dinheiro(10), null, null)),
            empenhadas = 1,
            declaracoes = listOf(DeclaracaoBens(2026, Dinheiro(0))),
        )
        assertFalse(cheio.copy(emendas = null, patrimonio = null).vazio)
        assertFalse(cheio.copy(cota = null, patrimonio = null).vazio)
        assertFalse(cheio.copy(cota = null, emendas = null).vazio)
    }

    @Test
    fun `fontes so do que cobre bloco presente, e a de cobertura desconhecida fica`() {
        val data = OffsetDateTime.parse("2027-11-19T06:00:00-03:00")
        val fontes = listOf("cota", "emendas", "patrimonio", "outra").map { FonteDado(it, it, FonteDado.Frequencia.Semanal, data) }
        val d = dinheiro(meses = emptyList(), empenhadas = 0, declaracoes = emptyList()).copy(fontes = fontes)

        assertEquals(listOf("cota", "emendas", "patrimonio", "outra"), d.fontesDosBlocos.map { it.cobre })
        assertEquals(listOf("cota", "patrimonio", "outra"), d.copy(emendas = null).fontesDosBlocos.map { it.cobre })
        assertEquals(listOf("emendas", "outra"), d.copy(cota = null, patrimonio = null).fontesDosBlocos.map { it.cobre })
    }

    private fun dinheiro(meses: List<MesCota>, empenhadas: Long, declaracoes: List<DeclaracaoBens>) = DinheiroDaPessoa(
        pessoaId = PessoaId("cam-1001"),
        ano = 2027,
        casa = Casa.Camara,
        cota = Cota(Dinheiro(0), Dinheiro(0), meses, emptyList(), emptyList(), 0, null),
        emendas = Emendas(Dinheiro(empenhadas), Dinheiro(0), 0, emptyList(), null),
        patrimonio = PatrimonioDeclarado(declaracoes, null),
        fontes = emptyList(),
        atualizadoEm = OffsetDateTime.parse("2027-11-19T06:00:00-03:00"),
    )
}
