package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.core.database.entity.DinheiroEntity
import dev.monitorcidadao.core.network.NetworkJson
import dev.monitorcidadao.data.api.dto.DinheiroDto
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.CategoriaGasto
import dev.monitorcidadao.domain.Cota
import dev.monitorcidadao.domain.DeclaracaoBens
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.EmendaMunicipio
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.FonteDado
import dev.monitorcidadao.domain.Fornecedor
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.OutrosMunicipios
import dev.monitorcidadao.domain.PatrimonioDeclarado
import dev.monitorcidadao.domain.PessoaId
import kotlinx.serialization.SerializationException

// Seção Dinheiro: DTO ↔ domínio e DTO ↔ linha do banco. Tolerância do contrato:
// - `casa` desconhecida → Câmara; `frequencia` desconhecida → só o nome da fonte;
// - categoria com `id` desconhecido → entra igual (mostra o `nome`);
// - mês fora de `AAAA-MM` ou fonte com data inválida → descartado (o resto continua);
// - documento sem `atualizado_em` válido → DadosInvalidos (o aviso de cache depende dele).

/** @throws AppException com [AppError.DadosInvalidos] quando o documento não fecha com o contrato. */
fun DinheiroDto.paraDominio(): DinheiroDaPessoa = paraDominioOuNull() ?: throw AppException(AppError.DadosInvalidos)

fun DinheiroDto.paraDominioOuNull(): DinheiroDaPessoa? {
    val atualizado = dataIso(atualizadoEm) ?: return null
    return DinheiroDaPessoa(
        pessoaId = PessoaId(pessoaId),
        ano = ano,
        casa = Casa.from(casa),
        cota = Cota(
            total = Dinheiro(cota.totalCentavos),
            mediaMensal = Dinheiro(cota.mediaMensalCentavos),
            meses = cota.meses.mapNotNull { m ->
                AnoMes.de(m.mes)?.let { MesCota(it, Dinheiro(m.centavos), m.maiorItem?.ifBlank { null }, m.nota?.ifBlank { null }) }
            }.sortedBy { it.mes },
            categorias = cota.categorias.map { CategoriaGasto(it.id, it.nome, Dinheiro(it.centavos)) },
            fornecedores = cota.fornecedores.map { Fornecedor(it.id, it.nome, it.categoria, it.notas, Dinheiro(it.centavos)) },
            notasTotal = cota.notasTotal,
            notasUrl = cota.notasUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
        ),
        emendas = Emendas(
            indicadas = Dinheiro(emendas.indicadasCentavos),
            pagas = Dinheiro(emendas.pagasCentavos),
            pagoPct = emendas.pagoPct.coerceIn(0, 100),
            porMunicipio = emendas.porMunicipio.map { EmendaMunicipio(it.ibge, it.municipio, it.area, Dinheiro(it.pagasCentavos)) },
            outros = emendas.outros?.let { OutrosMunicipios(it.municipios, Dinheiro(it.pagasCentavos)) },
        ),
        patrimonio = PatrimonioDeclarado(
            declaracoes = patrimonio.declaracoes.map { DeclaracaoBens(it.eleicao, Dinheiro(it.centavos)) }.sortedBy { it.eleicao },
            variacaoPct = patrimonio.variacaoPct,
        ),
        fontes = fontes.mapNotNull { f ->
            dataIso(f.atualizadoEm)?.let { FonteDado(f.cobre, f.nome, FonteDado.Frequencia.de(f.frequencia), it) }
        },
        atualizadoEm = atualizado,
    )
}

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
