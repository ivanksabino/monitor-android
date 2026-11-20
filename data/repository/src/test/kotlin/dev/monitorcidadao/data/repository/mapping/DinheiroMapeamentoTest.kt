package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.core.database.entity.DinheiroEntity
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.core.testing.AmostrasDinheiro
import dev.monitorcidadao.core.testing.Fixtures
import dev.monitorcidadao.data.api.dto.DinheiroDto
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.PessoaId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** Fixtures de dinheiro → domínio, e ida e volta pela coluna JSON do banco. */
class DinheiroMapeamentoTest {
    private fun dto(arquivo: String): DinheiroDto = NetworkJson.decodeFromString(DinheiroDto.serializer(), Fixtures.read(arquivo))

    @Test
    fun `Ana com os numeros do design`() {
        val d = dto("dinheiro_cam-1001.json").paraDominio()

        // Os mesmos dados que a amostra de teste usa nos ViewModels e telas.
        assertEquals(AmostrasDinheiro.dinheiro(), d)
        assertEquals(PessoaId("cam-1001"), d.pessoaId)
        assertEquals(Casa.Camara, d.casa)
        assertEquals(AnoMes(2027, 10), d.cota.meses.last().mes)
        assertEquals(Dinheiro(1_421_136), d.cota.mes(AnoMes(2027, 3))?.valor)
        assertNull(d.cota.mes(AnoMes(2027, 2))?.nota)
        assertEquals(FonteDado.Frequencia.PorEleicao, d.fontes.last().frequencia)
    }

    @ParameterizedTest
    @ValueSource(strings = ["dinheiro_cam-1001.json", "dinheiro_cam-1002.json", "dinheiro_sen-2001.json", "dinheiro_cam-1001_vazio.json"])
    fun `todas as fixtures mapeiam e voltam iguais pelo banco`(arquivo: String) {
        val original = dto(arquivo)
        val entidade = original.paraEntidade()

        assertEquals(original.pessoaId, entidade.pessoaId)
        assertEquals("2027-11-19T06:00:00-03:00", entidade.atualizadoEm)
        assertEquals(original.paraDominio(), entidade.paraDominioOuNull())
    }

    @Test
    fun `senadora e vazio`() {
        val lucia = dto("dinheiro_sen-2001.json").paraDominio()
        assertEquals(Casa.Senado, lucia.casa)
        assertEquals(1, lucia.patrimonio.declaracoes.size)
        assertNull(lucia.patrimonio.variacaoPct)
        assertTrue(dto("dinheiro_cam-1001_vazio.json").paraDominio().vazio)
    }

    @Test
    fun `casa desconhecida vira Camara, mes invalido sai e url sem http some`() {
        val d = NetworkJson.decodeFromString(
            DinheiroDto.serializer(),
            """
            {"pessoa_id":"x","ano":2027,"casa":"assembleia",
             "cota":{"meses":[{"mes":"2027-13","centavos":1},{"mes":"2027-02","centavos":2},{"mes":"2027-01","centavos":3}],
                     "categorias":[{"id":"cripto","nome":"Ativos digitais","centavos":5}],"notas_url":"javascript:alert(1)"},
             "fontes":[{"cobre":"cota","nome":"X","frequencia":"mensal","atualizado_em":"ontem"}],
             "atualizado_em":"2027-11-19T06:00:00-03:00"}
            """.trimIndent(),
        ).paraDominio()

        assertEquals(Casa.Camara, d.casa)
        assertEquals(listOf(AnoMes(2027, 1), AnoMes(2027, 2)), d.cota.meses.map { it.mes })
        assertEquals("Ativos digitais", d.cota.categorias.single().nome)
        assertNull(d.cota.notasUrl)
        assertTrue(d.fontes.isEmpty())
    }

    @Test
    fun `documento sem data valida e DadosInvalidos e cache corrompido vira null`() {
        val semData = dto("dinheiro_cam-1001.json").copy(atualizadoEm = "ontem")
        assertEquals(AppError.DadosInvalidos, assertThrows<AppException> { semData.paraDominio() }.erro)
        assertNull(DinheiroEntity("x", 2027, "{nao e json", "2027-11-19T06:00:00-03:00").paraDominioOuNull())
    }
}
