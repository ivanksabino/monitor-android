package dev.monitorcidadao.feature.perfil.dinheiro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.LocalScreenReaderEnabled
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.a11y.isAccessibilityFontScale
import dev.monitorcidadao.core.designsystem.component.ExternalLinkRow
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.MonthBarChart
import dev.monitorcidadao.core.designsystem.component.NoteCard
import dev.monitorcidadao.core.designsystem.component.PrimaryButton
import dev.monitorcidadao.core.designsystem.component.Proportion
import dev.monitorcidadao.core.designsystem.component.ProportionBar
import dev.monitorcidadao.core.designsystem.component.ProportionBarDefaults
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.component.SkeletonBlock
import dev.monitorcidadao.core.designsystem.component.SkeletonView
import dev.monitorcidadao.core.designsystem.component.ValueRow
import dev.monitorcidadao.core.designsystem.component.ValueTile
import dev.monitorcidadao.core.designsystem.component.VisuallyHiddenHeading
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.designsystem.layout.AdaptiveGrid
import dev.monitorcidadao.domain.Cargo
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Cota
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.Emendas
import dev.monitorcidadao.domain.PatrimonioDeclarado
import dev.monitorcidadao.feature.perfil.R
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Action
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.State
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.StatusDinheiro
import kotlinx.coroutines.delay

/** Identificadores de teste da seção Dinheiro (02-dinheiro.md § Identificadores), os mesmos do iOS. */
object DinheiroTags {
    const val TITULO = "dinheiro_titulo"
    const val CARREGANDO = "dinheiro_carregando"
    const val ERRO = "dinheiro_erro"
    const val ERRO_TENTAR = "dinheiro_erro_tentar"
    const val VAZIO = "dinheiro_vazio"
    const val AVISO_CACHE = "dinheiro_aviso_cache"
    const val COTA_TITULO = "dinheiro_cota_titulo"
    const val COTA_TOTAL = "dinheiro_cota_total"
    const val COTA_RESUMO_GRAFICO = "dinheiro_cota_resumo_grafico"
    const val COTA_MESES = "dinheiro_cota_meses"
    const val COTA_DETALHE = "dinheiro_cota_detalhe"
    const val COTA_VAZIO = "dinheiro_cota_vazio"
    const val CATEGORIAS_TITULO = "dinheiro_categorias_titulo"
    const val FORNECEDORES_TITULO = "dinheiro_fornecedores_titulo"
    const val VER_NOTAS = "dinheiro_ver_notas"
    const val EMENDAS_TITULO = "dinheiro_emendas_titulo"
    const val EMENDAS_EMPENHADAS = "dinheiro_emendas_empenhadas"
    const val EMENDAS_PAGAS = "dinheiro_emendas_pagas"
    const val EMENDAS_PROGRESSO = "dinheiro_emendas_progresso"
    const val EMENDAS_LEGENDA = "dinheiro_emendas_legenda"
    const val EMENDAS_OUTROS = "dinheiro_emendas_outros"
    const val EMENDAS_NOTA = "dinheiro_emendas_nota"
    const val EMENDAS_VAZIO = "dinheiro_emendas_vazio"
    const val PATRIMONIO_TITULO = "dinheiro_patrimonio_titulo"
    const val PATRIMONIO_NOTA = "dinheiro_patrimonio_nota"
    const val PATRIMONIO_VAZIO = "dinheiro_patrimonio_vazio"
    const val COMO_LER = "dinheiro_como_ler"
    const val FONTES = "dinheiro_fontes"

    /** `dinheiro_cota_mes_2027-03`. */
    fun mes(anoMes: String) = "dinheiro_cota_mes_$anoMes"
    fun categoria(id: String) = "dinheiro_categoria_$id"
    fun fornecedor(id: String) = "dinheiro_fornecedor_$id"

    /** `dinheiro_emenda_1` a `_3`: posição na lista (D-47). */
    fun emenda(posicao: String) = "dinheiro_emenda_$posicao"
    fun patrimonio(eleicao: Int) = "dinheiro_patrimonio_$eleicao"
}

/**
 * A seção Dinheiro dentro da lista do Perfil (no lugar dos posts), como itens da `LazyColumn`:
 * h2 oculto "Dinheiro" (D-15) → aviso de cache → cards com h3 → "Como ler" → fontes.
 * [avisoDoPerfilVisivel]: um aviso por tela (o da seção some se o do Perfil já aparece).
 * [focarTitulo] muda quando o erro sem cache se resolve: com leitor ativo o foco vai para o h2 (a11y §1).
 */
