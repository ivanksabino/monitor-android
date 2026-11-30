package dev.monitorcidadao.data.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Entenda (api.md § Entenda, tela 04). Tolerante: tudo com padrão, `tipo` em texto (o desconhecido é descartado no
// mapeamento, nunca derruba o documento).

/** Bloco de um card (`faz`, `nao_faz`, `deve`, `voce_pode`) ou da leitura (`titulo`, `item`, `paragrafo`). */
@Serializable
data class BlocoTextoDto(
    @SerialName("tipo") val tipo: String = "",
    @SerialName("texto") val texto: String = "",
)

@Serializable
data class LinkEntendaDto(
    @SerialName("destino") val destino: String = "",
    @SerialName("texto") val texto: String = "",
)

@Serializable
data class PoderDto(
    @SerialName("poder") val poder: String = "",
    @SerialName("nome") val nome: String = "",
    @SerialName("quem") val quem: String = "",
    @SerialName("existe") val existe: Boolean = true,
    @SerialName("blocos") val blocos: List<BlocoTextoDto> = emptyList(),
    @SerialName("link") val link: LinkEntendaDto? = null,
)

@Serializable
data class MitoDto(
    @SerialName("pergunta") val pergunta: String = "",
    @SerialName("resposta") val resposta: String = "",
)

@Serializable
data class EsferaDto(
    @SerialName("esfera") val esfera: String = "",
    @SerialName("onde") val onde: String? = null,
    @SerialName("nota") val nota: String = "",
    @SerialName("poderes") val poderes: List<PoderDto> = emptyList(),
    @SerialName("mito") val mito: MitoDto? = null,
)

@Serializable
data class LeituraResumoDto(
    @SerialName("id") val id: String = "",
    @SerialName("titulo") val titulo: String = "",
)

/** `GET /v1/entenda`. */
@Serializable
data class EntendaDto(
    @SerialName("atualizado_em") val atualizadoEm: String? = null,
    @SerialName("esferas") val esferas: List<EsferaDto> = emptyList(),
    @SerialName("leituras") val leituras: List<LeituraResumoDto> = emptyList(),
)

@Serializable
data class FonteLeituraDto(
    @SerialName("texto") val texto: String = "",
    @SerialName("url") val url: String = "",
)

/** `GET /v1/entenda/leituras/{id}`. */
@Serializable
data class LeituraDto(
    @SerialName("id") val id: String = "",
    @SerialName("titulo") val titulo: String = "",
    @SerialName("atualizado_em") val atualizadoEm: String? = null,
    @SerialName("blocos") val blocos: List<BlocoTextoDto> = emptyList(),
    @SerialName("fontes") val fontes: List<FonteLeituraDto> = emptyList(),
)
