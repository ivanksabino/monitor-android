package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.data.api.dto.BlocoDto
import dev.monitorcidadao.data.api.dto.NumerosDto
import dev.monitorcidadao.data.api.dto.PaginaPostsDto
import dev.monitorcidadao.data.api.dto.PessoaDto
import dev.monitorcidadao.data.api.dto.PessoaResumoDto
import dev.monitorcidadao.data.api.dto.PostDto
import dev.monitorcidadao.data.api.dto.ResumoDto
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Dinheiro
import dev.monitorcidadao.domain.Mandato
import dev.monitorcidadao.domain.NumerosMandato
import dev.monitorcidadao.domain.PaginaPosts
import dev.monitorcidadao.domain.Patrimonio
import dev.monitorcidadao.domain.Pessoa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaResumo
import dev.monitorcidadao.domain.Post
import dev.monitorcidadao.domain.PostBloco
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.PostTipo
import dev.monitorcidadao.domain.ResumoMandato
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

// DTO da API → entidade de domínio. Tolerância do contrato:
// - tipo de post desconhecido → PostTipo.Desconhecido (card genérico);
// - bloco desconhecido ou malformado → descartado;
// - post com id vazio ou data inválida → descartado (a página continua);
// - número que o servidor ainda não tem (ausente ou null) → null, nunca zero (D-39);
// - perfil com cargo desconhecido ou data inválida → DadosInvalidos (não há tela sem esses campos).

/** @throws AppException com [AppError.DadosInvalidos] quando o perfil não fecha com o contrato. */
fun PessoaDto.paraDominio(): Pessoa = Pessoa(
    id = PessoaId(id),
    nome = nome,
    cargo = cargoOuFalha(cargo),
    partido = partido,
    uf = uf,
    iniciais = iniciais,
    emExercicio = emExercicio,
    mandato = Mandato(mandato.inicio, mandato.fim, mandato.numero),
    resumo = resumo?.paraDominio() ?: ResumoMandato(),
    numeros = numeros?.paraDominio() ?: NumerosMandato(),
    atualizadoEm = dataIso(atualizadoEm) ?: throw AppException(AppError.DadosInvalidos),
)

private fun ResumoDto.paraDominio() = ResumoMandato(
    ano = ano,
    presencaPct = presencaPct,
    projetosApresentados = projetosApresentados,
    cota = cotaCentavos?.let(::Dinheiro),
    emendasEmpenhadas = emendasEmpenhadasCentavos?.let(::Dinheiro),
)

private fun NumerosDto.paraDominio() = NumerosMandato(
    presencaUltimas = presencaUltimas.orEmpty(),
    cota = cotaCentavos?.let(::Dinheiro),
    emendasPagas = emendasPagasCentavos?.let(::Dinheiro),
    emendasEmpenhadas = emendasEmpenhadasCentavos?.let(::Dinheiro),
    patrimonioTse = patrimonioOuNull(patrimonioTse?.ano, patrimonioTse?.centavos),
    votouComPartidoPct = votouComPartidoPct,
    fontes = fontes.orEmpty(),
)

/** O patrimônio só faz sentido com o ano da declaração e o valor: faltando um, não há dado. */
internal fun patrimonioOuNull(ano: Int?, centavos: Long?): Patrimonio? =
    if (ano != null && centavos != null) Patrimonio(ano, Dinheiro(centavos)) else null

/** `null` quando o cargo é desconhecido (o item é pulado na lista). */
fun PessoaResumoDto.paraDominioOuNull(): PessoaResumo? =
    Cargo.from(cargo)?.let { PessoaResumo(PessoaId(id), nome, it, partido, uf, iniciais) }

fun PaginaPostsDto.paraDominio(): PaginaPosts =
    PaginaPosts(itens = itens.mapNotNull { it.paraDominioOuNull() }, proximoCursor = proximoCursor)

fun PostDto.paraDominioOuNull(): Post? {
    if (id.isBlank()) return null
    val data = dataIso(publicadoEm) ?: return null
    return Post(
        id = PostId(id),
        tipo = PostTipo.from(tipo),
        pessoaId = PessoaId(pessoaId),
        publicadoEm = data,
        titulo = titulo,
        corpo = corpo,
        blocos = blocos.mapNotNull { it.paraDominioOuNull() },
        temExplicacao = temExplicacao,
    )
}

fun BlocoDto.paraDominioOuNull(): PostBloco? = when (this) {
    is BlocoDto.Placar -> PostBloco.Placar(sim, nao, abstencao)
    is BlocoDto.ValorDestaque -> PostBloco.ValorDestaque(Dinheiro(centavos), rotulo)
    is BlocoDto.Fonte -> PostBloco.Fonte(texto, url)
    is BlocoDto.Desconhecido -> null
}

/** ISO 8601 com fuso (`2027-03-12T18:40:00-03:00`). */
internal fun dataIso(texto: String): OffsetDateTime? = try {
    OffsetDateTime.parse(texto)
} catch (_: DateTimeParseException) {
    null
}

private fun cargoOuFalha(valor: String): Cargo = Cargo.from(valor) ?: throw AppException(AppError.DadosInvalidos)
