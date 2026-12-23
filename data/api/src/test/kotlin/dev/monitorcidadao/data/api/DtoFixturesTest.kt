package dev.monitorcidadao.data.api

import dev.monitorcidadao.data.api.dto.PatrimonioDto
import dev.monitorcidadao.data.api.dto.NumerosDto
import dev.monitorcidadao.data.api.dto.ResumoDto
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.core.testing.Fixtures
import dev.monitorcidadao.data.api.dto.BlocoDto
import dev.monitorcidadao.data.api.dto.DinheiroDto
import dev.monitorcidadao.data.api.dto.PaginaPostsDto
import dev.monitorcidadao.data.api.dto.PessoaDto
import dev.monitorcidadao.data.api.dto.SeguindoDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.api.Test

/** Decodifica as fixtures reais de contracts/fixtures (as mesmas que o iOS usa). */
class DtoFixturesTest {

    @ParameterizedTest
    @ValueSource(strings = ["cam-1001", "cam-1002", "sen-2001"])
    fun `todas as paginas de posts decodificam e terminam em cursor nulo`(id: String) {
        val paginas = (1..3).map { decode<PaginaPostsDto>("posts_${id}_p$it.json") }

        assertEquals(listOf("p2", "p3", null), paginas.map { it.proximoCursor })
        assertTrue(paginas.all { p -> p.itens.isNotEmpty() && p.itens.all { it.pessoaId == id } })
        assertEquals(paginas.sumOf { it.itens.size }, paginas.flatMap { it.itens }.map { it.id }.toSet().size)
    }

    @ParameterizedTest
    @ValueSource(strings = ["cam-1001", "cam-1002", "sen-2001"])
    fun `pessoa decodifica com centavos e data em texto ISO`(id: String) {
        val pessoa = decode<PessoaDto>("pessoa_$id.json")

        assertEquals(id, pessoa.id)
        assertEquals(20, pessoa.numeros?.presencaUltimas?.size)
        assertEquals(pessoa.resumo!!.cotaCentavos!!, pessoa.numeros!!.cotaCentavos)
        assertEquals(pessoa.resumo!!.emendasEmpenhadasCentavos!!, pessoa.numeros!!.emendasEmpenhadasCentavos)
        assertTrue(pessoa.atualizadoEm.startsWith("2027-"))
    }

    @Test
    fun `tipo desconhecido chega como texto e bloco desconhecido vira Desconhecido`() {
        val p1 = decode<PaginaPostsDto>("posts_cam-1001_p1.json")
        val p2 = decode<PaginaPostsDto>("posts_cam-1001_p2.json")

        val discursou = p1.itens.single { it.id == "post-cam-1001-04" }
        assertEquals(
            listOf(BlocoDto.Fonte("Câmara dos Deputados", "https://www.camara.leg.br"), BlocoDto.Desconhecido("bloco_desconhecido_teste")),
            discursou.blocos,
        )
        assertEquals("enquete_futura", p2.itens.single { it.id == "post-cam-1001-08" }.tipo)
    }

    @Test
    fun `blocos conhecidos decodificam com valores`() {
        val p1 = decode<PaginaPostsDto>("posts_cam-1001_p1.json")

        assertEquals(BlocoDto.Placar(312, 140, 0), p1.itens.single { it.id == "post-cam-1001-02" }.blocos.first())
        assertEquals(BlocoDto.ValorDestaque(3_842_000, "gasto"), p1.itens.single { it.id == "post-cam-1001-03" }.blocos.first())
    }

    @Test
    fun `bloco conhecido malformado nao derruba a pagina`() {
        val json = """{"itens":[{"id":"x","tipo":"votou","pessoa_id":"p","publicado_em":"2027-01-01T00:00:00-03:00",
            "blocos":[{"tipo":"placar","sim":"muitos"},{"semTipo":true},{"tipo":"fonte","texto":"TSE"}]}],"proximo_cursor":null}"""

        val pagina = NetworkJson.decodeFromString(PaginaPostsDto.serializer(), json)

        assertEquals(
            listOf(BlocoDto.Desconhecido("placar"), BlocoDto.Desconhecido(""), BlocoDto.Fonte("TSE", null)),
            pagina.itens.single().blocos,
        )
        assertNull(pagina.proximoCursor)
    }

