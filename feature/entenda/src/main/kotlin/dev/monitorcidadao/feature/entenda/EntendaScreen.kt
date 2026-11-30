package dev.monitorcidadao.feature.entenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.a11y.a11yHeading
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SecondaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.component.SegmentedTabs
import dev.monitorcidadao.core.designsystem.component.SkeletonBlock
import dev.monitorcidadao.core.designsystem.component.SkeletonView
import dev.monitorcidadao.core.designsystem.component.TabOption
import dev.monitorcidadao.core.designsystem.component.VisuallyHiddenHeading
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.BlocoEntenda
import dev.monitorcidadao.domain.ConteudoDaEsfera
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.LeituraResumo
import dev.monitorcidadao.domain.MitoOuVerdade
import dev.monitorcidadao.domain.Poder
import dev.monitorcidadao.domain.PoderNaEsfera
import dev.monitorcidadao.domain.TipoBlocoEntenda
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.entenda.EntendaViewModel.Action
import dev.monitorcidadao.feature.entenda.EntendaViewModel.State

/** Identificadores de teste da tela 04 (contrato § Identificadores; separados do label, a11y §17). */
object EntendaTags {
    const val TITULO = "entenda_titulo"
    const val CONTEXTO = "entenda_contexto"
    const val MITO = "entenda_mito"
    const val ERRO = "entenda_erro"
    const val ERRO_TENTAR = "entenda_erro_tentar"
    const val DADOS_SALVOS = "entenda_dados_salvos"
    const val CARREGANDO = "entenda_carregando"

    /** Lista rolável da tela (só Android, como `explorar_conteudo`). */
    const val CONTEUDO = "entenda_conteudo"

    fun esfera(esfera: Esfera) = "entenda_esfera_${esfera.valorApi}"
    fun poder(poder: Poder) = "entenda_poder_${poder.valorApi}"
    fun link(poder: Poder) = "entenda_poder_${poder.valorApi}_link"
    fun leitura(id: String) = "entenda_leitura_$id"
}

/** Liga o [EntendaViewModel] à tela: assina o estado e dispara `Apareceu` a cada vez que a aba aparece. */
@Composable
fun EntendaRoute(viewModel: EntendaViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    EntendaScreen(state, viewModel::send)
}

/**
 * Tela burra: cabeçalho (h1, subtítulo, segmentado das esferas e linha de contexto) e, abaixo, os cards dos poderes,
 * o "Mito ou verdade?" e o "Para saber mais". Trocar de esfera troca os cards sem animação; o cabeçalho é o mesmo
 * item da lista, então o foco fica no segmentado.
 */
@Composable
fun EntendaScreen(state: State, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val titulo = stringResource(R.string.entenda_titulo)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Monitor.colors.canvas)
            // paneTitle: na volta de uma leitura o TalkBack recebe a troca de painel (a11y §1).
            .semantics { paneTitle = titulo }
            .testTag(EntendaTags.CONTEUDO),
        contentPadding = PaddingValues(bottom = MonitorSpacing.lg),
    ) {
        item(key = "cabecalho") { Cabecalho(state, send) }
        if (state.mostrandoDadosSalvos) {
            item(key = "dados_salvos") { AvisoDadosSalvos(Margem.padding(top = MonitorSpacing.md)) }
        }
        val daEsfera = state.daEsfera
        when {
            daEsfera != null -> conteudo(daEsfera, state, send)
            state.erro != null -> item(key = "erro") { Erro(send) }
            state.conteudo == null -> item(key = "carregando") { Carregando() }
        }
    }
}

private val Margem = Modifier.padding(horizontal = MonitorSpacing.md)

/** Tipografia da prancha (em sp, segue o fontScale). */
private object EntendaType {
    val overline = MonitorType.overline.copy(fontSize = 11.sp, letterSpacing = 0.1.em)
    val rotulo = MonitorType.overline.copy(letterSpacing = 0.06.em)
    val letra = MonitorType.headline
    val pergunta = MonitorType.headline.copy(lineHeight = 22.sp * 1.2f)
    val link = MonitorType.label.copy(fontSize = 14.sp)
    val leitura = MonitorType.label.copy(fontWeight = FontWeight.SemiBold)
}

