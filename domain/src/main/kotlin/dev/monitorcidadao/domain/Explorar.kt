package dev.monitorcidadao.domain

import java.time.OffsetDateTime

// Aba Explorar (tela 03, `GET /v1/bancada` e `GET /v1/busca`): só federal (Câmara e Senado).

/**
 * Unidade da federação pela sigla do contrato (`PB`, `PE`…). O nome por extenso é texto localizado (DesignSystem).
 * [from] aceita só a sigla em maiúsculas, como o contrato ("UF em maiúsculas; inválida → só seleciona a aba").
 */
enum class UF {
    AC, AL, AP, AM, BA, CE, DF, ES, GO, MA, MT, MS, MG, PA, PB, PR, PE, PI, RJ, RN, RS, RO, RR, SC, SP, SE, TO;

    val sigla: String get() = name

    companion object {
        /** Estado da primeira abertura (sem localização, sem pedir permissão): o da fixture. */
        val PADRAO: UF = PB

        fun from(sigla: String): UF? = entries.firstOrNull { it.name == sigla }
    }
}

/**
 * Pessoa numa lista do Explorar (bancada e busca): o resumo de sempre + a presença no ano. [presencaPct] é `null`
 * quando a pessoa ainda não teve dias com sessão: a linha mostra só nome e cargo.
 */
data class PessoaComPresenca(val pessoa: PessoaResumo, val presencaPct: Int?) {
    val id: PessoaId get() = pessoa.id
}

/**
 * Primeira página da bancada federal de uma UF numa casa, em ordem alfabética (a do servidor). [total] é o tamanho da
 * bancada inteira (o card mostra as 3 primeiras e "Ver os 12…"); [proximoCursor] continua a lista completa.
 * [atualizadoEm] pode faltar (UF sem bancada na fixture).
 */
data class Bancada(
    val uf: UF,
    val casa: Casa,
    val total: Int,
    val pessoas: List<PessoaComPresenca>,
    val proximoCursor: String?,
    val atualizadoEm: OffsetDateTime?,
)
