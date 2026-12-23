package dev.monitorcidadao.domain

import java.time.OffsetDateTime

// Entidades do domínio, puras (sem Android e sem conhecer o formato da API).
// O mapeamento DTO → entidade fica no módulo Data. Mesmos nomes do Domain do iOS.

/** Cargo de uma pessoa pública acompanhada. [valorApi] é o texto do contrato (`deputada_federal`). */
enum class Cargo(val valorApi: String) {
    DeputadaFederal("deputada_federal"),
    DeputadoFederal("deputado_federal"),
    Senadora("senadora"),
    Senador("senador"),
    ;

    companion object {
        private val porValor = entries.associateBy { it.valorApi }

        /** `null` quando o contrato trouxer um cargo que esta versão não conhece. */
        fun from(valorApi: String): Cargo? = porValor[valorApi]
    }
}

/** Valor em dinheiro, sempre em centavos (inteiro), como no contrato. */
@JvmInline
value class Dinheiro(val centavos: Long) : Comparable<Dinheiro> {
    override fun compareTo(other: Dinheiro): Int = centavos.compareTo(other.centavos)
}

/** Parlamentar acompanhado (resumo usado em listas, como "Quem você segue"). */
data class PessoaResumo(
    val id: PessoaId,
    val nome: String,
    val cargo: Cargo,
    val partido: String,
    val uf: String,
    val iniciais: String,
)

/** [numero] (1º, 2º…) é `null` quando o servidor ainda não sabe (D-39). */
data class Mandato(val inicio: Int, val fim: Int, val numero: Int? = null)

/**
 * Resumo do mandato no ano corrente (grade "Resumo" do Perfil). `null` = o servidor ainda não tem o dado (D-39):
 * a tela esconde o card. Zero é um número de verdade e continua aparecendo.
 */
data class ResumoMandato(
    val ano: Int? = null,
    val presencaPct: Int? = null,
    val projetosApresentados: Int? = null,
    val cota: Dinheiro? = null,
    val emendasEmpenhadas: Dinheiro? = null,
) {
    /** Algum card para mostrar; o [ano] sozinho não conta (D-39). */
    val temNumero: Boolean
        get() = presencaPct != null || projetosApresentados != null || cota != null || emendasEmpenhadas != null
}

/** Patrimônio declarado ao TSE num ano de eleição. */
data class Patrimonio(val ano: Int, val valor: Dinheiro)

/** Painel "Em números" do Perfil. `null` (ou lista vazia) = o servidor ainda não tem o dado (D-39). */
data class NumerosMandato(
    /** Até os 20 últimos dias com sessão, do mais antigo para o mais recente (D-46; `true` = presente). */
    val presencaUltimas: List<Boolean> = emptyList(),
    val cota: Dinheiro? = null,
    val emendasPagas: Dinheiro? = null,
    /** Só complementa a linha das pagas ("pagas / empenhadas"): sem [emendasPagas] não há linha. */
    val emendasEmpenhadas: Dinheiro? = null,
    val patrimonioTse: Patrimonio? = null,
    val votouComPartidoPct: Int? = null,
    val fontes: List<String> = emptyList(),
) {
    /** Alguma linha chave/valor para mostrar. */
    val temLinha: Boolean
        get() = cota != null || emendasPagas != null || patrimonioTse != null || votouComPartidoPct != null

    /** A grade de presença ou alguma linha; as [fontes] sozinhas não contam (D-39). */
    val temNumero: Boolean get() = presencaUltimas.isNotEmpty() || temLinha

    val presencas: Int get() = presencaUltimas.count { it }

    /** Posições (1-based, do mais antigo) dos dias ausentes. Ex.: `[6, 15]`. */
    val faltas: List<Int> get() = presencaUltimas.withIndex().filterNot { it.value }.map { it.index + 1 }
}

/** Perfil completo de um parlamentar. */
data class Pessoa(
    val id: PessoaId,
    val nome: String,
    val cargo: Cargo,
    val partido: String,
    val uf: String,
    val iniciais: String,
    val emExercicio: Boolean,
    val mandato: Mandato,
    val resumo: ResumoMandato = ResumoMandato(),
    val numeros: NumerosMandato = NumerosMandato(),
    val atualizadoEm: OffsetDateTime,
) {
    fun paraResumo(): PessoaResumo = PessoaResumo(id, nome, cargo, partido, uf, iniciais)
}