// --- Cabeçalho ---

@Composable
private fun Cabecalho(state: State, send: (Action) -> Unit) {
    val colors = Monitor.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawBehind {
                val y = size.height - MonitorSize.cardBorder.toPx() / 2
                drawLine(colors.border, Offset(0f, y), Offset(size.width, y), MonitorSize.cardBorder.toPx())
            }
            .padding(MonitorSpacing.lg),
    ) {
        SectionHeader(
            text = stringResource(R.string.entenda_titulo),
            level = HeadingLevel.H1,
            modifier = Modifier.testTag(EntendaTags.TITULO),
        )
        Text(
            stringResource(R.string.entenda_subtitulo),
            style = MonitorType.body,
            color = colors.body,
            modifier = Modifier.padding(top = 6.dp),
        )
        SegmentadoEsfera(state.esfera, send, Modifier.padding(top = 14.dp))
        state.daEsfera?.let { Contexto(it, state.uf, Modifier.padding(top = 10.dp)) }
    }
}

/**
 * "Federal | Estadual | Municipal": contrato de abas (a11y §5) com o nome do grupo "Esfera de governo". Em fonte de
 * acessibilidade os três ficam empilhados (a11y §13).
 */
@Composable
private fun SegmentadoEsfera(esfera: Esfera, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val esferas = Esfera.entries
    SegmentedTabs(
        options = esferas.map { TabOption(stringResource(it.rotulo()), EntendaTags.esfera(it)) },
        selectedIndex = esferas.indexOf(esfera),
        onSelect = { send(Action.TocouEsfera(esferas[it])) },
        groupLabel = stringResource(R.string.entenda_esfera_grupo),
        modifier = modifier,
        // 3 itens: em fonte 200% "Estadual" e "Municipal" quebravam no meio da palavra.
        empilharEmFonteGrande = true,
    )
}

private fun Esfera.rotulo(): Int = when (this) {
    Esfera.Federal -> R.string.entenda_esfera_federal
    Esfera.Estadual -> R.string.entenda_esfera_estadual
    Esfera.Municipal -> R.string.entenda_esfera_municipal
}

/**
 * "**Brasil.** É o nível que o Monitor acompanha…": UM elemento. Sem `onde` (estadual), o nome da UF do Explorar ou
 * "Seu estado".
 */
@Composable
private fun Contexto(daEsfera: ConteudoDaEsfera, uf: UF?, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    val onde = daEsfera.onde ?: uf?.let { format.uf(it.sigla) } ?: stringResource(R.string.entenda_seu_estado)
    val falado = stringResource(R.string.entenda_contexto, onde, daEsfera.nota)
    val texto = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.ink)) { append(stringResource(R.string.entenda_contexto_onde, onde)) }
        append(" ")
        append(daEsfera.nota)
    }
    Text(
        texto,
        style = MonitorType.caption.copy(lineHeight = 13.sp * 1.45f),
        color = colors.muted,
        modifier = modifier.testTag(EntendaTags.CONTEXTO).a11yElement(falado),
    )
}

// --- Conteúdo ---

private fun LazyListScope.conteudo(daEsfera: ConteudoDaEsfera, state: State, send: (Action) -> Unit) {
    daEsfera.poderes.forEach { poder ->
        item(key = "poder_${daEsfera.esfera.valorApi}_${poder.poder.valorApi}") {
            val m = Margem.padding(top = MonitorSpacing.md)
            if (poder.existe) CartaoDoPoder(poder, send, m) else CartaoNaoExiste(poder, m)
        }
    }
    daEsfera.mito?.let { mito -> item(key = "mito_${daEsfera.esfera.valorApi}") { CartaoMito(mito, Margem.padding(top = MonitorSpacing.md)) } }
    val leituras = state.conteudo?.leituras.orEmpty()
    if (leituras.isNotEmpty()) {
        item(key = "saber_mais") { ParaSaberMais(leituras, send, Margem.padding(top = MonitorSpacing.md)) }
    }
}

