package dev.monitorcidadao.data.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// `GET /v1/pessoas/{id}/dinheiro` (api.md), nomes de campo exatamente como no JSON. Decodificação tolerante:
// campo desconhecido é ignorado (NetworkJson); lista ausente vira vazia; texto que pode faltar é opcional.
// Também é o formato gravado na coluna `json` da tabela `dinheiro` (o cache guarda o documento do contrato).

@Serializable
data class MesCotaDto(
    @SerialName("mes") val mes: String,
    @SerialName("centavos") val centavos: Long,
    @SerialName("maior_item") val maiorItem: String? = null,
    @SerialName("nota") val nota: String? = null,
)

@Serializable
data class CategoriaGastoDto(
    @SerialName("id") val id: String,
    @SerialName("nome") val nome: String,
    @SerialName("centavos") val centavos: Long,
)

@Serializable
data class FornecedorDto(
    @SerialName("id") val id: String,
    @SerialName("nome") val nome: String,
    @SerialName("categoria") val categoria: String = "",
    @SerialName("notas") val notas: Int = 0,
    @SerialName("centavos") val centavos: Long,
    /** Só em pessoa física (D-42). */
    @SerialName("cpf") val cpf: String? = null,
)

@Serializable
data class CotaDto(
    @SerialName("total_centavos") val totalCentavos: Long = 0,
    @SerialName("media_mensal_centavos") val mediaMensalCentavos: Long = 0,
    @SerialName("meses") val meses: List<MesCotaDto> = emptyList(),
    @SerialName("categorias") val categorias: List<CategoriaGastoDto> = emptyList(),
    @SerialName("fornecedores") val fornecedores: List<FornecedorDto> = emptyList(),
    @SerialName("notas_total") val notasTotal: Int = 0,
    @SerialName("notas_url") val notasUrl: String? = null,
)

@Serializable
data class EmendaDestinoDto(
    @SerialName("uf") val uf: String? = null,
    @SerialName("nome") val nome: String,
    @SerialName("area") val area: String = "",
    @SerialName("pagas_centavos") val pagasCentavos: Long,
)

@Serializable
data class OutrosDestinosDto(
    @SerialName("destinos") val destinos: Int,
    @SerialName("pagas_centavos") val pagasCentavos: Long,
)

@Serializable
data class EmendasDto(
    @SerialName("empenhadas_centavos") val empenhadasCentavos: Long = 0,
    @SerialName("pagas_centavos") val pagasCentavos: Long = 0,
    @SerialName("pago_pct") val pagoPct: Int = 0,
    @SerialName("por_destino") val porDestino: List<EmendaDestinoDto> = emptyList(),
    @SerialName("outros") val outros: OutrosDestinosDto? = null,
    @SerialName("nota") val nota: String? = null,
)

@Serializable
data class DeclaracaoBensDto(
    @SerialName("eleicao") val eleicao: Int,
    @SerialName("centavos") val centavos: Long,
)

@Serializable
data class PatrimonioDeclaradoDto(
    @SerialName("declaracoes") val declaracoes: List<DeclaracaoBensDto> = emptyList(),
    @SerialName("variacao_pct") val variacaoPct: Int? = null,
)

@Serializable
data class FonteDadoDto(
    @SerialName("cobre") val cobre: String,
    @SerialName("nome") val nome: String,
    @SerialName("frequencia") val frequencia: String,
    @SerialName("atualizado_em") val atualizadoEm: String,
)

/** `GET /v1/pessoas/{id}/dinheiro`. Bloco `null` = ausente (D-41); bloco vazio tem listas vazias e totais 0. */
@Serializable
data class DinheiroDto(
    @SerialName("pessoa_id") val pessoaId: String,
    @SerialName("ano") val ano: Int,
    @SerialName("casa") val casa: String = "",
    @SerialName("cota") val cota: CotaDto? = null,
    @SerialName("emendas") val emendas: EmendasDto? = null,
    @SerialName("patrimonio") val patrimonio: PatrimonioDeclaradoDto? = null,
    @SerialName("fontes") val fontes: List<FonteDadoDto> = emptyList(),
    @SerialName("atualizado_em") val atualizadoEm: String,
)
