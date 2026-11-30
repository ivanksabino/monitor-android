package dev.monitorcidadao.data.repository.mapping

import dev.monitorcidadao.data.api.dto.EntendaDto
import dev.monitorcidadao.data.api.dto.EsferaDto
import dev.monitorcidadao.data.api.dto.LeituraDto
import dev.monitorcidadao.data.api.dto.PoderDto
import dev.monitorcidadao.domain.BlocoEntenda
import dev.monitorcidadao.domain.BlocoLeitura
import dev.monitorcidadao.domain.ConteudoDaEsfera
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.FonteLeitura
import dev.monitorcidadao.domain.Leitura
import dev.monitorcidadao.domain.LeituraResumo
import dev.monitorcidadao.domain.LinkEntenda
import dev.monitorcidadao.domain.MitoOuVerdade
import dev.monitorcidadao.domain.Poder
import dev.monitorcidadao.domain.PoderNaEsfera
import dev.monitorcidadao.domain.TipoBlocoEntenda

// Entenda: DTO → domínio. Tolerância do contrato (api.md § Entenda):
// - bloco de tipo desconhecido (ou sem texto) → ignorado, o card continua;
// - poder ou esfera desconhecidos → ignorados; esfera repetida → vale a primeira;
// - link com destino desconhecido ou sem texto → sem link;
// - mito sem pergunta → sem card de mito; leitura sem id ou título → fora da lista;
// - fonte sem URL http(s) → fora do rodapé (não há o que abrir).

fun EntendaDto.paraDominio(): ConteudoEntenda = ConteudoEntenda(
    esferas = esferas.mapNotNull { it.paraDominioOuNull() }.distinctBy { it.esfera }.sortedBy { it.esfera.ordinal },
    leituras = leituras.filter { it.id.isNotBlank() && it.titulo.isNotBlank() }.map { LeituraResumo(it.id, it.titulo) },
    atualizadoEm = atualizadoEm?.let(::dataIso),
)

private fun EsferaDto.paraDominioOuNull(): ConteudoDaEsfera? {
    val esfera = Esfera.de(esfera) ?: return null
    return ConteudoDaEsfera(
        esfera = esfera,
        onde = onde?.takeIf { it.isNotBlank() },
        nota = nota,
        poderes = poderes.mapNotNull { it.paraDominioOuNull() }.distinctBy { it.poder }.sortedBy { it.poder.ordinal },
        mito = mito?.takeIf { it.pergunta.isNotBlank() }?.let { MitoOuVerdade(it.pergunta, it.resposta) },
    )
}

private fun PoderDto.paraDominioOuNull(): PoderNaEsfera? {
    val poder = Poder.de(poder) ?: return null
    return PoderNaEsfera(
        poder = poder,
        nome = nome,
        quem = quem,
        existe = existe,
        blocos = blocos.mapNotNull { b ->
            TipoBlocoEntenda.de(b.tipo)?.takeIf { b.texto.isNotBlank() }?.let { BlocoEntenda(it, b.texto) }
        },
        link = link?.let { l -> DestinoEntenda.de(l.destino)?.takeIf { l.texto.isNotBlank() }?.let { LinkEntenda(it, l.texto) } },
    )
}

/** [id] é o do pedido (a chave do cache), não o que o documento repete. */
fun LeituraDto.paraDominio(id: String): Leitura = Leitura(
    id = id,
    titulo = titulo,
    atualizadoEm = atualizadoEm?.let(::dataIso),
    blocos = blocos.mapNotNull { b ->
        if (b.texto.isBlank()) return@mapNotNull null
        when (b.tipo) {
            "titulo" -> BlocoLeitura.Titulo(b.texto)
            "item" -> BlocoLeitura.Item(b.texto)
            "paragrafo" -> BlocoLeitura.Paragrafo(b.texto)
            else -> null
        }
    },
    fontes = fontes.filter { it.texto.isNotBlank() && (it.url.startsWith("https://") || it.url.startsWith("http://")) }
        .map { FonteLeitura(it.texto, it.url) },
)