@Composable
private fun Poder.rotulo(): String = stringResource(
    when (this) {
        Poder.Executivo -> R.string.entenda_poder_executivo
        Poder.Legislativo -> R.string.entenda_poder_legislativo
        Poder.Judiciario -> R.string.entenda_poder_judiciario
    },
)

@Composable
private fun TipoBlocoEntenda.rotulo(): String = stringResource(
    when (this) {
        TipoBlocoEntenda.Faz -> R.string.entenda_bloco_faz
        TipoBlocoEntenda.NaoFaz -> R.string.entenda_bloco_nao_faz
        TipoBlocoEntenda.Deve -> R.string.entenda_bloco_deve
        TipoBlocoEntenda.VocePode -> R.string.entenda_bloco_voce_pode
    },
)

/** Cor do rótulo: "Não faz" em `signal/gasto` (#9A3412 no claro, o `text/warning` do contrato), "Você pode" em accent. */
@Composable
private fun TipoBlocoEntenda.cor(): Color = when (this) {
    TipoBlocoEntenda.NaoFaz -> Monitor.colors.signalGasto
    TipoBlocoEntenda.VocePode -> Monitor.colors.accent
    TipoBlocoEntenda.Faz, TipoBlocoEntenda.Deve -> Monitor.colors.ink
}

/** Card da prancha: `bg/surface`, raio 16, borda. */
@Composable
private fun Cartao(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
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

/**
 * Overline + nome do órgão = UM cabeçalho h2 ("Executivo: Presidência da República"), com o id do card. O overline
 * aparece em caixa alta, mas o leitor recebe o texto original (não soletra).
 */
@Composable
private fun CabecalhoDoPoder(poder: PoderNaEsfera, corOverline: Color, modifier: Modifier = Modifier) {
    val rotulo = poder.poder.rotulo()
    val format = rememberMonitorFormat()
    Column(
        modifier = modifier
            .testTag(EntendaTags.poder(poder.poder))
            .a11yHeading(stringResource(R.string.entenda_poder_falado, rotulo, poder.nome)),
    ) {
        Text(rotulo.uppercase(format.locale), style = EntendaType.overline, color = corOverline)
        Text(poder.nome, style = MonitorType.cardTitle, color = Monitor.colors.ink, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Card de um poder: letra decorativa + cabeçalho, "quem", blocos rotulados e o link opcional. */
@Composable
private fun CartaoDoPoder(poder: PoderNaEsfera, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val rotulo = poder.poder.rotulo()
    Cartao(modifier) {
        Column(Modifier.padding(start = MonitorSpacing.lg, end = MonitorSpacing.lg, top = MonitorSpacing.lg, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
                // Letra do poder num quadrado 40: decorativa (o cabeçalho já diz o poder).
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(MonitorRadius.md))
                        .background(colors.canvas)
                        .decorative(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(rotulo.take(1), style = EntendaType.letra, color = colors.accent)
                }
                CabecalhoDoPoder(poder, colors.accent, Modifier.weight(1f))
            }
            if (poder.quem.isNotBlank()) {
                Text(poder.quem, style = MonitorType.caption, color = colors.muted, modifier = Modifier.padding(top = 6.dp))
            }
            val (fora, dentro) = poder.blocos.partition { it.tipo == TipoBlocoEntenda.Faz || it.tipo == TipoBlocoEntenda.NaoFaz }
            fora.forEachIndexed { i, bloco ->
                BlocoRotulado(bloco, Modifier.padding(top = if (i == 0) MonitorSpacing.md else 10.dp))
            }
            if (dentro.isNotEmpty()) {
                Column(
                    Modifier
                        .padding(top = MonitorSpacing.md)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MonitorRadius.md))
                        .background(colors.canvas)
                        .padding(MonitorSpacing.md),
                ) {
                    dentro.forEachIndexed { i, bloco -> BlocoRotulado(bloco, Modifier.padding(top = if (i == 0) 0.dp else 10.dp)) }
                }
            }
            poder.link?.let { link ->
                LinkDoCard(link.texto, EntendaTags.link(poder.poder), Modifier.padding(top = MonitorSpacing.xs)) {
                    send(Action.TocouLink(link.destino))
                }
            }
        }
    }
}

/**
 * Bloco "FAZ / Executa as políticas…": UM elemento (mergeDescendants) com o nome "Faz: Executa as políticas…". Os
 * textos filhos saem da árvore para o rótulo em caixa alta não ser soletrado nem falado em dobro.
 */
@Composable
private fun BlocoRotulado(bloco: BlocoEntenda, modifier: Modifier = Modifier) {
    val rotulo = bloco.tipo.rotulo()
    val falado = stringResource(R.string.entenda_bloco_falado, rotulo, bloco.texto)
    val locale = rememberMonitorFormat().locale
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = falado },
    ) {
        Text(rotulo.uppercase(locale), style = EntendaType.rotulo, color = bloco.tipo.cor(), modifier = Modifier.clearAndSetSemantics { })
        Text(
            bloco.texto,
            style = MonitorType.body,
            color = Monitor.colors.body,
            modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { },
        )
    }
}