internal fun LazyListScope.secaoDinheiro(
    state: State?,
    cargo: Cargo,
    avisoDoPerfilVisivel: Boolean,
    focarTitulo: Int,
    send: (Action) -> Unit,
) {
    item(key = "dinheiro_titulo") { TituloOculto(focarTitulo) }
    val s = state ?: State()
    when (val status = s.status) {
        StatusDinheiro.Carregando -> item(key = "dinheiro_carregando") { Carregando() }
        is StatusDinheiro.Erro -> item(key = "dinheiro_erro") { Erro(send) }
        StatusDinheiro.Vazio, StatusDinheiro.Conteudo -> {
            val d = s.dinheiro ?: return
            if (s.mostraAvisoCache && !avisoDoPerfilVisivel) item(key = "dinheiro_aviso") { AvisoCache(d) }
            if (status == StatusDinheiro.Vazio) {
                item(key = "dinheiro_vazio") { Vazio(d) }
            } else {
                // D-41: bloco ausente some inteiro; presente e vazio mostra o card com o texto de vazio.
                d.cota?.let { cota ->
                    item(key = "dinheiro_cota") { CardCota(d, cota, s, send) }
                    if (!cota.vazia) {
                        item(key = "dinheiro_categorias") { CardCategorias(cota) }
                        item(key = "dinheiro_fornecedores") { CardFornecedores(cota, d.casa, send) }
                    }
                }
                d.emendas?.let { item(key = "dinheiro_emendas") { CardEmendas(d, it) } }
                d.patrimonio?.let { item(key = "dinheiro_patrimonio") { CardPatrimonio(it, cargo) } }
                if (d.cota != null) item(key = "dinheiro_como_ler") { ComoLer(d) }
            }
            item(key = "dinheiro_fontes") { Fontes(d) }
        }
    }
}

/** Espera a lista recompor (o botão saiu) antes de mover o foco. */
private const val FOCO_APOS_ERRO_MS = 150L

@Composable
private fun TituloOculto(focarTitulo: Int) {
    val textos = rememberDinheiroTextos()
    val requester = remember { FocusRequester() }
    val leitorAtivo = LocalScreenReaderEnabled.current
    LaunchedEffect(focarTitulo) {
        if (focarTitulo == 0 || !leitorAtivo) return@LaunchedEffect
        delay(FOCO_APOS_ERRO_MS)
        runCatching { requester.requestFocus() }
    }
    VisuallyHiddenHeading(
        textos.titulo,
        Modifier
            .padding(horizontal = MonitorSpacing.md)
            .testTag(DinheiroTags.TITULO)
            // Alvo de foco programático só na exceção do a11y §1 (o elemento focado deixou de existir).
            .focusRequester(requester)
            .focusProperties { canFocus = leitorAtivo }
            .focusable(),
    )
}

/** Card da seção: `bg/surface`, borda `line/border`, raio 16, padding 16, margem lateral 12. */
@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = Monitor.colors
    val shape = RoundedCornerShape(MonitorRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MonitorSpacing.md)
            .padding(top = MonitorSpacing.sm)
            .clip(shape)
            .background(colors.surface)
            .border(MonitorSize.cardBorder, colors.border, shape)
            .padding(MonitorSpacing.lg),
        content = content,
    )
}

private val TextoCard = MonitorType.body.copy(fontSize = 14.sp, lineHeight = (14 * 1.4).sp)

@Composable
private fun Carregando() {
    val textos = rememberDinheiroTextos()
    // Sem shimmer (o SkeletonView fica estático com Reduzir movimento); UM elemento "Carregando dinheiro".
    SkeletonView(
        label = textos.carregando,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MonitorSpacing.md)
            .padding(top = MonitorSpacing.sm)
            .testTag(DinheiroTags.CARREGANDO),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(220.dp), radius = MonitorRadius.lg)
        SkeletonBlock(Modifier.padding(top = MonitorSpacing.sm).fillMaxWidth().height(160.dp), radius = MonitorRadius.lg)
        SkeletonBlock(Modifier.padding(top = MonitorSpacing.sm).fillMaxWidth().height(120.dp), radius = MonitorRadius.lg)
    }
}