    @Test
    fun `bloco ida e volta em JSON preserva o tipo`() {
        val blocos = listOf(BlocoDto.Placar(1, 2, 3), BlocoDto.ValorDestaque(10, "gasto"), BlocoDto.Fonte("TSE", null))
        val serializer = kotlinx.serialization.builtins.ListSerializer(BlocoDto.serializer())

        val texto = NetworkJson.encodeToString(serializer, blocos)

        assertTrue(texto.contains("\"tipo\":\"placar\""))
        assertEquals(blocos, NetworkJson.decodeFromString(serializer, texto))
    }

    @Test
    fun `seguindo decodifica a lista fixa`() {
        assertEquals(listOf("cam-1001", "cam-1002", "sen-2001"), decode<SeguindoDto>("seguindo.json").itens.map { it.id })
    }

    @ParameterizedTest
    @ValueSource(strings = ["dinheiro_cam-1001.json", "dinheiro_cam-1002.json", "dinheiro_sen-2001.json", "dinheiro_cam-1001_vazio.json"])
    fun `as quatro fixtures de dinheiro decodificam`(arquivo: String) {
        val d = decode<DinheiroDto>(arquivo)

        assertEquals(arquivo.removePrefix("dinheiro_").removeSuffix(".json").removeSuffix("_vazio"), d.pessoaId)
        assertEquals(2027, d.ano)
        assertEquals(3, d.fontes.size)
        assertTrue(d.atualizadoEm.startsWith("2027-11-19"))
        // Regra do contrato: pagas = soma dos destinos + outros.
        assertEquals(d.emendas!!.pagasCentavos, d.emendas!!.porDestino.sumOf { it.pagasCentavos } + (d.emendas!!.outros?.pagasCentavos ?: 0))
    }

    @Test
    fun `dinheiro com campo novo, categoria desconhecida e nulos decodifica`() {
        val d = NetworkJson.decodeFromString<DinheiroDto>(
            """
            {"pessoa_id":"x","ano":2027,"casa":"assembleia","campo_novo":{"a":1},
             "cota":{"total_centavos":100,"media_mensal_centavos":100,"meses":[{"mes":"2027-01","centavos":100,"maior_item":null,"nota":null,"extra":true}],
                     "categorias":[{"id":"cripto","nome":"Ativos digitais","centavos":100}],"fornecedores":[],"notas_total":1,"notas_url":null},
             "emendas":{"empenhadas_centavos":0,"pagas_centavos":0,"pago_pct":0,"por_destino":[],"outros":null},
             "patrimonio":{"declaracoes":[],"variacao_pct":null},
             "fontes":[],"atualizado_em":"2027-11-19T06:00:00-03:00"}
            """.trimIndent(),
        )
        assertEquals("cripto", d.cota!!.categorias.single().id)
        assertNull(d.cota!!.notasUrl)
        assertNull(d.cota!!.meses.single().maiorItem)
        assertNull(d.emendas!!.outros)
        assertNull(d.patrimonio!!.variacaoPct)
    }

    @Test
    fun `fixture vazia tem os tres blocos vazios e senadora tem uma declaracao`() {
        val vazio = decode<DinheiroDto>("dinheiro_cam-1001_vazio.json")
        assertTrue(vazio.cota!!.meses.isEmpty() && vazio.emendas!!.empenhadasCentavos == 0L && vazio.patrimonio!!.declaracoes.isEmpty())
        val senadora = decode<DinheiroDto>("dinheiro_sen-2001.json")
        assertEquals("senado", senadora.casa)
        assertEquals(listOf(2026), senadora.patrimonio!!.declaracoes.map { it.eleicao })
        assertNull(senadora.patrimonio!!.variacaoPct)
        assertEquals(-4, decode<DinheiroDto>("dinheiro_cam-1002.json").patrimonio!!.variacaoPct)
    }

