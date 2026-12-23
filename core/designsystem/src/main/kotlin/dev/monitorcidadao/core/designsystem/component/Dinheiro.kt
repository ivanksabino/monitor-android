package dev.monitorcidadao.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.R
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.a11y.isAccessibilityFontScale
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat

// Componentes da seção Dinheiro do Perfil (telas/02-dinheiro.md § Componentes novos), mesmos nomes do iOS.
// Recebem texto já localizado: o DesignSystem não conhece o Domain.

/** Texto das linhas dos cards (14 no protótipo), derivado do body para seguir o fontScale. */
private val RowText = MonitorType.body.copy(fontSize = 14.sp, lineHeight = (14 * 1.4).sp)
private val RowTextBold = RowText.copy(fontWeight = FontWeight.Bold)

/** Linhas da lista de meses e do gráfico a partir daqui (D-27): fontScale ≥ 1,5. */
const val CHART_AS_LIST_FONT_SCALE = 1.5f

/** Barra de proporção horizontal (trilho + preenchimento). */
object ProportionBarDefaults {
    enum class Fill { Accent, Neutral }
    enum class Track { Canvas, Segment }
}

/**
 * Barra de proporção (categoria da cota, progresso das emendas).
 * - **Decorativa** (`accessibilityLabel == null`): fora da árvore (a linha já fala o percentual).
 * - **Informativa**: UM elemento **imagem** ("37% do valor empenhado em emendas já foi pago").
 * Cor nunca sozinha: o percentual também está no texto ao lado.
 */
@Composable
fun ProportionBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 8.dp,
    fill: ProportionBarDefaults.Fill = ProportionBarDefaults.Fill.Accent,
    track: ProportionBarDefaults.Track = ProportionBarDefaults.Track.Canvas,
    accessibilityLabel: String? = null,
) {
    val colors = Monitor.colors
    val shape = RoundedCornerShape(height / 2)
    val semantica = if (accessibilityLabel != null) Modifier.a11yElement(accessibilityLabel, Role.Image) else Modifier.decorative()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(semantica)
            .clip(shape)
            .background(if (track == ProportionBarDefaults.Track.Canvas) colors.canvas else colors.segmentTrack),
    ) {
        val f = fraction.takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: 0f
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (fill == ProportionBarDefaults.Fill.Accent) colors.accent else colors.graphNeutral),
            )
        }
    }
}

/** Barra decorativa dentro de uma [ValueRow]. */
@Immutable
data class Proportion(val fraction: Float, val fill: ProportionBarDefaults.Fill)

/**
 * Linha nome → valor (categoria, fornecedor, destino). **Uma parada por linha**, na ordem rótulo → descrição →
 * valor (a11y §9) em [accessibilityLabel]. A barra de proporção dentro dela é decorativa. Em fonte de
 * acessibilidade o valor desce para baixo do nome (a11y §13). [secondaryDetail]: linha própria abaixo de [detail].
 */
@Composable
fun ValueRow(
    title: String,
    value: String,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    titleBold: Boolean = false,
    detail: String? = null,
    proportion: Proportion? = null,
    showsDivider: Boolean = false,
    secondaryDetail: String? = null,
    verticalPadding: Dp = 0.dp, // entre a divisória e o texto; por fora (no modifier) a divisória cola no título
) {
    val colors = Monitor.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (showsDivider) drawLine(colors.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            }
            .a11yElement(accessibilityLabel)
            .padding(vertical = verticalPadding),
    ) {
        val nome: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                Text(title, style = if (titleBold) RowTextBold else RowText, color = colors.ink)
                if (detail != null) Text(detail, style = RowText, color = colors.muted)
                if (secondaryDetail != null) Text(secondaryDetail, style = RowText, color = colors.muted)
            }
        }
        val valor: @Composable () -> Unit = { Text(value, style = RowTextBold, color = colors.ink) }
        if (isAccessibilityFontScale()) {
            nome(Modifier.fillMaxWidth())
            valor()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
                nome(Modifier.weight(1f))
                valor()
            }
        }
        if (proportion != null) {
            ProportionBar(
                fraction = proportion.fraction,
                fill = proportion.fill,
                modifier = Modifier.padding(top = MonitorSpacing.xs),
            )
        }
    }
}