/** Erro sem cache: anunciado pelo VM (efeito) na transição; "Tentar de novo" continua enquanto falhar. */
@Composable
private fun Erro(send: (Action) -> Unit) {
    val textos = rememberDinheiroTextos()
    Column(
        modifier = Modifier.fillMaxWidth().padding(MonitorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MonitorSpacing.lg),
    ) {
        Text(textos.mensagemErro, style = MonitorType.body, color = Monitor.colors.ink, modifier = Modifier.testTag(DinheiroTags.ERRO))
        PrimaryButton(
            text = stringResource(R.string.perfil_tentar_de_novo),
            onClick = { send(Action.TocouTentarDeNovo) },
            modifier = Modifier.fillMaxWidth().testTag(DinheiroTags.ERRO_TENTAR),
        )
    }
}

@Composable
private fun Vazio(d: DinheiroDaPessoa) {
    val textos = rememberDinheiroTextos()
    Text(
        text = textos.vazio(d.ano),
        style = MonitorType.body,
        color = Monitor.colors.body,
        modifier = Modifier.fillMaxWidth().padding(MonitorSpacing.lg).testTag(DinheiroTags.VAZIO),
    )
}

/** Offline com cache: UM elemento, ícone decorativo, fundo `segment/track` como o do Perfil (D-17). */
@Composable
private fun AvisoCache(d: DinheiroDaPessoa) {
    val colors = Monitor.colors
    val texto = rememberDinheiroTextos().avisoCache(d.atualizadoEm)
    Row(
        modifier = Modifier
            .padding(horizontal = MonitorSpacing.md)
            .padding(top = MonitorSpacing.sm)
            .testTag(DinheiroTags.AVISO_CACHE)
            .a11yElement(texto)
            .clip(RoundedCornerShape(MonitorRadius.md))
            .background(colors.segmentTrack)
            .padding(horizontal = MonitorSpacing.md, vertical = MonitorSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MonitorIcons.SemNuvem, contentDescription = null, tint = colors.body, modifier = Modifier.size(MonitorSize.iconSmall))
        Text(texto, style = MonitorType.caption, color = colors.body)
    }
}

@Composable
private fun CardCota(d: DinheiroDaPessoa, cota: Cota, s: State, send: (Action) -> Unit) {
    val colors = Monitor.colors
    val textos = rememberDinheiroTextos()
    Card(Modifier.padding(top = MonitorSpacing.xs)) {
        // Overline visual em caixa alta; para o leitor é o h3 "Cota parlamentar em 2027".
        SectionHeader(textos.tituloCota(d.ano), HeadingLevel.Overline, Modifier.testTag(DinheiroTags.COTA_TITULO))
        if (cota.vazia) {
            Text(
                textos.cotaVazia(d.ano),
                style = TextoCard,
                color = colors.body,
                modifier = Modifier.padding(top = MonitorSpacing.sm).testTag(DinheiroTags.COTA_VAZIO),
            )
            return@Card
        }
        // Total + média = UM elemento.
        Column(Modifier.padding(top = 6.dp).testTag(DinheiroTags.COTA_TOTAL).a11yElement(textos.totalFalado(cota))) {
            Text(textos.total(cota), style = MonitorType.display, color = colors.ink)
            Text(textos.media(cota), style = TextoCard, color = colors.body, modifier = Modifier.padding(top = 2.dp))
        }
        val meses = cota.meses
        val selecionado = meses.indexOfFirst { it.mes == s.mesSelecionado }.takeIf { it >= 0 } ?: meses.lastIndex
        MonthBarChart(
            items = remember(cota, textos) { textos.barras(cota) },
            selectedIndex = selecionado,
            onSelect = { send(Action.TocouMes(meses[it].mes)) },
            summary = textos.resumoGrafico(cota, d.ano),
            summaryTestTag = DinheiroTags.COTA_RESUMO_GRAFICO,
            groupLabel = textos.grupoMeses,
            groupTestTag = DinheiroTags.COTA_MESES,
        )
        val mes = meses[selecionado]
        // Painel de detalhe: UM elemento com o valor por extenso; o resto é o que a troca de mês anuncia.
        Column(
            modifier = Modifier
                .padding(top = MonitorSpacing.md)
                .fillMaxWidth()
                .testTag(DinheiroTags.COTA_DETALHE)
                .a11yElement(textos.detalheFalado(mes))
                .clip(RoundedCornerShape(MonitorRadius.md))
                .background(colors.canvas)
                .padding(horizontal = MonitorSpacing.md, vertical = 10.dp),
        ) {
            Text(textos.tituloDetalhe(mes), style = TextoCard.copy(fontWeight = FontWeight.Bold), color = colors.ink)
            textos.restoDoDetalhe(mes)?.let { Text(it, style = TextoCard, color = colors.body) }
        }
    }
}

