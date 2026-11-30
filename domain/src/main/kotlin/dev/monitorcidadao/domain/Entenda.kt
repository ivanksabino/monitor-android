package dev.monitorcidadao.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.OffsetDateTime

// Aba Entenda (tela 04, `GET /v1/entenda` e `GET /v1/entenda/leituras/{id}`): conteúdo editorial e estático. O texto
// vem do servidor (no futuro, um CMS); o app só tem os rótulos da interface.

/** Esfera de governo do segmentado, na ordem do contrato. [valorApi]: valor do JSON e do deep link. */
enum class Esfera(val valorApi: String) {
    Federal("federal"),
    Estadual("estadual"),
    Municipal("municipal"),
    ;

    companion object {
        /** Valor desconhecido (versão futura do servidor, deep link mexido) = `null`. */
        fun de(valor: String?): Esfera? = entries.firstOrNull { it.valorApi == valor }
    }
}

/** Os três poderes, na ordem dos cards (Executivo → Legislativo → Judiciário). */
enum class Poder(val valorApi: String) {
    Executivo("executivo"),
    Legislativo("legislativo"),
    Judiciario("judiciario"),
    ;

    companion object {
        fun de(valor: String?): Poder? = entries.firstOrNull { it.valorApi == valor }
    }
}

/** Tipo de bloco de um card. Tipo desconhecido não chega aqui: o mapeamento descarta (api.md § Entenda). */
enum class TipoBlocoEntenda(val valorApi: String) {
    Faz("faz"),
    NaoFaz("nao_faz"),
    Deve("deve"),
    VocePode("voce_pode"),
    ;

    companion object {
        fun de(valor: String?): TipoBlocoEntenda? = entries.firstOrNull { it.valorApi == valor }
    }
}

data class BlocoEntenda(val tipo: TipoBlocoEntenda, val texto: String)

/** Destino do link de um card. Só existe o Explorar (troca de aba, sem empilhar). */
enum class DestinoEntenda(val valorApi: String) {
    Explorar("explorar"),
    ;

    companion object {
        fun de(valor: String?): DestinoEntenda? = entries.firstOrNull { it.valorApi == valor }
    }
}

data class LinkEntenda(val destino: DestinoEntenda, val texto: String)

/**
 * Card de um poder numa esfera. [existe] `false` = card tracejado "não existe" (Judiciário municipal). [quem] pode vir
 * vazio. [blocos] na ordem do servidor, já sem os tipos desconhecidos.
 */
data class PoderNaEsfera(
    val poder: Poder,
    val nome: String,
    val quem: String,
    val existe: Boolean,
    val blocos: List<BlocoEntenda>,
    val link: LinkEntenda?,
)

data class MitoOuVerdade(val pergunta: String, val resposta: String)

/**
 * Conteúdo de uma esfera. [onde] é `null` no estadual: a tela usa o nome da UF do Explorar ou "Seu estado".
 * [mito] pode faltar (o card some).
 */
data class ConteudoDaEsfera(
    val esfera: Esfera,
    val onde: String?,
    val nota: String,
    val poderes: List<PoderNaEsfera>,
    val mito: MitoOuVerdade?,
)

/** Link "Para saber mais": abre a página de leitura [id]. */
data class LeituraResumo(val id: String, val titulo: String)

/** Documento inteiro de `GET /v1/entenda`. */
data class ConteudoEntenda(
    val esferas: List<ConteudoDaEsfera>,
    val leituras: List<LeituraResumo>,
    val atualizadoEm: OffsetDateTime?,
) {
    fun esfera(esfera: Esfera): ConteudoDaEsfera? = esferas.firstOrNull { it.esfera == esfera }
}

/** Bloco da página de leitura: [Titulo] = h2, [Item] = item de lista, [Paragrafo]. Desconhecido é descartado. */
sealed interface BlocoLeitura {
    val texto: String

    data class Titulo(override val texto: String) : BlocoLeitura
    data class Item(override val texto: String) : BlocoLeitura
    data class Paragrafo(override val texto: String) : BlocoLeitura
}

/** Link externo do rodapé "Fonte:" (abre no navegador do sistema). */
data class FonteLeitura(val texto: String, val url: String)

/** Página de leitura (`GET /v1/entenda/leituras/{id}`). */
data class Leitura(
    val id: String,
    val titulo: String,
    val atualizadoEm: OffsetDateTime?,
    val blocos: List<BlocoLeitura>,
    val fontes: List<FonteLeitura>,
)

/**
 * Esfera escolhida no Entenda, guardada só na sessão (o processo), nunca no disco (04-entenda.md § Layout). O
 * segmentado e o deep link `monitorcidadao://entenda/{esfera}` escrevem aqui; a tela observa [atual].
 */
class EsferaDaSessao(inicial: Esfera = Esfera.Federal) {
    private val _atual = MutableStateFlow(inicial)
    val atual: StateFlow<Esfera> = _atual.asStateFlow()

    fun escolher(esfera: Esfera) {
        _atual.value = esfera
    }
}
