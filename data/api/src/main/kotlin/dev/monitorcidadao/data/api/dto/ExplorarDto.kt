package dev.monitorcidadao.data.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Explorar (api.md § Explorar, tela 03).

/** Item de pessoa de `/v1/bancada` e `/v1/busca`: `PessoaResumo` + presença. [presencaPct] pode faltar. */
@Serializable
data class PessoaComPresencaDto(
    @SerialName("id") val id: String,
    @SerialName("nome") val nome: String,
    @SerialName("cargo") val cargo: String,
    @SerialName("partido") val partido: String,
    @SerialName("uf") val uf: String,
    @SerialName("iniciais") val iniciais: String,
    @SerialName("presenca_pct") val presencaPct: Int? = null,
)

/** `GET /v1/bancada?uf=&casa=&cursor=`. `total` = bancada inteira; `proximo_cursor: null` = fim. */
@Serializable
data class BancadaDto(
    @SerialName("uf") val uf: String = "",
    @SerialName("casa") val casa: String = "",
    @SerialName("total") val total: Int = 0,
    @SerialName("itens") val itens: List<PessoaComPresencaDto> = emptyList(),
    @SerialName("proximo_cursor") val proximoCursor: String? = null,
    @SerialName("atualizado_em") val atualizadoEm: String? = null,
)

/** `GET /v1/busca?q=` (até 20 itens, sem paginação). */
@Serializable
data class BuscaDto(
    @SerialName("termo") val termo: String = "",
    @SerialName("itens") val itens: List<PessoaComPresencaDto> = emptyList(),
)