/**
 * Bloco de valor com legenda (patrimônio por eleição): legenda `caption` + valor serifa 22. **Um** elemento,
 * valor primeiro (D-22): "980 mil reais, declarado ao TSE na eleição de 2022". Numa grade, use [AdaptiveGrid]
 * (2 colunas → 1 em fonte de acessibilidade).
 */
@Composable
fun ValueTile(caption: String, value: String, accessibilityLabel: String, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .a11yElement(accessibilityLabel)
            .clip(RoundedCornerShape(MonitorRadius.md))
            .background(colors.canvas)
            .padding(MonitorSpacing.md),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(caption, style = MonitorType.caption, color = colors.muted)
        Text(value, style = MonitorType.headline, color = colors.ink)
    }
}

/**
 * Card de nota explicativa ("Como ler"): fundo `data/bg`, texto `data/ink`, overline `data/muted` (fixos nos dois
 * temas), raio 16. **Um** elemento ("Como ler. Cota não é salário. …"); o overline **não** é cabeçalho (D-15).
 */
@Composable
fun NoteCard(overline: String, text: String, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val locale = rememberMonitorFormat().locale
    Column(
        modifier = modifier
            .fillMaxWidth()
            .a11yElement(stringResource(R.string.ds_nota_a11y, overline, text))
            .clip(RoundedCornerShape(MonitorRadius.lg))
            .background(colors.dataBg)
            .padding(MonitorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(overline.uppercase(locale), style = MonitorType.overline, color = colors.dataMuted)
        Text(text, style = RowText, color = colors.dataInk)
    }
}

/**
 * Link para fora do app ("Ver as 214 notas na Câmara"). Nome = texto visível primeiro e o aviso no fim, "Ver as 214
 * notas na Câmara. Abre fora do app" (D-33, WCAG 2.5.3), sem dica extra repetindo o aviso; papel de botão (o Compose
 * não tem papel de link). Ícone de seta diagonal decorativo. 48 dp.
 */
@Composable
fun ExternalLinkRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val falado = stringResource(R.string.ds_link_abre_fora, title)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .drawBehind { drawLine(colors.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .clickable(role = Role.Button, onClick = onClick)
            // testTag, nome, papel e ação no MESMO nó; os filhos saem da árvore (BUG-006).
            .clearAndSetSemantics { contentDescription = falado },
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = RowTextBold, color = colors.accent, modifier = Modifier.weight(1f))
        Icon(MonitorIcons.LinkExterno, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.iconSmall))
    }
}

/** Um mês do [MonthBarChart]. */
@Immutable
data class MonthBarItem(
    /** testTag da barra (ex.: `dinheiro_cota_mes_2027-03`). */
    val testTag: String,
    /** Sigla visual no eixo ("M"); fora da árvore. */
    val sigla: String,
    /** Nome visível na lista de meses (fonte grande): "Março". */
    val nome: String,
    /** Valor visível na lista de meses: "R$ 14,2 mil". */
    val valor: String,
    /** Altura relativa ao maior mês (0..1). */
    val proporcao: Float,
    /** "Março, 14,2 mil reais" (o selecionado vai na semântica, não no label). */
    val accessibilityLabel: String,
)

private val BarArea = 132.dp
private val BarMax = 120.dp
private val BarGap = 4.dp

