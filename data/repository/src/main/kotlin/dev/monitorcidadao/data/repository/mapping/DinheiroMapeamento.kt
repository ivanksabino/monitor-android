package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.core.database.entity.DinheiroEntity
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.data.api.dto.CotaDto
import dev.monitorcidadao.data.api.dto.DinheiroDto
import dev.monitorcidadao.data.api.dto.EmendasDto
import dev.monitorcidadao.data.api.dto.PatrimonioDeclaradoDto
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.CategoriaGasto
import dev.monitorcidadao.domain.Cota
import dev.monitorcidadao.domain.DeclaracaoBens
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.EmendaDestino
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.Fornecedor
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.OutrosDestinos
import dev.monitorcidadao.domain.PatrimonioDeclarado
import dev.monitorcidadao.domain.PessoaId
import kotlinx.serialization.SerializationException

// Seção Dinheiro: DTO ↔ domínio e DTO ↔ linha do banco. Tolerância do contrato:
// - `casa` desconhecida → Câmara; `frequencia` desconhecida → só o nome da fonte;
// - categoria com `id` desconhecido → entra igual (mostra o `nome`);
// - mês fora de `AAAA-MM` ou fonte com data inválida → descartado (o resto continua);
// - bloco ausente ou `null` → `null` no domínio, nunca um bloco vazio (D-41);
// - documento sem `atualizado_em` válido → DadosInvalidos (o aviso de cache depende dele).

/** @throws AppException com [AppError.DadosInvalidos] quando o documento não fecha com o contrato. */
fun DinheiroDto.paraDominio(): DinheiroDaPessoa = paraDominioOuNull() ?: throw AppException(AppError.DadosInvalidos)

fun DinheiroDto.paraDominioOuNull(): DinheiroDaPessoa? {
    val atualizado = dataIso(atualizadoEm) ?: return null
    return DinheiroDaPessoa(
        pessoaId = PessoaId(pessoaId),
        ano = ano,
        casa = Casa.from(casa),
        cota = cota?.paraDominio(),
        emendas = emendas?.paraDominio(),
        patrimonio = patrimonio?.paraDominio(),
        fontes = fontes.mapNotNull { f ->
            dataIso(f.atualizadoEm)?.let { FonteDado(f.cobre, f.nome, FonteDado.Frequencia.de(f.frequencia), it) }
        },
        atualizadoEm = atualizado,
    )
}

private fun CotaDto.paraDominio() = Cota(
    total = Dinheiro(totalCentavos),
    mediaMensal = Dinheiro(mediaMensalCentavos),
    meses = meses.mapNotNull { m ->
        AnoMes.de(m.mes)?.let { MesCota(it, Dinheiro(m.centavos), m.maiorItem?.ifBlank { null }, m.nota?.ifBlank { null }) }
    }.sortedBy { it.mes },
    categorias = categorias.map { CategoriaGasto(it.id, it.nome, Dinheiro(it.centavos)) },
    fornecedores = fornecedores.map {
        Fornecedor(it.id, it.nome, it.categoria, it.notas, Dinheiro(it.centavos), it.cpf?.ifBlank { null })
    },
    notasTotal = notasTotal,
    notasUrl = notasUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
)

private fun EmendasDto.paraDominio() = Emendas(
    empenhadas = Dinheiro(empenhadasCentavos),
    pagas = Dinheiro(pagasCentavos),
    pagoPct = pagoPct.coerceIn(0, 100),
    porDestino = porDestino.map { EmendaDestino(it.uf, it.nome, it.area, Dinheiro(it.pagasCentavos)) },
    outros = outros?.let { OutrosDestinos(it.destinos, Dinheiro(it.pagasCentavos)) },
    nota = nota?.ifBlank { null },
)

private fun PatrimonioDeclaradoDto.paraDominio() = PatrimonioDeclarado(
    declaracoes = declaracoes.map { DeclaracaoBens(it.eleicao, Dinheiro(it.centavos)) }.sortedBy { it.eleicao },
    variacaoPct = variacaoPct,
)

/** O cache guarda o documento do contrato (o mesmo JSON que a API devolve). */
fun DinheiroDto.paraEntidade() = DinheiroEntity(
    pessoaId = pessoaId,
    ano = ano,
    json = NetworkJson.encodeToString(DinheiroDto.serializer(), this),
    atualizadoEm = atualizadoEm,
)

/** Linha que não decodifica (versão antiga, JSON corrompido) vira `null` = como se não houvesse cache. */
fun DinheiroEntity.paraDominioOuNull(): DinheiroDaPessoa? = try {
    NetworkJson.decodeFromString(DinheiroDto.serializer(), json).paraDominioOuNull()
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
