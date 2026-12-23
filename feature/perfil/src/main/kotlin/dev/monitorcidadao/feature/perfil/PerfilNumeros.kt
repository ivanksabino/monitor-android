package dev.monitorcidadao.feature.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.component.DataRow
import dev.monitorcidadao.core.designsystem.component.PresenceGrid
import dev.monitorcidadao.core.designsystem.component.StatCard
import dev.monitorcidadao.core.designsystem.component.VisuallyHiddenHeading
import dev.monitorcidadao.core.designsystem.format.quantidadePlural
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.layout.AdaptiveGrid
import dev.monitorcidadao.domain.NumerosMandato
import dev.monitorcidadao.domain.Pessoa
import dev.monitorcidadao.domain.ResumoMandato

@Immutable
private data class StatItem(val chave: String, val valor: String, val legenda: String, val falado: String)

/** Linha chave/valor do card Em números, já formatada. */
@Immutable
private data class LinhaDeDado(val chave: String, val valor: String, val falado: String)

/**
 * Resumo: grade 2×2 (1 coluna em fonte de acessibilidade). Cada card é UM elemento com texto humano
 * ("112 mil reais da cota em 2027"). Título h2 só para o leitor ("Resumo do mandato em 2027").
 * Número que o servidor ainda não tem não vira card; sem nenhum, só o aviso (D-39).
 */
@Composable
internal fun ResumoGrade(pessoa: Pessoa) {
    val r = pessoa.resumo
    if (!r.temNumero) return NumerosIndisponiveis()
    val itens = itensDoResumo(r)
    Column(Modifier.fillMaxWidth().padding(horizontal = MonitorSpacing.md).padding(top = MonitorSpacing.sm)) {
        VisuallyHiddenHeading(
            r.ano?.let { stringResource(R.string.perfil_resumo_titulo, it) } ?: stringResource(R.string.perfil_resumo_titulo_sem_ano),
        )
        AdaptiveGrid(items = itens) { item, modifier ->
            StatCard(
                value = item.valor,
                caption = item.legenda,
                accessibilityLabel = item.falado,
                modifier = modifier.testTag(PerfilTags.stat(item.chave)),
            )
        }
    }
}

@Composable
private fun itensDoResumo(r: ResumoMandato): List<StatItem> {
    val format = rememberMonitorFormat()
    return listOfNotNull(
        r.presencaPct?.let {
            val presenca = format.percentual(it)
            StatItem(
                chave = "presenca",
                valor = presenca,
                legenda = stringResource(R.string.perfil_stat_presenca_legenda),
                falado = stringResource(R.string.perfil_stat_presenca_a11y, presenca),
            )
        },
        r.projetosApresentados?.let { projetos ->
            StatItem(
                chave = "projetos",
                valor = projetos.toString(),
                legenda = pluralStringResource(R.plurals.perfil_stat_projetos_legenda, quantidadePlural(projetos)),
                falado = pluralStringResource(R.plurals.perfil_stat_projetos_a11y, quantidadePlural(projetos), projetos),
            )
        },
        r.cota?.let { cota ->
            val ano = r.ano
            val porExtenso = format.moedaPorExtenso(cota.centavos)
            StatItem(
                chave = "cota",
                valor = format.moedaCompacta(cota.centavos),
                legenda = if (ano != null) {
                    stringResource(R.string.perfil_stat_cota_legenda, ano)
                } else {
                    stringResource(R.string.perfil_stat_cota_legenda_sem_ano)
                },
                falado = if (ano != null) {
                    stringResource(R.string.perfil_stat_cota_a11y, porExtenso, ano)
                } else {
                    stringResource(R.string.perfil_stat_cota_a11y_sem_ano, porExtenso)
                },
            )
        },
        r.emendasEmpenhadas?.let { emendas ->
            StatItem(
                chave = "emendas",
                valor = format.moedaCompacta(emendas.centavos),
                legenda = stringResource(R.string.perfil_stat_emendas_legenda),
                falado = stringResource(R.string.perfil_stat_emendas_a11y, format.moedaPorExtenso(emendas.centavos)),
            )
        },
    )
}

/** Segmento sem nenhum número (D-39): só este texto, UMA parada do leitor, sem título nem anúncio. */
@Composable
private fun NumerosIndisponiveis() {
    Text(
        text = stringResource(R.string.perfil_numeros_indisponiveis),
        style = MonitorType.body,
        color = Monitor.colors.body,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MonitorSpacing.lg)
            .padding(top = MonitorSpacing.md)
            .testTag(PerfilTags.NUMEROS_INDISPONIVEIS),
    )
}

/**
 * Em números: card escuro, fonte mono. h2 só para o leitor ("Números do mandato", no mesmo nível do h2
 * do Resumo, D-15); o overline da presença é visual (não é cabeçalho: a grade já fala "Presente em 18 dos
 * últimos 20 dias com sessão…", como no iOS); a grade é UMA imagem com resumo; cada linha chave/valor é UM
 * elemento com o nome humano da chave técnica. O que o servidor ainda não tem não é desenhado (D-39).
 */