@Composable
private fun CardCategorias(cota: Cota) {
    val textos = rememberDinheiroTextos()
    Card {
        SectionHeader(textos.tituloCategorias, HeadingLevel.H3, Modifier.testTag(DinheiroTags.CATEGORIAS_TITULO))
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            textos.categorias(cota).forEachIndexed { i, linha ->
                ValueRow(
                    title = linha.titulo,
                    value = linha.valor,
                    accessibilityLabel = linha.label,
                    // Preenchimento accent na maior (a primeira), neutro nas demais.
                    proportion = Proportion(
                        linha.fracao ?: 0f,
                        if (i == 0) ProportionBarDefaults.Fill.Accent else ProportionBarDefaults.Fill.Neutral,
                    ),
                    modifier = Modifier.testTag(DinheiroTags.categoria(linha.id)),
                )
            }
        }
    }
}

@Composable
private fun CardFornecedores(cota: Cota, casa: Casa, send: (Action) -> Unit) {
    val textos = rememberDinheiroTextos()
    Card {
        SectionHeader(textos.tituloFornecedores, HeadingLevel.H3, Modifier.testTag(DinheiroTags.FORNECEDORES_TITULO))
        Column(Modifier.padding(top = MonitorSpacing.sm)) {
            textos.fornecedores(cota).forEachIndexed { i, linha ->
                ValueRow(
                    title = linha.titulo,
                    titleBold = true,
                    detail = linha.detalhe,
                    secondaryDetail = linha.cpf,
                    value = linha.valor,
                    accessibilityLabel = linha.label,
                    showsDivider = i > 0,
                    verticalPadding = 10.dp,
                    modifier = Modifier.testTag(DinheiroTags.fornecedor(linha.id)),
                )
            }
        }
        if (cota.notasUrl != null) {
            ExternalLinkRow(
                title = textos.verNotas(cota.notasTotal, casa),
                onClick = { send(Action.TocouVerNotas) },
                modifier = Modifier.testTag(DinheiroTags.VER_NOTAS),
            )
        }
    }
}

@Composable
private fun CardEmendas(d: DinheiroDaPessoa, e: Emendas) {
    val colors = Monitor.colors
    val textos = rememberDinheiroTextos()
    Card {
        SectionHeader(textos.tituloEmendas, HeadingLevel.H3, Modifier.testTag(DinheiroTags.EMENDAS_TITULO))
        if (e.vazia) {
            Text(
                textos.emendasVazio(d.ano),
                style = TextoCard,
                color = colors.body,
                modifier = Modifier.padding(top = MonitorSpacing.sm).testTag(DinheiroTags.EMENDAS_VAZIO),
            )
            NotaEmendas(e.nota)
            return@Card
        }
        // "Empenhado" e "Já pago" = DOIS elementos, valor primeiro (D-22); em fonte grande, um embaixo do outro.
        val empenhado: @Composable (Modifier) -> Unit = { m ->
            RotuloValor(textos.empenhadoRotulo, textos.valorVisual(e.empenhadas), m.testTag(DinheiroTags.EMENDAS_EMPENHADAS).a11yElement(textos.empenhadasFalado(e)))
        }
        val pago: @Composable (Modifier) -> Unit = { m ->
            RotuloValor(textos.pagoRotulo, textos.valorVisual(e.pagas), m.testTag(DinheiroTags.EMENDAS_PAGAS).a11yElement(textos.pagasFalado(e)))
        }
        if (isAccessibilityFontScale()) {
            Column(Modifier.padding(top = MonitorSpacing.sm)) {
                empenhado(Modifier)
                pago(Modifier)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = MonitorSpacing.sm), horizontalArrangement = Arrangement.SpaceBetween) {
                empenhado(Modifier)
                pago(Modifier)
            }
        }
        ProportionBar(
            fraction = e.pagoPct / 100f,
            height = 12.dp,
            track = ProportionBarDefaults.Track.Segment,
            accessibilityLabel = textos.progressoFalado(e),
            modifier = Modifier.padding(top = 6.dp).testTag(DinheiroTags.EMENDAS_PROGRESSO),
        )
        Text(
            textos.legendaEmendas(e),
            style = MonitorType.caption,
            color = colors.muted,
            modifier = Modifier.padding(top = MonitorSpacing.xs).testTag(DinheiroTags.EMENDAS_LEGENDA),
        )
        Column(Modifier.padding(top = MonitorSpacing.md)) {
            textos.destinos(e).forEach { linha ->
                ValueRow(
                    title = linha.titulo,
                    value = linha.valor,
                    accessibilityLabel = linha.label,
                    showsDivider = true,
                    modifier = Modifier
                        .testTag(if (linha.id == DinheiroTextos.ID_OUTROS) DinheiroTags.EMENDAS_OUTROS else DinheiroTags.emenda(linha.id)),
                    verticalPadding = MonitorSpacing.sm,
                )
            }
        }
        NotaEmendas(e.nota)
    }
}

