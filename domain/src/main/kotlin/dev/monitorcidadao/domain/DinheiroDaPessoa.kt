package dev.monitorcidadao.domain

import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

// Seção "Dinheiro" do Perfil (`GET /v1/pessoas/{id}/dinheiro`, contrato `telas/02-dinheiro.md`).
//
// O contrato chama a entidade de `Dinheiro` e o bloco do TSE de `Patrimonio`, mas os dois nomes já existem no
// Domain (nas duas plataformas): `Dinheiro` é o valor em centavos e `Patrimonio` é o patrimônio do "Em números".
// Por isso a entidade é `DinheiroDaPessoa` e o bloco do TSE é `PatrimonioDeclarado`, os mesmos nomes do iOS;
// o resto tem os nomes do contrato.

/**
 * Casa legislativa (muda textos: "na Câmara"/"no Senado", "deputados"/"senadores"). Serializável porque a rota
 * `Route.Bancada(uf, casa)` do Explorar a carrega (03-explorar.md § Navegação).
 */
@Serializable
enum class Casa(val valorApi: String) {
    Camara("camara"),
    Senado("senado"),
    ;

    companion object {
        /** Valor desconhecido → textos da Câmara. */
        fun from(valorApi: String): Casa = entries.firstOrNull { it.valorApi == valorApi } ?: Camara
    }
}

/** Ano e mês (`AAAA-MM` no contrato), em ordem cronológica. [mes]: 1 = janeiro. */
data class AnoMes(val ano: Int, val mes: Int) : Comparable<AnoMes> {
    init {
        require(mes in 1..12) { "mês fora de 1..12: $mes" }
    }

    /** `AAAA-MM` (o mesmo do contrato; usado no testTag e no analytics). */
    val texto: String get() = "%04d-%02d".format(ano, mes)

    override fun compareTo(other: AnoMes): Int = compareValuesBy(this, other, AnoMes::ano, AnoMes::mes)

    override fun toString(): String = texto

    companion object {
        private val FORMATO = Regex("^(\\d{4})-(\\d{2})$")

        /** Lê `AAAA-MM`; qualquer outra coisa (mês fora de 1..12, texto) vira `null`. */
        fun de(texto: String): AnoMes? {
            val (ano, mes) = FORMATO.find(texto)?.destructured ?: return null
            return mes.toInt().takeIf { it in 1..12 }?.let { AnoMes(ano.toInt(), it) }
        }
    }
}

/** Um mês da cota parlamentar. [maiorItem] e [nota] são texto pronto do servidor e podem faltar. */
data class MesCota(val mes: AnoMes, val valor: Dinheiro, val maiorItem: String?, val nota: String?)

/** Categoria de gasto da cota. [id] é opaco: id desconhecido mostra o [nome] igual. */
data class CategoriaGasto(val id: String, val nome: String, val valor: Dinheiro)

/** Quem mais recebeu da cota. */
data class Fornecedor(
    val id: String,
    val nome: String,
    val categoria: String,
    val notas: Int,
    val valor: Dinheiro,
    /** Só em pessoa física, como a fonte publicou (D-42). Nunca vai para analytics nem log. */
    val cpf: String? = null,
)

/** Cota parlamentar do ano. */
data class Cota(
    val total: Dinheiro,
    val mediaMensal: Dinheiro,
    /** Em ordem cronológica, só meses com dado. */
    val meses: List<MesCota>,
    /** Do maior para o menor, `outros` por último. */
    val categorias: List<CategoriaGasto>,
    /** Até 3, do maior para o menor. */
    val fornecedores: List<Fornecedor>,
    val notasTotal: Int,
    /** Lista de notas no site da casa (`null` = o link some). */
    val notasUrl: String?,
) {
    /** Bloco vazio: nenhum mês com gasto. */
    val vazia: Boolean get() = meses.isEmpty()

    fun mes(anoMes: AnoMes): MesCota? = meses.firstOrNull { it.mes == anoMes }
}

/**
 * Valor pago de emendas num destino, que é estado + área (D-47): a mesma [uf] pode se repetir, então a identidade é a
 * posição na lista. [uf] é `null` quando não é um estado ("Vários estados", "Nacional").
 */
data class EmendaDestino(val uf: String?, val nome: String, val area: String, val pagas: Dinheiro)

/** Resto dos destinos ("Outros 2 destinos"). */
data class OutrosDestinos(val destinos: Int, val pagas: Dinheiro)

/**
 * Emendas do ano: empenhado × pago. [pagoPct] vem calculado do servidor (inteiro, meio para cima).
 * [nota] é o texto pronto do servidor sobre emenda reindicada; `null` = nada a dizer (D-47).
 */
data class Emendas(
    val empenhadas: Dinheiro,
    val pagas: Dinheiro,
    val pagoPct: Int,
    val porDestino: List<EmendaDestino>,
    val outros: OutrosDestinos?,
    val nota: String? = null,
) {
    /** Bloco vazio: nada empenhado. */
    val vazia: Boolean get() = empenhadas.centavos == 0L
}

/** Bens declarados ao TSE numa eleição. */
data class DeclaracaoBens(val eleicao: Int, val valor: Dinheiro)

/**
 * Patrimônio declarado ao TSE (até as 2 últimas eleições, em ordem). Sempre "declarado", nunca "atual".
 * [variacaoPct] vem do servidor; `null` com menos de 2 declarações.
 */
data class PatrimonioDeclarado(val declaracoes: List<DeclaracaoBens>, val variacaoPct: Int?) {
    val vazio: Boolean get() = declaracoes.isEmpty()
}

/** De onde vem cada bloco e com que frequência a fonte atualiza. [cobre]: `cota`, `emendas`, `patrimonio`. */
data class FonteDado(val cobre: String, val nome: String, val frequencia: Frequencia, val atualizadoEm: OffsetDateTime) {
    sealed interface Frequencia {
        data object Diaria : Frequencia
        data object Semanal : Frequencia
        data object PorEleicao : Frequencia

        /** Valor fora do contrato: mostra só o nome da fonte. */
        data class Desconhecida(val texto: String) : Frequencia

        companion object {
            fun de(texto: String): Frequencia = when (texto) {
                "diaria" -> Diaria
                "semanal" -> Semanal
                "por_eleicao" -> PorEleicao
                else -> Desconhecida(texto)
            }
        }
    }
}

/**
 * Seção Dinheiro de uma pessoa no ano corrente do mandato (`Dinheiro` do contrato). Bloco `null` = o servidor ainda
 * não tem o dado e o bloco some da tela; bloco presente e vazio mostra o texto de vazio (D-41).
 */
data class DinheiroDaPessoa(
    val pessoaId: PessoaId,
    val ano: Int,
    val casa: Casa,
    val cota: Cota?,
    val emendas: Emendas?,
    val patrimonio: PatrimonioDeclarado?,
    val fontes: List<FonteDado>,
    val atualizadoEm: OffsetDateTime,
) {
    /** Estado vazio da seção: nenhum bloco com dado, seja por estar vazio ou ausente. */
    val vazio: Boolean get() = cota?.vazia != false && emendas?.vazia != false && patrimonio?.vazio != false

    /** As [fontes] sem as que cobrem um bloco ausente. */
    val fontesDosBlocos: List<FonteDado>
        get() = fontes.filter {
            when (it.cobre) {
                "cota" -> cota != null
                "emendas" -> emendas != null
                "patrimonio" -> patrimonio != null
                else -> true
            }
        }
}
