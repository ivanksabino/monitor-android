package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.core.database.entity.BancadaEntity
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.data.api.dto.BancadaDto
import dev.monitorcidadao.data.api.dto.PessoaComPresencaDto
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaComPresenca
import dev.monitorcidadao.domain.PessoaResumo
import dev.monitorcidadao.domain.UF
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

// Explorar: DTO ↔ domínio e DTO ↔ linha do banco. Tolerância do contrato:
// - item com cargo desconhecido ou id vazio → pulado (a lista continua);
// - `presenca_pct` ausente ou fora de 0..100 → sem presença (a linha mostra só nome e cargo);
// - `total` menor que os itens recebidos → o número de itens (o card nunca diz "2" mostrando 3);
// - `atualizado_em` ausente ou inválido → sem data.

fun PessoaComPresencaDto.paraDominioOuNull(): PessoaComPresenca? {
    if (id.isBlank()) return null
    val cargo = Cargo.from(cargo) ?: return null
    return PessoaComPresenca(
        PessoaResumo(PessoaId(id), nome, cargo, partido, uf, iniciais),
        presencaPct?.takeIf { it in 0..100 },
    )
}

/** [uf] e [casa] são os do pedido (a chave do cache), não os que o documento repete. */
fun BancadaDto.paraDominio(uf: UF, casa: Casa): Bancada {
    val pessoas = itens.mapNotNull { it.paraDominioOuNull() }
    return Bancada(
        uf = uf,
        casa = casa,
        total = total.coerceAtLeast(pessoas.size),
        pessoas = pessoas,
        proximoCursor = proximoCursor,
        atualizadoEm = atualizadoEm?.let(::dataIso),
    )
}

private val itensSerializer = ListSerializer(PessoaComPresencaDto.serializer())

/** O cache guarda os itens no formato do contrato (o mesmo JSON que a API devolve). */
fun BancadaDto.paraEntidade(uf: UF, casa: Casa, salvoEm: Long) = BancadaEntity(
    uf = uf.sigla,
    casa = casa.valorApi,
    total = total,
    json = NetworkJson.encodeToString(itensSerializer, itens),
    proximoCursor = proximoCursor,
    atualizadoEm = atualizadoEm,
    salvoEm = salvoEm,
)

/** Linha que não decodifica (versão antiga, JSON corrompido) vira `null` = como se não houvesse cache. */
fun BancadaEntity.paraDominioOuNull(): Bancada? {
    val ufDominio = UF.from(uf) ?: return null
    val casaDominio = Casa.entries.firstOrNull { it.valorApi == casa } ?: return null
    val itens = try {
        NetworkJson.decodeFromString(itensSerializer, json)
    } catch (_: SerializationException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    return BancadaDto(uf, casa, total, itens, proximoCursor, atualizadoEm).paraDominio(ufDominio, casaDominio)
}