@Composable
internal fun EmNumerosCard(pessoa: Pessoa) {
    val n = pessoa.numeros
    if (!n.temNumero) return NumerosIndisponiveis()
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    val temPresenca = n.presencaUltimas.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        VisuallyHiddenHeading(
            stringResource(R.string.perfil_numeros_titulo),
            Modifier.padding(horizontal = MonitorSpacing.md),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MonitorSpacing.md)
                .padding(top = MonitorSpacing.sm)
                .clip(RoundedCornerShape(MonitorRadius.lg))
                .background(colors.dataBg)
                .padding(MonitorSpacing.lg),
        ) {
            if (temPresenca) Presenca(n.presencaUltimas)
            if (n.temLinha) {
                Column(
                    modifier = Modifier.padding(top = if (temPresenca) 14.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
                ) {
                    linhasDosNumeros(n, pessoa.resumo.ano).forEachIndexed { i, linha ->
                        DataRow(
                            chave = linha.chave,
                            valor = linha.valor,
                            accessibilityLabel = linha.falado,
                            // Sem a presença em cima, a primeira linha não tem do que se separar.
                            showDivider = temPresenca || i > 0,
                        )
                    }
                }
            }
            if (n.fontes.isNotEmpty()) {
                val visual = n.fontes.joinToString(stringResource(R.string.perfil_numeros_fontes_separador)) { it.lowercase(format.locale) }
                Text(
                    text = stringResource(R.string.perfil_numeros_fontes, visual),
                    style = MonitorType.data.copy(fontSize = MonitorType.caption.fontSize * (11f / 13f)),
                    color = colors.dataMuted,
                    modifier = Modifier
                        .padding(top = MonitorSpacing.md)
                        .a11yElement(stringResource(R.string.perfil_numeros_fontes_a11y, format.listaFalada(n.fontes))),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Presenca(dias: List<Boolean>) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(MonitorSpacing.xs),
    ) {
        // Overline e placar "18/20" são visuais: o resumo falado da grade já diz os dois (D-15).
        Text(
            text = pluralStringResource(R.plurals.perfil_numeros_presenca_overline, dias.size, dias.size).uppercase(format.locale),
            style = MonitorType.overline,
            color = colors.dataMuted,
            modifier = Modifier.padding(end = MonitorSpacing.md).decorative(),
        )
        Text(format.placarPresenca(dias), style = MonitorType.data, color = colors.dataInk, modifier = Modifier.decorative())
    }
    PresenceGrid(dias, Modifier.padding(top = 10.dp).testTag(PerfilTags.PRESENCA))
}

/** [ano] é o do resumo (a cota é do ano corrente do mandato); sem ele a chave fica só `cota`. */
@Composable
private fun linhasDosNumeros(n: NumerosMandato, ano: Int?): List<LinhaDeDado> {
    val format = rememberMonitorFormat()
    return listOfNotNull(
        n.cota?.let { cota ->
            val porExtenso = format.moedaPorExtenso(cota.centavos)
            LinhaDeDado(
                chave = if (ano != null) {
                    stringResource(R.string.perfil_numeros_cota_chave, ano)
                } else {
                    stringResource(R.string.perfil_numeros_cota_chave_sem_ano)
                },
                valor = format.moedaCompleta(cota.centavos),
                falado = if (ano != null) {
                    stringResource(R.string.perfil_numeros_cota_a11y, ano, porExtenso)
                } else {
                    stringResource(R.string.perfil_numeros_cota_a11y_sem_ano, porExtenso)
                },
            )
        },
        n.emendasPagas?.let { pagas ->
            val empenhadas = n.emendasEmpenhadas
            val chave = stringResource(R.string.perfil_numeros_emendas_chave)
            if (empenhadas != null) {
                LinhaDeDado(
                    chave = chave,
                    valor = stringResource(
                        R.string.perfil_numeros_emendas_valor,
                        format.moedaCompacta(pagas.centavos),
                        format.moedaCompacta(empenhadas.centavos),
                    ),
                    falado = stringResource(
                        R.string.perfil_numeros_emendas_a11y,
                        format.moedaPorExtenso(pagas.centavos),
                        format.moedaPorExtenso(empenhadas.centavos),
                    ),
                )
            } else {
                LinhaDeDado(
                    chave = chave,
                    valor = format.moedaCompacta(pagas.centavos),
                    falado = stringResource(R.string.perfil_numeros_emendas_a11y_so_pagas, format.moedaPorExtenso(pagas.centavos)),
                )
            }
        },
        n.patrimonioTse?.let { patrimonio ->
            LinhaDeDado(
                chave = stringResource(R.string.perfil_numeros_patrimonio_chave, patrimonio.ano),
                valor = format.moedaCompleta(patrimonio.valor.centavos),
                falado = stringResource(
                    R.string.perfil_numeros_patrimonio_a11y,
                    patrimonio.ano,
                    format.moedaPorExtenso(patrimonio.valor.centavos),
                ),
            )
        },
        n.votouComPartidoPct?.let {
            val pct = format.percentual(it)
            LinhaDeDado(
                chave = stringResource(R.string.perfil_numeros_votou_chave),
                valor = pct,
                falado = stringResource(R.string.perfil_numeros_votou_a11y, pct),
            )
        },
    )
}
