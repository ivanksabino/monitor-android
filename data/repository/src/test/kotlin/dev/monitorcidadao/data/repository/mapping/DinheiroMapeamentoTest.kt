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
import org.junit.jupiter.api.Assertions.assertFalse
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
        assertEquals(AnoMes(2027, 10), d.cota!!.meses.last().mes)
        assertEquals(Dinheiro(1_421_136), d.cota!!.mes(AnoMes(2027, 3))?.valor)
        assertNull(d.cota!!.mes(AnoMes(2027, 2))?.nota)
        assertEquals(FonteDado.Frequencia.PorEleicao, d.fontes.last().frequencia)
    }

    @ParameterizedTest
    @ValueSource(strings = ["dinheiro_cam-1001.json", "dinheiro_cam-1002.json", "dinheiro_sen-2001.json", "dinheiro_cam-1001_vazio.json", "dinheiro_cam-1001_parcial.json"])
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
        assertEquals(1, lucia.patrimonio!!.declaracoes.size)
        assertNull(lucia.patrimonio!!.variacaoPct)
        assertEquals("Inclui 1 emenda reindicada, de autoria original de Carlos Menezes.", lucia.emendas!!.nota)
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
        assertEquals(listOf(AnoMes(2027, 1), AnoMes(2027, 2)), d.cota!!.meses.map { it.mes })
        assertEquals("Ativos digitais", d.cota!!.categorias.single().nome)
        assertNull(d.cota!!.notasUrl)
        assertTrue(d.fontes.isEmpty())
    }

    /** D-41 e D-42. */
    @Test
    fun `parcial mapeia emendas ausentes como null e o cpf do fornecedor`() {
        val d = dto("dinheiro_cam-1001_parcial.json").paraDominio()

        assertNull(d.emendas)
        assertFalse(d.vazio)
        assertEquals(listOf(null, "111.222.333-00", null), d.cota!!.fornecedores.map { it.cpf })
    }

    @Test
    fun `cpf em branco conta como ausente`() {
        val original = dto("dinheiro_cam-1001_parcial.json")
        val cota = original.cota!!
        val d = original.copy(cota = cota.copy(fornecedores = cota.fornecedores.map { it.copy(cpf = " ") })).paraDominio()
        assertTrue(d.cota!!.fornecedores.all { it.cpf == null })
    }

    @Test
    fun `nota das emendas em branco conta como ausente`() {
        val original = dto("dinheiro_sen-2001.json")
        assertNull(original.copy(emendas = original.emendas!!.copy(nota = " ")).paraDominio().emendas!!.nota)
    }

    /** O banco não pode confundir os dois: ausente some da tela, vazio mostra a frase. */
    @Test
    fun `ausente volta ausente e vazio volta vazio pelo banco`() {
        val vazio = dto("dinheiro_cam-1001_vazio.json")
        val misto = vazio.copy(emendas = null).paraEntidade().paraDominioOuNull()!!
        assertNull(misto.emendas)
        assertTrue(misto.cota!!.vazia)
        assertTrue(misto.patrimonio!!.vazio)
    }

    /** Linha gravada antes da D-41/D-42: documento completo, sem a chave `cpf`. */
    @Test
    fun `cache antigo com os tres blocos continua legivel`() {
        val antigo = Fixtures.read("dinheiro_cam-1001.json")
        assertFalse("cpf" in antigo)
        val lido = DinheiroEntity("cam-1001", 2027, antigo, "2027-11-19T06:00:00-03:00").paraDominioOuNull()
        assertEquals(AmostrasDinheiro.dinheiro(), lido)
    }

    /**
     * A versão anterior não gravava bloco todo vazio (era o valor padrão do DTO). Relida, a linha não diz se era
     * vazio ou ausente: vale ausente, que não afirma nada, até a revalidação. Sem nenhum bloco, segue o estado Vazio.
     */
    @Test
    fun `cache antigo que omitiu blocos vazios continua legivel`() {
        fun linha(blocos: String) = DinheiroEntity(
            "cam-1001", 2027,
            """{"pessoa_id":"cam-1001","ano":2027,"casa":"camara",$blocos"atualizado_em":"2027-11-19T06:00:00-03:00"}""",
            "2027-11-19T06:00:00-03:00",
        ).paraDominioOuNull()

        assertTrue(linha("")!!.vazio)
        val soPatrimonio = linha(""""patrimonio":{"declaracoes":[{"eleicao":2026,"centavos":5}]},""")!!
        assertFalse(soPatrimonio.vazio)
        assertNull(soPatrimonio.emendas)
    }

    @Test
    fun `documento sem data valida e DadosInvalidos e cache corrompido vira null`() {
        val semData = dto("dinheiro_cam-1001.json").copy(atualizadoEm = "ontem")
        assertEquals(AppError.DadosInvalidos, assertThrows<AppException> { semData.paraDominio() }.erro)
        assertNull(DinheiroEntity("x", 2027, "{nao e json", "2027-11-19T06:00:00-03:00").paraDominioOuNull())
    }
}