/**
 * Gráfico de barras mensal com seleção de mês. Acessibilidade em **dois níveis** (02-dinheiro.md):
 * 1. um elemento **imagem** com o resumo ([summary]), antes das barras;
 * 2. as barras no **contrato de abas** (a11y §5): contêiner `selectableGroup()` com nome [groupLabel], cada barra
 *    `selectable(role = Role.Tab)` com o selecionado na semântica e a posição "3 de 10" nativa; troca
 *    idempotente (tocar na selecionada não chama [onSelect]). Siglas fora da árvore.
 *
 * Alvo: a coluna inteira (≈ 30 × 132 dp; exceção à regra de 48 dp aceita no D-27, passa no AA 24 × 24).
 * Com fontScale ≥ [CHART_AS_LIST_FONT_SCALE] o gráfico vira **lista de meses** (D-27), com uma parada por mês,
 * os mesmos testTags e o mesmo contrato; a seleção leva uma marca além da cor.
 */
@Composable
fun MonthBarChart(
    items: List<MonthBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    summary: String,
    summaryTestTag: String,
    groupLabel: String,
    groupTestTag: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        // Resumo como imagem, antes das barras: 1 dp de altura (o desenho já está logo abaixo).
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .testTag(summaryTestTag)
                .a11yElement(summary, Role.Image),
        )
        val grupo = Modifier
            .fillMaxWidth()
            .testTag(groupTestTag)
            .selectableGroup()
            .semantics { contentDescription = groupLabel }
        if (LocalDensity.current.fontScale >= CHART_AS_LIST_FONT_SCALE) {
            ListaDeMeses(items, selectedIndex, onSelect, grupo)
        } else {
            Barras(items, selectedIndex, onSelect, grupo)
        }
    }
}

private fun Modifier.mesSelecionavel(item: MonthBarItem, index: Int, selected: Boolean, onSelect: (Int) -> Unit): Modifier =
    this
        .testTag(item.testTag)
        .selectable(selected = selected, role = Role.Tab, onClick = { if (!selected) onSelect(index) })
        // testTag, nome, papel e selecionado no MESMO nó; o desenho filho sai da árvore (BUG-006).
        .clearAndSetSemantics { contentDescription = item.accessibilityLabel }

@Composable
private fun Barras(items: List<MonthBarItem>, selectedIndex: Int, onSelect: (Int) -> Unit, grupo: Modifier) {
    val colors = Monitor.colors
    Column(Modifier.fillMaxWidth().padding(top = MonitorSpacing.lg)) {
        Row(
            modifier = grupo
                .height(BarArea)
                // Linha de base decorativa.
                .drawBehind { drawLine(colors.border, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
            horizontalArrangement = Arrangement.spacedBy(BarGap),
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .mesSelecionavel(item, index, selected, onSelect),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(BarMax * item.proporcao.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(if (selected) colors.accent else colors.graphNeutral),
                    )
                }
            }
        }
        // Siglas: visuais (o nome do mês já está em cada barra).
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MonitorSpacing.xs).decorative(),
            horizontalArrangement = Arrangement.spacedBy(BarGap),
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Text(
                    text = item.sigla,
                    style = MonitorType.caption.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal),
                    color = if (selected) colors.ink else colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** D-27: em fonte grande, uma linha por mês (nome e valor visíveis), mesma semântica das barras. */
@Composable
private fun ListaDeMeses(items: List<MonthBarItem>, selectedIndex: Int, onSelect: (Int) -> Unit, grupo: Modifier) {
    val colors = Monitor.colors
    Column(grupo.padding(top = MonitorSpacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MonitorTouch.minTarget)
                    .clip(RoundedCornerShape(MonitorRadius.sm))
                    .background(if (selected) colors.segmentTrack else Color.Transparent)
                    .mesSelecionavel(item, index, selected, onSelect)
                    .padding(horizontal = MonitorSpacing.sm, vertical = MonitorSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(MonitorIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.icon))
                } else {
                    Spacer(Modifier.width(MonitorSize.icon))
                }
                Column(Modifier.weight(1f)) {
                    Text(item.nome, style = if (selected) RowTextBold else RowText, color = colors.ink)
                    Text(item.valor, style = RowText, color = colors.body)
                }
            }
        }
    }
}