/** Link do card ("Ver a bancada do seu estado"): accent + chevron decorativo, alvo de 48 dp, UM botão. */
@Composable
private fun LinkDoCard(texto: String, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Monitor.colors
    Row(
        modifier = modifier
            .testTag(tag)
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .clip(RoundedCornerShape(MonitorRadius.sm))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = texto
                role = Role.Button
                onClick { onClick(); true }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.xs),
    ) {
        Text(texto, style = EntendaType.link, color = colors.accent, modifier = Modifier.weight(1f, fill = false))
        Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.iconSmall))
    }
}

/**
 * Card "não existe" (Judiciário municipal): borda tracejada, sem letra. Overline + nome = h2; o "faz" vira o texto
 * corrido e os demais blocos ficam em linha ("Você pode: …"), cada um UM elemento.
 */
@Composable
private fun CartaoNaoExiste(poder: PoderNaEsfera, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val shape = RoundedCornerShape(MonitorRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                val traco = 1.5.dp.toPx()
                drawRoundRect(
                    color = colors.graphNeutral,
                    topLeft = Offset(traco / 2, traco / 2),
                    size = size.copy(width = size.width - traco, height = size.height - traco),
                    cornerRadius = CornerRadius(MonitorRadius.lg.toPx()),
                    style = Stroke(width = traco, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .padding(MonitorSpacing.lg),
    ) {
        CabecalhoDoPoder(poder, colors.muted)
        poder.blocos.forEachIndexed { i, bloco ->
            val topo = Modifier.padding(top = if (i == 0) 6.dp else MonitorSpacing.sm)
            if (bloco.tipo == TipoBlocoEntenda.Faz) {
                Text(bloco.texto, style = MonitorType.body, color = colors.body, modifier = topo)
            } else {
                BlocoEmLinha(bloco, topo)
            }
        }
    }
}

/** "**Você pode:** Procurar o Juizado…": UM elemento, rótulo em negrito na cor do tipo. */
@Composable
private fun BlocoEmLinha(bloco: BlocoEntenda, modifier: Modifier = Modifier) {
    val rotulo = bloco.tipo.rotulo()
    val falado = stringResource(R.string.entenda_bloco_falado, rotulo, bloco.texto)
    val cor = bloco.tipo.cor()
    val texto = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = cor)) { append(stringResource(R.string.entenda_bloco_em_linha, rotulo)) }
        append(" ")
        append(bloco.texto)
    }
    Text(
        texto,
        style = MonitorType.body,
        color = Monitor.colors.body,
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = falado },
    )
}

