package dev.monitorcidadao.core.testing

import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaComPresenca
import dev.monitorcidadao.domain.PessoaResumo
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.BancadaRepository
import dev.monitorcidadao.domain.repository.BuscaRepository
import dev.monitorcidadao.domain.repository.PoliticaRede
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import java.time.OffsetDateTime

/** Pessoas e bancadas fictícias do Explorar (mesmos dados das fixtures `bancada_*` e `busca_*`). */
object AmostrasExplorar {
    fun pessoa(
        id: String,
        nome: String,
        cargo: Cargo,
        partido: String = "PEX",
        uf: String = "PB",
        presencaPct: Int? = 92,
    ) = PessoaComPresenca(
        PessoaResumo(PessoaId(id), nome, cargo, partido, uf, nome.split(" ").take(2).joinToString("") { it.take(1) }),
        presencaPct,
    )

    val ana = pessoa("cam-1001", "Ana Ribeiro", Cargo.DeputadaFederal, "PEX", presencaPct = 92)
    val beatriz = pessoa("cam-1003", "Beatriz Farias", Cargo.DeputadaFederal, "PLV", presencaPct = 95)
    val carlos = pessoa("cam-1002", "Carlos Menezes", Cargo.DeputadoFederal, "PLV", presencaPct = 79)
    val davi = pessoa("cam-1004", "Davi Albuquerque", Cargo.DeputadoFederal, "PNM", presencaPct = 88)
    val lucia = pessoa("sen-2001", "Lúcia Farias", Cargo.Senadora, "PEX", presencaPct = 97)
    val marta = pessoa("sen-2003", "Marta Queiroga", Cargo.Senadora, "PLV", presencaPct = 93)
    val otavio = pessoa("sen-2002", "Otávio Pessoa", Cargo.Senador, "PNM", presencaPct = 87)

    /** Deputados da PB: os 4 primeiros + 8 genéricos (12 no total), alfabética como o servidor. */
    fun deputadosPb(): List<PessoaComPresenca> = listOf(ana, beatriz, carlos, davi) +
        (5..12).map { n -> pessoa("cam-10%02d".format(n), "Pessoa Fictícia $n", Cargo.DeputadoFederal, "PNM", presencaPct = 80 + n) }

    fun bancada(
        uf: UF = UF.PB,
        casa: Casa = Casa.Camara,
        pessoas: List<PessoaComPresenca> = if (casa == Casa.Camara) deputadosPb().take(8) else listOf(lucia, marta, otavio),
        total: Int = if (casa == Casa.Camara) 12 else 3,
        proximoCursor: String? = if (casa == Casa.Camara) "p2" else null,
        atualizadoEm: OffsetDateTime? = OffsetDateTime.parse("2027-03-12T18:40:00-03:00"),
    ) = Bancada(uf, casa, total, pessoas, proximoCursor, atualizadoEm)

    fun vazia(uf: UF, casa: Casa = Casa.Camara) = Bancada(uf, casa, 0, emptyList(), null, null)
}

/** Cache em memória + rede programável ([revalidarCom]); [bancadaCompleta] é um [FakePaginator] por chamada. */
class FakeBancadaRepository(inicial: Map<Pair<UF, Casa>, Bancada> = emptyMap()) : BancadaRepository {
    private val cache = inicial.toMutableMap()
    var revalidarCom: suspend (UF, Casa) -> Bancada = { uf, casa -> AmostrasExplorar.bancada(uf, casa) }

    /** Cada revalidação: UF, casa e se ignorou o cache. */
    val revalidacoes = mutableListOf<Triple<UF, Casa, Boolean>>()

    /** Páginas da lista completa de cada UF/casa. */
    var paginas: (UF, Casa) -> List<List<PessoaComPresenca>> = { _, _ -> AmostrasExplorar.deputadosPb().chunked(8) }
    var ultimo: FakePaginator<PessoaComPresenca>? = null
        private set

    override suspend fun bancadaSalva(uf: UF, casa: Casa): Bancada? = cache[uf to casa]

    override suspend fun revalidarBancada(uf: UF, casa: Casa, politica: PoliticaRede): Bancada {
        revalidacoes += Triple(uf, casa, politica == PoliticaRede.IgnorarCache)
        return revalidarCom(uf, casa).also { cache[uf to casa] = it }
    }

    override fun bancadaCompleta(uf: UF, casa: Casa): FakePaginator<PessoaComPresenca> =
        FakePaginator(paginas(uf, casa), limiar = 3, idOf = PessoaComPresenca::id).also { ultimo = it }
}

/** Busca programável ([buscarCom]); [termos] guarda o que chegou à "rede" (só o teste vê). */
class FakeBuscaRepository : BuscaRepository {
    val termos = mutableListOf<String>()
    var buscarCom: suspend (String) -> List<PessoaComPresenca> = { termo ->
        when (termo.lowercase()) {
            "ana" -> listOf(AmostrasExplorar.ana)
            "farias" -> listOf(AmostrasExplorar.beatriz, AmostrasExplorar.lucia)
            else -> emptyList()
        }
    }

    override suspend fun buscar(termo: String): List<PessoaComPresenca> {
        termos += termo
        return buscarCom(termo)
    }

    companion object {
        val semConexao: suspend (String) -> List<PessoaComPresenca> = { throw AppException(AppError.SemConexao) }
    }
}

/** Preferência em memória. */
class FakePreferenciaDeUf(var uf: UF? = null) : PreferenciaDeUF {
    val salvas = mutableListOf<UF>()

    override suspend fun ufSalva(): UF? = uf

    override suspend fun salvar(uf: UF) {
        salvas += uf
        this.uf = uf
    }
}
