package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.data.api.dto.BancadaDto
import dev.monitorcidadao.data.api.dto.PessoaComPresencaDto
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.UF
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class ExplorarMapeamentoTest {
    private fun item(id: String = "cam-1001", cargo: String = "deputada_federal", presenca: Int? = 92) =
        PessoaComPresencaDto(id, "Ana Ribeiro", cargo, "PEX", "PB", "AR", presenca)

    @Test
    fun `item com presenca, sem presenca e fora de 0 a 100`() {
        val ana = item().paraDominioOuNull()!!
        assertEquals(Cargo.DeputadaFederal, ana.pessoa.cargo)
        assertEquals(92, ana.presencaPct)
        assertNull(item(presenca = null).paraDominioOuNull()!!.presencaPct)
        assertNull(item(presenca = 140).paraDominioOuNull()!!.presencaPct)
    }

    @Test
    fun `cargo desconhecido ou id vazio sao pulados`() {
        assertNull(item(cargo = "vereador").paraDominioOuNull())
        assertNull(item(id = " ").paraDominioOuNull())
    }

    @Test
    fun `bancada usa UF e casa do pedido, total nunca menor que os itens e data opcional`() {
        val dto = BancadaDto("??", "??", total = 1, itens = listOf(item(), item("cam-1002"), item("x", cargo = "vereador")), atualizadoEm = "2027-03-12T18:40:00-03:00")
        val b = dto.paraDominio(UF.PE, Casa.Senado)
        assertEquals(UF.PE, b.uf)
        assertEquals(Casa.Senado, b.casa)
        assertEquals(2, b.total)
        assertEquals(OffsetDateTime.parse("2027-03-12T18:40:00-03:00"), b.atualizadoEm)
        assertNull(dto.copy(atualizadoEm = "ontem").paraDominio(UF.PE, Casa.Senado).atualizadoEm)
    }

    @Test
    fun `ida e volta pelo banco`() {
        val dto = BancadaDto("PB", "camara", 12, listOf(item(), item("cam-1002", presenca = null)), "p2", "2027-03-12T18:40:00-03:00")
        val linha = dto.paraEntidade(UF.PB, Casa.Camara, salvoEm = 7L)
        assertEquals("PB", linha.uf)
        assertEquals("camara", linha.casa)
        assertEquals(dto.paraDominio(UF.PB, Casa.Camara), linha.paraDominioOuNull())
        assertNull(linha.copy(uf = "XX").paraDominioOuNull())
        assertNull(linha.copy(casa = "assembleia").paraDominioOuNull())
    }
}
