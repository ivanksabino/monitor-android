package dev.monitorcidadao.feature.explorar

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.R as DsR
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.component.Avatar
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.PessoaComPresenca

/**
 * Cargo tipado → texto localizado (os textos são do DesignSystem, o mapeamento é da feature). Mesmo mapeamento das
 * outras features que mostram pessoa (feature não importa feature).
 */
@StringRes
internal fun Cargo.rotulo(): Int = when (this) {
    Cargo.DeputadaFederal -> DsR.string.ds_cargo_deputada_federal
    Cargo.DeputadoFederal -> DsR.string.ds_cargo_deputado_federal
    Cargo.Senadora -> DsR.string.ds_cargo_senadora
    Cargo.Senador -> DsR.string.ds_cargo_senador
}

@Composable
internal fun Cargo.texto(): String = stringResource(rotulo())

/** Tipografia da prancha: nome 16/700, valor em serifa 18/700, rótulo 12 (todos em sp, seguem o fontScale). */
internal object ExplorarType {
    val nome = MonitorType.label.copy(fontSize = 16.sp)
    val valor = MonitorType.headline.copy(fontSize = 18.sp)
    val rotulo = MonitorType.caption.copy(fontSize = 12.sp)
    val linkCard = MonitorType.label.copy(fontSize = 14.sp)
    val tema = MonitorType.headline.copy(fontSize = 18.sp)
}

/**
 * Linha de pessoa (bancada, busca e lista completa): avatar de iniciais 44 (decorativo) + nome + subtítulo + à direita
 * a presença em serifa ("92%") e o rótulo ("presença"). A linha inteira é UM botão com [falado]
 * ("Ana Ribeiro, Deputada federal, PEX, 92% de presença"); id, nome e papel no mesmo nó (BUG-006). Mínimo 64 dp.
 * Sem presença (pessoa sem dias com sessão), só nome e cargo.
 */
@Composable
internal fun PessoaLinha(
    pessoa: PessoaComPresenca,
    comUf: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    val resumo = pessoa.pessoa
    val cargo = resumo.cargo.texto()
    val subtitulo = if (comUf) {
        format.subtituloPessoa(cargo, resumo.partido, resumo.uf)
    } else {
        stringResource(R.string.explorar_pessoa_subtitulo, cargo, resumo.partido)
    }
    val base = if (comUf) {
        format.pessoaFalada(resumo.nome, cargo, resumo.partido, resumo.uf)
    } else {
        stringResource(R.string.explorar_pessoa_falada, resumo.nome, cargo, resumo.partido)
    }
    val presenca = pessoa.presencaPct?.let(format::percentual)
    val falado = presenca?.let { stringResource(R.string.explorar_pessoa_presenca_falada, base, it) } ?: base
    Row(
        modifier = modifier
            .testTag(tag)
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(iniciais = resumo.iniciais, size = MonitorSize.avatarSmall)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(resumo.nome, style = ExplorarType.nome, color = colors.ink)
            Text(subtitulo, style = MonitorType.caption, color = colors.muted)
        }
        if (presenca != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text(presenca, style = ExplorarType.valor, color = colors.ink)
                Text(stringResource(R.string.explorar_presenca_rotulo), style = ExplorarType.rotulo, color = colors.muted)
            }
        }
    }
}

/** Card da prancha: `bg/surface`, raio 16, borda `line/border`. */
@Composable
internal fun CartaoExplorar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = Monitor.colors
    val shape = RoundedCornerShape(MonitorRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(MonitorSize.cardBorder, colors.border, shape),
        content = content,
    )
}

/** Divisória entre linhas do card (decorativa, fora da árvore). */
@Composable
internal fun Divisoria() {
    Box(Modifier.fillMaxWidth().height(MonitorSize.cardBorder).background(Monitor.colors.border))
}

/**
 * Botão só de texto (accent, 700), como "Mudar estado": alvo de 48 dp; id, nome e papel no mesmo nó.
 * [focoDeRetorno] recebe o foco de volta quando a sheet que ele abriu fecha (a11y §4).
 */
@Composable
internal fun BotaoTexto(
    texto: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    focoDeRetorno: FocusRequester? = null,
) {
    Box(
        modifier = modifier
            .then(if (focoDeRetorno != null) Modifier.focusRequester(focoDeRetorno).focusProperties { canFocus = true } else Modifier)
            .testTag(tag)
            .defaultMinSize(minWidth = MonitorTouch.minTarget, minHeight = MonitorTouch.minTarget)
            .clip(RoundedCornerShape(MonitorRadius.sm))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { text = AnnotatedString(texto) }
            .padding(horizontal = MonitorSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, style = MonitorType.label.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = Monitor.colors.accent)
    }
}

/**
 * Offline com cache: aviso discreto, UM elemento ("Mostrando dados salvos"), com ícone decorativo e fundo
 * `segment/track`, igual ao do Perfil (D-17).
 */
@Composable
internal fun AvisoDadosSalvos(tag: String, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val texto = stringResource(R.string.explorar_dados_salvos)
    Row(
        modifier = modifier
            .testTag(tag)
            .a11yElement(texto)
            .clip(RoundedCornerShape(MonitorRadius.md))
            .background(colors.segmentTrack)
            .padding(horizontal = MonitorSpacing.md, vertical = MonitorSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MonitorIcons.SemNuvem, contentDescription = null, tint = colors.body, modifier = Modifier.size(MonitorSize.iconSmall))
        Text(text = texto, style = MonitorType.caption, color = colors.body)
    }
}