/**
 * "Mito ou verdade?": card escuro (`bg/inverse`, igual nos dois temas, com borda no escuro para se separar do fundo).
 * Overline + pergunta = UM cabeçalho h2; a resposta logo depois. Contraste ≥ 4,5:1 medido em teste.
 */
@Composable
private fun CartaoMito(mito: MitoOuVerdade, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val shape = RoundedCornerShape(MonitorRadius.lg)
    val overline = stringResource(R.string.entenda_mito_overline)
    val locale = rememberMonitorFormat().locale
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.inverseBg)
            .then(if (colors.isDark) Modifier.border(MonitorSize.cardBorder, colors.border, shape) else Modifier)
            .padding(MonitorSpacing.lg),
    ) {
        Column(Modifier.testTag(EntendaTags.MITO).a11yHeading(stringResource(R.string.entenda_mito_falado, overline, mito.pergunta))) {
            Text(overline.uppercase(locale), style = EntendaType.overline, color = colors.inverseMuted)
            Text(mito.pergunta, style = EntendaType.pergunta, color = colors.inverseInk, modifier = Modifier.padding(top = 6.dp))
        }
        if (mito.resposta.isNotBlank()) {
            Text(mito.resposta, style = MonitorType.body, color = colors.inverseBody, modifier = Modifier.padding(top = MonitorSpacing.sm))
        }
    }
}

/** "Para saber mais": h2 visualmente oculto + lista em card; cada linha UM botão (chevron decorativo), mínimo 52 dp. */
@Composable
private fun ParaSaberMais(leituras: List<LeituraResumo>, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    Column(modifier) {
        VisuallyHiddenHeading(stringResource(R.string.entenda_saber_mais))
        Cartao {
            leituras.forEachIndexed { i, leitura ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(MonitorSize.cardBorder).background(colors.border))
                Row(
                    modifier = Modifier
                        .testTag(EntendaTags.leitura(leitura.id))
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clickable(role = Role.Button) { send(Action.TocouLeitura(leitura.id)) }
                        .clearAndSetSemantics {
                            contentDescription = leitura.titulo
                            role = Role.Button
                            onClick { send(Action.TocouLeitura(leitura.id)); true }
                        }
                        .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
                ) {
                    Text(leitura.titulo, style = EntendaType.leitura, color = colors.ink, modifier = Modifier.weight(1f))
                    Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = colors.graphNeutral, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// --- Estados ---

/** Carregando sem cache: esqueleto de 2 cards como UM elemento "Carregando o Entenda". */
@Composable
private fun Carregando() {
    SkeletonView(
        label = stringResource(R.string.entenda_carregando),
        modifier = Margem.padding(top = MonitorSpacing.md).fillMaxWidth().testTag(EntendaTags.CARREGANDO),
    ) {
        repeat(2) { i ->
            SkeletonBlock(Modifier.padding(top = if (i == 0) 0.dp else MonitorSpacing.md).fillMaxWidth().height(280.dp), radius = MonitorRadius.lg)
        }
    }
}

/** Erro sem cache: mensagem (live region) + "Tentar de novo". */
@Composable
private fun Erro(send: (Action) -> Unit) {
    Column(Margem.padding(top = MonitorSpacing.lg).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
        Text(
            stringResource(R.string.entenda_erro),
            style = MonitorType.body,
            color = Monitor.colors.ink,
            modifier = Modifier.testTag(EntendaTags.ERRO).semantics { liveRegion = LiveRegionMode.Polite },
        )
        SecondaryButton(
            text = stringResource(R.string.entenda_tentar_de_novo),
            onClick = { send(Action.TocouTentarDeNovo) },
            modifier = Modifier.testTag(EntendaTags.ERRO_TENTAR),
        )
    }
}

/** Offline com cache: UM elemento "Mostrando dados salvos", ícone decorativo, fundo `segment/track` (D-17). */
@Composable
internal fun AvisoDadosSalvos(modifier: Modifier = Modifier, tag: String = EntendaTags.DADOS_SALVOS) {
    val colors = Monitor.colors
    val texto = stringResource(R.string.entenda_dados_salvos)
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