    /** D-47: destino = estado + área, então a UF repete e pode faltar; a nota só vem com emenda reindicada. */
    @Test
    fun `emendas por destino com UF repetida, UF nula e nota`() {
        val ana = decode<DinheiroDto>("dinheiro_cam-1001.json").emendas!!
        assertEquals(840_000_000, ana.empenhadasCentavos)
        assertEquals(listOf("PB" to "saúde", "PB" to "educação", null to "assistência social"), ana.porDestino.map { it.uf to it.area })
        assertEquals("Vários estados", ana.porDestino.last().nome)
        assertEquals(2, ana.outros!!.destinos)
        assertNull(ana.nota)
        assertEquals(
            "Inclui 1 emenda reindicada, de autoria original de Carlos Menezes.",
            decode<DinheiroDto>("dinheiro_sen-2001.json").emendas!!.nota,
        )
    }

    /** D-41 e D-42: a parcial vem sem `emendas` e com um fornecedor pessoa física. */
    @Test
    fun `fixture parcial decodifica sem emendas e com o cpf so na pessoa fisica`() {
        val d = decode<DinheiroDto>("dinheiro_cam-1001_parcial.json")

        assertNull(d.emendas)
        assertEquals(10, d.cota!!.meses.size)
        assertEquals(2, d.patrimonio!!.declaracoes.size)
        assertEquals(listOf("cota", "patrimonio"), d.fontes.map { it.cobre })
        assertEquals(listOf(null, "111.222.333-00", null), d.cota!!.fornecedores.map { it.cpf })
    }

    @Test
    fun `bloco ausente e bloco null sao a mesma coisa, e bloco presente e vazio continua presente`() {
        fun documento(blocos: String) = NetworkJson.decodeFromString<DinheiroDto>(
            """{"pessoa_id":"x","ano":2027,"casa":"camara",$blocos"fontes":[],"atualizado_em":"2027-11-19T06:00:00-03:00"}""",
        )
        val ausente = documento("")
        assertEquals(ausente, documento(""""cota":null,"emendas":null,"patrimonio":null,"""))
        assertNull(ausente.cota)
        assertNull(ausente.emendas)
        assertNull(ausente.patrimonio)

        val vazio = documento(""""cota":{"meses":[]},"emendas":{"empenhadas_centavos":0},"patrimonio":{"declaracoes":[]},""")
        assertTrue(vazio.cota != null && vazio.emendas != null && vazio.patrimonio != null)
    }

    private inline fun <reified T> decode(nome: String): T = NetworkJson.decodeFromString(Fixtures.read(nome))

    /** D-39: a API real responde assim, sem `resumo`, `numeros` nem `mandato.numero`. */
    @Test
    fun `pessoa sem resumo, numeros e numero do mandato decodifica`() {
        val ausente = NetworkJson.decodeFromString<PessoaDto>(pessoaJson("""{"inicio":2027,"fim":2031}"""))
        val nulo = NetworkJson.decodeFromString<PessoaDto>(
            pessoaJson("""{"inicio":2027,"fim":2031,"numero":null}""", ""","resumo":null,"numeros":null"""),
        )

        assertEquals(ausente, nulo)
        assertNull(ausente.mandato.numero)
        assertNull(ausente.resumo)
        assertNull(ausente.numeros)
    }

    @Test
    fun `cada campo de resumo e numeros pode faltar ou vir nulo e zero continua zero`() {
        val parcial = NetworkJson.decodeFromString<PessoaDto>(
            pessoaJson(
                """{"inicio":2027,"fim":2031,"numero":1}""",
                ""","resumo":{"ano":2027,"presenca_pct":null,"projetos_apresentados":0},
                   "numeros":{"presenca_ultimas":null,"cota_centavos":0,"patrimonio_tse":{"ano":2026},"fontes":null}""",
            ),
        )

        assertEquals(ResumoDto(ano = 2027, projetosApresentados = 0), parcial.resumo)
        assertEquals(NumerosDto(cotaCentavos = 0, patrimonioTse = PatrimonioDto(ano = 2026)), parcial.numeros)
    }

    private fun pessoaJson(mandato: String, extra: String = "") =
        """{"id":"cam-1","nome":"Ana Ribeiro","cargo":"deputada_federal","partido":"PEX","uf":"PB","iniciais":"AR",
            "em_exercicio":true,"mandato":$mandato$extra,"atualizado_em":"2027-03-12T18:40:00-03:00"}"""
}
