package dev.monitorcidadao.core.testing

import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.CategoriaGasto
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Cota
import dev.monitorcidadao.domain.DeclaracaoBens
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.EmendaMunicipio
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.Fornecedor
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.OutrosMunicipios
import dev.monitorcidadao.domain.PatrimonioDeclarado
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.repository.DinheiroRepository
import dev.monitorcidadao.domain.repository.PoliticaRede
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.OffsetDateTime

/** Seção Dinheiro fictícia com os mesmos números de `fixtures/dinheiro_cam-1001.json`. */
object AmostrasDinheiro {
    private val centavosPorMes = listOf(
        610_554L, 979_137, 1_421_136, 1_198_297, 1_048_495, 912_291, 1_358_673, 1_290_897, 1_142_675, 1_271_863,
    )
    private val maiorItem = listOf(
        "Escritório", "Passagens aéreas", "Divulgação", "Passagens aéreas", "Passagens aéreas",
        "Combustível", "Passagens aéreas", "Divulgação", "Passagens aéreas", "Passagens aéreas",
    )
    private val notas = mapOf(
        1 to "Mês de recesso até 1º de fevereiro.",
        3 to "Maior gasto do ano: impressão de informativo do mandato.",
        10 to "Notas de outubro ainda podem chegar nos próximos meses.",
    )

    fun meses(ate: Int = 10): List<MesCota> = (1..ate).map { m ->
        MesCota(AnoMes(2027, m), Dinheiro(centavosPorMes[m - 1]), maiorItem[m - 1], notas[m])
    }

    fun cota(meses: List<MesCota> = meses(), notasUrl: String? = "https://www.camara.leg.br") = Cota(
        total = Dinheiro(11_234_018),
        mediaMensal = Dinheiro(1_123_402),
        meses = meses,
        categorias = listOf(
            CategoriaGasto("passagens", "Passagens aéreas", Dinheiro(4_811_722)),
            CategoriaGasto("divulgacao", "Divulgação do mandato", Dinheiro(2_461_595)),
            CategoriaGasto("combustivel", "Combustível", Dinheiro(1_518_742)),
            CategoriaGasto("escritorio", "Escritório e aluguel", Dinheiro(1_390_141)),
            CategoriaGasto("alimentacao", "Alimentação", Dinheiro(428_912)),
            CategoriaGasto("outros", "Outros", Dinheiro(622_906)),
        ).takeIf { meses.isNotEmpty() }.orEmpty(),
        fornecedores = listOf(
            Fornecedor("forn-cam-1001-01", "Agência Voa Mais Ltda", "Passagens", 31, Dinheiro(2_970_257)),
            Fornecedor("forn-cam-1001-02", "Gráfica Litoral Ltda", "Divulgação", 9, Dinheiro(1_819_738)),
            Fornecedor("forn-cam-1001-03", "Posto Rota Sul Ltda", "Combustível", 42, Dinheiro(1_178_242)),
        ).takeIf { meses.isNotEmpty() }.orEmpty(),
        notasTotal = if (meses.isEmpty()) 0 else 214,
        notasUrl = notasUrl.takeIf { meses.isNotEmpty() },
    )

    fun emendas(indicadas: Long = 840_000_000) = if (indicadas == 0L) {
        Emendas(Dinheiro(0), Dinheiro(0), 0, emptyList(), null)
    } else {
        Emendas(
            indicadas = Dinheiro(indicadas),
            pagas = Dinheiro(310_000_000),
            pagoPct = 37,
            porMunicipio = listOf(
                EmendaMunicipio("2507507", "João Pessoa", "saúde", Dinheiro(120_000_000)),
                EmendaMunicipio("2504009", "Campina Grande", "educação", Dinheiro(90_000_000)),
                EmendaMunicipio("2510808", "Patos", "estradas", Dinheiro(60_000_000)),
            ),
            outros = OutrosMunicipios(11, Dinheiro(40_000_000)),
        )
    }

    fun patrimonio(declaracoes: List<DeclaracaoBens> = listOf(DeclaracaoBens(2022, Dinheiro(98_000_000)), DeclaracaoBens(2026, Dinheiro(124_000_000))), variacaoPct: Int? = 27) =
        PatrimonioDeclarado(declaracoes, variacaoPct)

    val fontes = listOf(
        FonteDado("cota", "Câmara dos Deputados", FonteDado.Frequencia.Diaria, OffsetDateTime.parse("2027-11-19T06:00:00-03:00")),
        FonteDado("emendas", "Portal da Transparência", FonteDado.Frequencia.Semanal, OffsetDateTime.parse("2027-11-15T06:00:00-03:00")),
        FonteDado("patrimonio", "TSE", FonteDado.Frequencia.PorEleicao, OffsetDateTime.parse("2026-08-31T12:00:00-03:00")),
    )

    fun dinheiro(
        id: PessoaId = Amostras.anaId,
        casa: Casa = Casa.Camara,
        cota: Cota? = cota(),
        emendas: Emendas? = emendas(),
        patrimonio: PatrimonioDeclarado? = patrimonio(),
        atualizadoEm: String = "2027-11-19T06:00:00-03:00",
    ) = DinheiroDaPessoa(id, 2027, casa, cota, emendas, patrimonio, fontes, OffsetDateTime.parse(atualizadoEm))

    /** Como `fixtures/dinheiro_cam-1001_parcial.json`: sem `emendas` e com um fornecedor pessoa física (D-41, D-42). */
    fun parcial(): DinheiroDaPessoa {
        val joana = Fornecedor("forn-cam-1001-02", "Joana Teles Prado", "Divulgação", 9, Dinheiro(1_819_738), cpf = CPF)
        return dinheiro(
            cota = cota().let { c -> c.copy(fornecedores = c.fornecedores.map { if (it.id == joana.id) joana else it }) },
            emendas = null,
        ).copy(fontes = fontes.filter { it.cobre != "emendas" })
    }

    const val CPF = "111.222.333-00"

    /** Os três blocos vazios (estado vazio da seção). */
    fun vazio(id: PessoaId = Amostras.anaId) =
        dinheiro(id, cota = cota(meses = emptyList()), emendas = emendas(0), patrimonio = patrimonio(emptyList(), null))
}

/** Cache em memória + rede programável, como o [FakePessoaRepository]. [revalidarCom] decide o que a "rede" faz. */
class FakeDinheiroRepository(inicial: Map<PessoaId, DinheiroDaPessoa> = emptyMap()) : DinheiroRepository {
    private val cache = MutableStateFlow(inicial)
    var revalidarCom: suspend (PessoaId) -> DinheiroDaPessoa = { throw AppException(AppError.SemConexao) }

    /** Cada revalidação: id e se ignorou o cache ([PoliticaRede.IgnorarCache]). */
    val revalidacoes = mutableListOf<Pair<PessoaId, Boolean>>()

    override suspend fun dinheiroSalvo(id: PessoaId): DinheiroDaPessoa? = cache.value[id]

    override fun observarDinheiro(id: PessoaId): Flow<DinheiroDaPessoa?> = cache.map { it[id] }.distinctUntilChanged()

    override suspend fun revalidarDinheiro(id: PessoaId, politica: PoliticaRede): DinheiroDaPessoa {
        revalidacoes += id to (politica == PoliticaRede.IgnorarCache)
        val novo = revalidarCom(id)
        cache.update { it + (id to novo) }
        return novo
    }
}