/** Texto pronto do servidor no fim do card (emenda reindicada, D-47): UMA parada, só quando vem. */
@Composable
private fun NotaEmendas(nota: String?) {
    if (nota == null) return
    Text(
        nota,
        style = MonitorType.caption,
        color = Monitor.colors.muted,
        modifier = Modifier.padding(top = MonitorSpacing.sm).testTag(DinheiroTags.EMENDAS_NOTA),
    )
}

/** "Empenhado **R$ 8,4 mi**". */
@Composable
private fun RotuloValor(rotulo: String, valor: String, modifier: Modifier) {
    val colors = Monitor.colors
    Text(
        text = buildAnnotatedString {
            append(rotulo)
            append(" ")
            withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.Bold)) { append(valor) }
        },
        style = TextoCard,
        color = colors.body,
        modifier = modifier,
    )
}

@Composable
private fun CardPatrimonio(p: PatrimonioDeclarado, cargo: Cargo) {
    val colors = Monitor.colors
    val textos = rememberDinheiroTextos()
    Card {
        SectionHeader(textos.tituloPatrimonio, HeadingLevel.H3, Modifier.testTag(DinheiroTags.PATRIMONIO_TITULO))
        if (p.vazio) {
            Text(
                textos.patrimonioVazio,
                style = TextoCard,
                color = colors.body,
                modifier = Modifier.padding(top = MonitorSpacing.sm).testTag(DinheiroTags.PATRIMONIO_VAZIO),
            )
            return@Card
        }
        val blocos = textos.blocos(p)
        // 2 blocos lado a lado (1 coluna em fonte grande); com 1 declaração, um bloco em largura total.
        AdaptiveGrid(items = blocos, preferredColumns = blocos.size.coerceIn(1, 2), modifier = Modifier.padding(top = 10.dp)) { b, m ->
            ValueTile(b.legenda, b.valor, b.label, m.testTag(DinheiroTags.patrimonio(b.eleicao)))
        }
        Text(
            textos.notaPatrimonio(p, cargo),
            style = MonitorType.caption,
            color = colors.muted,
            modifier = Modifier.padding(top = 10.dp).testTag(DinheiroTags.PATRIMONIO_NOTA),
        )
    }
}

@Composable
private fun ComoLer(d: DinheiroDaPessoa) {
    val textos = rememberDinheiroTextos()
    NoteCard(
        overline = textos.comoLerTitulo,
        text = textos.comoLer(d.casa),
        modifier = Modifier
            .padding(horizontal = MonitorSpacing.md)
            .padding(top = MonitorSpacing.sm)
            .testTag(DinheiroTags.COMO_LER),
    )
}

/** Fontes: UM elemento, datas por extenso (D-25) e sem os "·" falados. */
@Composable
private fun Fontes(d: DinheiroDaPessoa) {
    val fontes = d.fontesDosBlocos
    if (fontes.isEmpty()) return
    val textos = rememberDinheiroTextos()
    Text(
        textos.fontes(fontes),
        style = MonitorType.caption,
        color = Monitor.colors.muted,
        modifier = Modifier
            .padding(MonitorSpacing.lg)
            .testTag(DinheiroTags.FONTES)
            .a11yElement(textos.fontesFaladas(fontes)),
    )
}
