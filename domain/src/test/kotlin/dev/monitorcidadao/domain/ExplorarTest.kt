package dev.monitorcidadao.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ExplorarTest {
    @Test
    fun `27 UFs pela sigla do contrato e Paraiba como padrao`() {
        assertEquals(27, UF.entries.size)
        assertEquals(UF.PB, UF.PADRAO)
        assertEquals(UF.PE, UF.from("PE"))
        assertEquals("PB", UF.PB.sigla)
    }

    @Test
    fun `sigla so em maiusculas e desconhecida vira nulo`() {
        assertNull(UF.from("pb"))
        assertNull(UF.from("XX"))
        assertNull(UF.from(""))
    }

    @Test
    fun `pessoa listada expoe o id do resumo`() {
        val resumo = PessoaResumo(PessoaId("cam-1001"), "Ana Ribeiro", Cargo.DeputadaFederal, "PEX", "PB", "AR")
        assertEquals(PessoaId("cam-1001"), PessoaComPresenca(resumo, null).id)
    }
}
