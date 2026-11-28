package dev.monitorcidadao.feature.explorar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.LocalA11yAnnouncer
import dev.monitorcidadao.core.designsystem.a11y.a11yElement
import dev.monitorcidadao.core.designsystem.a11y.a11yHeading
import dev.monitorcidadao.core.designsystem.a11y.isAccessibilityFontScale
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SecondaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.component.SegmentedTabs
import dev.monitorcidadao.core.designsystem.component.SkeletonBlock
import dev.monitorcidadao.core.designsystem.component.SkeletonView
import dev.monitorcidadao.core.designsystem.component.TabOption
import dev.monitorcidadao.core.designsystem.component.VisuallyHiddenHeading
import dev.monitorcidadao.core.designsystem.format.quantidadePlural
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.designsystem.layout.AdaptiveGrid
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Action
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Busca
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Efeito
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.State
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Identificadores de teste da tela 03 (contrato § Identificadores; separados do label, a11y §17). */
object ExplorarTags {
    const val TITULO = "explorar_titulo"
    const val BUSCA = "explorar_busca"
    const val BUSCA_LIMPAR = "explorar_busca_limpar"
    const val UF = "explorar_uf"
    const val MUDAR_UF = "explorar_mudar_uf"
    const val CASA_CAMARA = "explorar_casa_camara"
    const val CASA_SENADO = "explorar_casa_senado"
    const val GRUPO_TITULO = "explorar_grupo_titulo"
    const val VER_TODOS = "explorar_ver_todos"
    const val ENTENDA = "explorar_entenda"
    const val ERRO = "explorar_erro"
    const val ERRO_TENTAR = "explorar_erro_tentar"
    const val DADOS_SALVOS = "explorar_dados_salvos"
    /** Lista rolável da tela (só Android; não confundir com `explorar_lista_<slug>`). */
    const val CONTEUDO = "explorar_conteudo"
    const val CARREGANDO = "explorar_carregando"
    const val BANCADA_VAZIA = "explorar_bancada_vazia"
    const val BUSCANDO = "busca_buscando"
    const val BUSCA_VAZIO = "busca_vazio"
    const val BUSCA_ERRO = "busca_erro"
    const val BUSCA_ERRO_TENTAR = "busca_erro_tentar"
    const val LISTAS_NOTA = "explorar_listas_nota"

    fun pessoa(id: String) = "explorar_pessoa_$id"
    fun resultado(id: String) = "busca_resultado_$id"
    internal fun tema(tema: Tema) = "explorar_tema_${tema.slug}"
    internal fun lista(lista: ListaFiscalizar) = "explorar_lista_${lista.slug}"
}

/** Espera a animação de saída da sheet antes de mover o foco e anunciar (a11y §4, §10). */
internal const val FOCO_APOS_SHEET_MS = 350L

/** Depois que o foco voltou ao "Mudar estado", o anúncio da troca de UF (senão a fala do foco o corta). */
internal const val ANUNCIO_APOS_FOCO_MS = 150L

/**
 * Liga o [ExplorarViewModel] à tela: assina o estado, dispara `Apareceu` e anuncia os efeitos com o helper único
 * do app (a11y §10): o número de resultados da busca (uma vez por busca) e "Mostrando a bancada de …" depois que a
 * sheet de UF fechou e o foco voltou ao botão.
 */
@Composable
fun ExplorarRoute(viewModel: ExplorarViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val announcer = LocalA11yAnnouncer.current
    val resources = LocalResources.current
    val format = rememberMonitorFormat()
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    LaunchedEffect(viewModel) {
        viewModel.efeitos.collect { efeito ->
            when (efeito) {
                is Efeito.ResultadosDaBusca -> announcer.announce(
                    if (efeito.quantidade == 0) {
                        resources.getString(R.string.explorar_busca_nenhum)
                    } else {
                        resources.getQuantityString(R.plurals.explorar_busca_resultados, efeito.quantidade, efeito.quantidade)
                    },
                )
                is Efeito.MostrandoBancadaDe -> launch {
                    delay(FOCO_APOS_SHEET_MS + ANUNCIO_APOS_FOCO_MS)
                    announcer.announce(resources.getString(R.string.explorar_mostrando_bancada, format.ufComPreposicao(efeito.uf.sigla)))
                }
            }
        }
    }
    ExplorarScreen(state, viewModel::send)
}

/**
 * Tela burra: desenha [state] e manda ações por [send]. Cabeçalho (h1, busca, "Seu estado") e, abaixo, o conteúdo
 * normal (bancada, Entenda, temas, listas) ou, com termo, a lista de resultados.
 */
@Composable
fun ExplorarScreen(state: State, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val titulo = stringResource(R.string.explorar_titulo)
    val focoMudarEstado = remember { FocusRequester() }
    val focoBusca = remember { FocusRequester() }
    DevolverFocoAoFecharSheet(state.escolhendoUf, focoMudarEstado)
    LazyColumn(
        // paneTitle: na volta de uma tela empilhada o TalkBack recebe a troca de painel (a11y §1).
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .semantics { paneTitle = titulo }
            .testTag(ExplorarTags.CONTEUDO),
        contentPadding = PaddingValues(bottom = MonitorSpacing.xl),
    ) {
        item(key = "cabecalho") { Cabecalho(state, send, focoMudarEstado, focoBusca) }
        if (state.busca != Busca.Inativa) {
            resultados(state.busca, send)
        } else {
            conteudo(state, send)
        }
    }
    if (state.escolhendoUf) {
        UfSheet(selecionada = state.uf, send = send)
    }
}

// --- Cabeçalho ---

@Composable
private fun Cabecalho(state: State, send: (Action) -> Unit, focoMudarEstado: FocusRequester, focoBusca: FocusRequester) {
    val colors = Monitor.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawBehind {
                val y = size.height - MonitorSize.cardBorder.toPx() / 2
                drawLine(colors.border, Offset(0f, y), Offset(size.width, y), MonitorSize.cardBorder.toPx())
            }
            .padding(start = MonitorSpacing.lg, end = MonitorSpacing.lg, top = MonitorSpacing.lg, bottom = 14.dp),
    ) {
        SectionHeader(
            text = stringResource(R.string.explorar_titulo),
            level = HeadingLevel.H1,
            modifier = Modifier.testTag(ExplorarTags.TITULO),
        )
        CampoDeBusca(
            termo = state.termo,
            send = send,
            foco = focoBusca,
            modifier = Modifier.padding(top = 14.dp),
        )
        LinhaDoEstado(state.uf, send, focoMudarEstado, Modifier.padding(top = 10.dp))
    }
}

/**
 * Campo de busca: lupa decorativa + texto + "Limpar busca" quando há texto. Nome acessível "Buscar" (o placeholder
 * visível fica fora da árvore para não ser falado em dobro); "Buscar" do teclado busca na hora. Ao limpar, o foco
 * volta ao campo.
 */
@Composable
private fun CampoDeBusca(termo: String, send: (Action) -> Unit, foco: FocusRequester, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val rotulo = stringResource(R.string.explorar_busca_rotulo)
    val placeholder = stringResource(R.string.explorar_busca_placeholder)
    val shape = RoundedCornerShape(MonitorRadius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MonitorTouch.minTarget)
            .clip(shape)
            .background(colors.canvas)
            .border(MonitorSize.cardBorder, colors.border, shape)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(MonitorIcons.Explorar, contentDescription = null, tint = colors.muted, modifier = Modifier.size(MonitorSize.icon))
        // Placeholder como irmão do campo (não descendente): fora da árvore, sem virar nome "trocado" do campo.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (termo.isEmpty()) {
                Text(placeholder, style = MonitorType.body, color = colors.muted, modifier = Modifier.clearAndSetSemantics { })
            }
            BasicTextField(
                value = termo,
                onValueChange = { send(Action.Digitou(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MonitorSpacing.md)
                    .focusRequester(foco)
                    .testTag(ExplorarTags.BUSCA)
                    .semantics { contentDescription = rotulo },
                textStyle = MonitorType.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { send(Action.EnviouBusca) }),
            )
        }
        if (termo.isNotEmpty()) {
            val limpar = stringResource(R.string.explorar_busca_limpar)
            Box(
                modifier = Modifier
                    .testTag(ExplorarTags.BUSCA_LIMPAR)
                    .size(MonitorTouch.minTarget)
                    .clip(RoundedCornerShape(MonitorRadius.md))
                    .clickable(role = Role.Button) {
                        send(Action.LimpouBusca)
                        runCatching { foco.requestFocus() }
                    }
                    .semantics { contentDescription = limpar },
                contentAlignment = Alignment.Center,
            ) {
                Icon(MonitorIcons.Fechar, contentDescription = null, tint = colors.muted, modifier = Modifier.size(MonitorSize.icon))
            }
        } else {
            Box(Modifier.width(MonitorSpacing.xs))
        }
    }
}

/**
 * "Seu estado: Paraíba" (texto, alfinete decorativo) e "Mudar estado" (botão): duas paradas. Em fonte de
 * acessibilidade o botão desce para baixo do texto (linha horizontal vira vertical, a11y §13).
 */
@Composable
private fun LinhaDoEstado(uf: UF?, send: (Action) -> Unit, foco: FocusRequester, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    val estado: @Composable (Modifier) -> Unit = { m ->
        if (uf != null) {
            val texto = stringResource(R.string.explorar_seu_estado, format.uf(uf.sigla))
            Row(
                modifier = m.testTag(ExplorarTags.UF).a11yElement(texto),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(MonitorIcons.Alfinete, contentDescription = null, tint = colors.body, modifier = Modifier.size(MonitorSize.iconSmall))
                Text(texto, style = MonitorType.caption.copy(fontSize = 14.sp), color = colors.body)
            }
        }
    }
    val botao: @Composable () -> Unit = {
        BotaoTexto(
            texto = stringResource(R.string.explorar_mudar_estado),
            onClick = { send(Action.TocouMudarUf) },
            tag = ExplorarTags.MUDAR_UF,
            focoDeRetorno = foco,
        )
    }
    if (isAccessibilityFontScale()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MonitorSpacing.xs)) {
            estado(Modifier)
            botao()
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
        ) {
            estado(Modifier.weight(1f))
            if (uf == null) Box(Modifier.weight(1f))
            botao()
        }
    }
}

// --- Conteúdo normal ---

private val MargemSecao = Modifier.padding(horizontal = MonitorSpacing.md)

private fun LazyListScope.conteudo(state: State, send: (Action) -> Unit) {
    item(key = "bancada_titulo") {
        SectionHeader(
            text = stringResource(R.string.explorar_bancada_titulo),
            level = HeadingLevel.H2,
            modifier = MargemSecao.padding(top = MonitorSpacing.lg, start = MonitorSpacing.xs, end = MonitorSpacing.xs),
        )
    }
    item(key = "casa") { SegmentadoCasa(state.casa, send) }
    if (state.mostrandoDadosSalvos) {
        item(key = "dados_salvos") { AvisoDadosSalvos(ExplorarTags.DADOS_SALVOS, MargemSecao.padding(top = 10.dp)) }
    }
    item(key = "grupo") {
        Box(MargemSecao.padding(top = 10.dp)) {
            val bancada = state.bancada
            val erro = state.erro
            when {
                bancada != null -> CartaoDaBancada(bancada, send)
                erro != null -> ErroDaBancada(send)
                else -> CarregandoBancada()
            }
        }
    }
    item(key = "entenda") { CartaoEntenda(send, MargemSecao.padding(top = 10.dp)) }
    item(key = "temas_titulo") {
        SectionHeader(
            text = stringResource(R.string.explorar_temas_titulo),
            level = HeadingLevel.H2,
            modifier = MargemSecao.padding(top = 20.dp, start = MonitorSpacing.xs, end = MonitorSpacing.xs),
        )
    }
    item(key = "temas") { Temas(send, MargemSecao.padding(top = 10.dp)) }
    item(key = "listas_titulo") {
        SectionHeader(
            text = stringResource(R.string.explorar_listas_titulo),
            level = HeadingLevel.H2,
            modifier = MargemSecao.padding(top = 20.dp, start = MonitorSpacing.xs, end = MonitorSpacing.xs),
        )
    }
    item(key = "listas") { Listas(state.uf ?: UF.PADRAO, send, MargemSecao.padding(top = 10.dp)) }
    item(key = "listas_nota") {
        Text(
            stringResource(R.string.explorar_listas_nota),
            style = MonitorType.caption,
            color = Monitor.colors.muted,
            modifier = MargemSecao.testTag(ExplorarTags.LISTAS_NOTA).padding(top = 10.dp, start = MonitorSpacing.xs, end = MonitorSpacing.xs),
        )
    }
}

/** "Câmara | Senado": contrato de abas (a11y §5) com o nome do grupo "Casa do Congresso"; troca idempotente. */
@Composable
private fun SegmentadoCasa(casa: Casa, send: (Action) -> Unit) {
    val casas = listOf(Casa.Camara, Casa.Senado)
    SegmentedTabs(
        options = listOf(
            TabOption(stringResource(R.string.explorar_casa_camara), ExplorarTags.CASA_CAMARA),
            TabOption(stringResource(R.string.explorar_casa_senado), ExplorarTags.CASA_SENADO),
        ),
        selectedIndex = casas.indexOf(casa),
        onSelect = { send(Action.TocouCasa(casas[it])) },
        groupLabel = stringResource(R.string.explorar_casa_grupo),
        modifier = MargemSecao.padding(top = 10.dp),
    )
}

/**
 * Card do grupo: overline + total formam UM cabeçalho h3 ("Deputados federais, 12 da Paraíba"), até 3 linhas de
 * pessoa e o link "Ver os 12 deputados da Paraíba". Sem pessoas: "Nenhum parlamentar encontrado para este estado."
 */
@Composable
private fun CartaoDaBancada(bancada: Bancada, send: (Action) -> Unit) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    val daUf = format.ufComPreposicao(bancada.uf.sigla)
    val grupo = stringResource(if (bancada.casa == Casa.Senado) R.string.explorar_grupo_senadores else R.string.explorar_grupo_deputados)
    val total = stringResource(R.string.explorar_grupo_total, bancada.total, daUf)
    CartaoExplorar {
        val cabecalho: @Composable (Modifier) -> Unit = { m ->
            Text(grupo.uppercase(format.locale), style = MonitorType.overline, color = colors.muted, modifier = m)
        }
        val totalTexto: @Composable () -> Unit = { Text(total, style = MonitorType.caption.copy(fontSize = 12.sp), color = colors.muted) }
        val cabecalhoModifier = Modifier
            .testTag(ExplorarTags.GRUPO_TITULO)
            .a11yHeading(stringResource(R.string.explorar_grupo_falado, grupo, total))
            .fillMaxWidth()
            .padding(start = MonitorSpacing.lg, end = MonitorSpacing.lg, top = MonitorSpacing.md, bottom = MonitorSpacing.xs)
        if (isAccessibilityFontScale()) {
            Column(cabecalhoModifier) {
                cabecalho(Modifier)
                totalTexto()
            }
        } else {
            Row(cabecalhoModifier, horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm), verticalAlignment = Alignment.Bottom) {
                cabecalho(Modifier.weight(1f))
                totalTexto()
            }
        }
        val pessoas = bancada.pessoas.take(ExplorarViewModel.PESSOAS_NO_CARD)
        if (pessoas.isEmpty()) {
            Text(
                stringResource(R.string.explorar_bancada_vazia),
                style = MonitorType.body,
                color = colors.body,
                modifier = Modifier.testTag(ExplorarTags.BANCADA_VAZIA).padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.md),
            )
        } else {
            pessoas.forEach { p ->
                Divisoria()
                PessoaLinha(
                    pessoa = p,
                    comUf = false,
                    tag = ExplorarTags.pessoa(p.id.valor),
                    onClick = { send(Action.TocouPessoa(p.id, OrigemPerfilExplorar.Bancada)) },
                )
            }
        }
        if (bancada.total > 0) {
            Divisoria()
            val verTodos = verTodos(bancada, daUf)
            LinkDoCard(verTodos, ExplorarTags.VER_TODOS) { send(Action.TocouVerTodos) }
        }
    }
}

@Composable
private fun verTodos(bancada: Bancada, daUf: String): String =
    pluralStringResource(
        if (bancada.casa == Casa.Senado) R.plurals.explorar_ver_todos_senadores else R.plurals.explorar_ver_todos_deputados,
        quantidadePlural(bancada.total),
        bancada.total,
        daUf,
    )

/** Rodapé do card: texto accent + chevron decorativo, altura 48; o nome é o texto visível. */
@Composable
private fun LinkDoCard(texto: String, tag: String, onClick: () -> Unit) {
    val colors = Monitor.colors
    Row(
        modifier = Modifier
            .testTag(tag)
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = texto
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
    ) {
        Text(texto, style = ExplorarType.linkCard, color = colors.accent, modifier = Modifier.weight(1f))
        Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.iconSmall))
    }
}

/** Carregando sem cache: esqueleto do card como UM elemento "Carregando a bancada". */
@Composable
private fun CarregandoBancada() {
    SkeletonView(
        label = stringResource(R.string.explorar_bancada_carregando),
        modifier = Modifier.fillMaxWidth().testTag(ExplorarTags.CARREGANDO),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(260.dp), radius = MonitorRadius.lg)
    }
}

/** Erro sem cache, no lugar do card: mensagem (live region) + "Tentar de novo". O resto da tela continua. */
@Composable
private fun ErroDaBancada(send: (Action) -> Unit) {
    CartaoExplorar {
        Column(Modifier.padding(MonitorSpacing.lg), verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
            Text(
                stringResource(R.string.explorar_bancada_erro),
                style = MonitorType.body,
                color = Monitor.colors.ink,
                modifier = Modifier.testTag(ExplorarTags.ERRO).semantics { liveRegion = LiveRegionMode.Polite },
            )
            SecondaryButton(
                text = stringResource(R.string.explorar_tentar_de_novo),
                onClick = { send(Action.TocouTentarDeNovo) },
                modifier = Modifier.testTag(ExplorarTags.ERRO_TENTAR),
            )
        }
    }
}

/**
 * Card tracejado "E o vereador? E o deputado estadual?": UM botão com título + texto (sem repetir o chevron) que
 * troca para a aba Entenda.
 */
@Composable
private fun CartaoEntenda(send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val titulo = stringResource(R.string.explorar_entenda_titulo)
    val texto = stringResource(R.string.explorar_entenda_texto)
    val falado = stringResource(R.string.explorar_entenda_falado, titulo, texto)
    val shape = RoundedCornerShape(MonitorRadius.lg)
    Row(
        modifier = modifier
            .testTag(ExplorarTags.ENTENDA)
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .clip(shape)
            .clickable(role = Role.Button) { send(Action.TocouEntenda) }
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { send(Action.TocouEntenda); true }
            }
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
            .padding(horizontal = MonitorSpacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titulo, style = MonitorType.label, color = colors.ink)
            Text(texto, style = MonitorType.caption.copy(fontSize = 14.sp, lineHeight = 14.sp * 1.4f), color = colors.body)
        }
        Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
    }
}

/** Grade 2 colunas (1 em fonte de acessibilidade, pelo [AdaptiveGrid]); cada card UM botão "Saúde, 38 projetos andando". */
@Composable
private fun Temas(send: (Action) -> Unit, modifier: Modifier = Modifier) {
    AdaptiveGrid(items = Tema.entries, modifier = modifier, spacing = MonitorSpacing.sm) { tema, itemModifier ->
        CartaoTema(tema, send, itemModifier)
    }
}

@Composable
private fun CartaoTema(tema: Tema, send: (Action) -> Unit, modifier: Modifier) {
    val colors = Monitor.colors
    val nome = stringResource(tema.nome)
    val projetos = tema.projetosTexto()
    val falado = stringResource(R.string.explorar_tema_falado, nome, projetos)
    val cor = tema.cor()
    val shape = RoundedCornerShape(MonitorRadius.card)
    Column(
        modifier = modifier
            .testTag(ExplorarTags.tema(tema))
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .clip(shape)
            .background(colors.surface)
            .border(MonitorSize.cardBorder, colors.border, shape)
            // Borda esquerda colorida: decorativa (o nome basta, cor nunca sozinha).
            .drawBehind { drawRect(cor, size = size.copy(width = 4.dp.toPx())) }
            .clickable(role = Role.Button) { send(Action.TocouTema(nome)) }
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { send(Action.TocouTema(nome)); true }
            }
            .padding(start = 18.dp, end = 14.dp, top = MonitorSpacing.md, bottom = MonitorSpacing.md),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(nome, style = ExplorarType.tema, color = colors.ink)
        Text(projetos, style = MonitorType.caption, color = colors.muted)
    }
}

/** Listas em card: cada linha UM botão "título. fonte, atualização"; chevron decorativo. */
@Composable
private fun Listas(uf: UF, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val separadorVisual = stringResource(R.string.explorar_fonte_separador_visual)
    val separadorFalado = stringResource(R.string.explorar_fonte_separador_falado)
    CartaoExplorar(modifier) {
        ListaFiscalizar.entries.forEachIndexed { i, lista ->
            if (i > 0) Divisoria()
            val titulo = stringResource(lista.titulo)
            val fonte = lista.fonte(uf)
            val falado = stringResource(R.string.explorar_lista_falada, titulo, lista.fonte(uf, falada = true).joinToString(separadorFalado))
            Row(
                modifier = Modifier
                    .testTag(ExplorarTags.lista(lista))
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable(role = Role.Button) { send(Action.TocouLista(titulo)) }
                    .clearAndSetSemantics {
                        contentDescription = falado
                        role = Role.Button
                        onClick { send(Action.TocouLista(titulo)); true }
                    }
                    .padding(horizontal = MonitorSpacing.lg, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(titulo, style = ExplorarType.nome.copy(lineHeight = 16.sp * 1.3f), color = colors.ink)
                    Text(fonte.joinToString(separadorVisual), style = MonitorType.caption, color = colors.muted)
                }
                Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// --- Resultados da busca ---

private fun LazyListScope.resultados(busca: Busca, send: (Action) -> Unit) {
    item(key = "busca_titulo") { VisuallyHiddenHeading(stringResource(R.string.explorar_busca_titulo_resultados)) }
    when (busca) {
        Busca.Inativa -> Unit
        Busca.Buscando -> item(key = "buscando") { Buscando() }
        is Busca.Erro -> item(key = "busca_erro") { ErroDaBusca(send) }
        is Busca.Resultados -> if (busca.itens.isEmpty()) {
            item(key = "busca_vazio") {
                Text(
                    stringResource(R.string.explorar_busca_vazio, busca.termo),
                    style = MonitorType.body,
                    color = Monitor.colors.body,
                    modifier = Modifier.testTag(ExplorarTags.BUSCA_VAZIO).padding(MonitorSpacing.lg),
                )
            }
        } else {
            item(key = "busca_resultados") {
                CartaoExplorar(MargemSecao.padding(top = MonitorSpacing.lg)) {
                    busca.itens.forEachIndexed { i, p ->
                        if (i > 0) Divisoria()
                        PessoaLinha(
                            pessoa = p,
                            comUf = true,
                            tag = ExplorarTags.resultado(p.id.valor),
                            onClick = { send(Action.TocouPessoa(p.id, OrigemPerfilExplorar.Busca)) },
                        )
                    }
                }
            }
        }
    }
}

/** "Buscando": UM elemento (indicador + texto), sem live region (o anúncio é o do resultado). */
@Composable
private fun Buscando() {
    val texto = stringResource(R.string.explorar_buscando)
    Row(
        modifier = Modifier
            .testTag(ExplorarTags.BUSCANDO)
            .fillMaxWidth()
            .a11yElement(texto)
            .padding(MonitorSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
    ) {
        CircularProgressIndicator(color = Monitor.colors.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
        Text(texto, style = MonitorType.body, color = Monitor.colors.body)
    }
}

@Composable
private fun ErroDaBusca(send: (Action) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(MonitorSpacing.lg), verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
        Text(
            stringResource(R.string.explorar_busca_erro),
            style = MonitorType.body,
            color = Monitor.colors.ink,
            modifier = Modifier.testTag(ExplorarTags.BUSCA_ERRO).semantics { liveRegion = LiveRegionMode.Polite },
        )
        SecondaryButton(
            text = stringResource(R.string.explorar_tentar_de_novo),
            onClick = { send(Action.TocouTentarDeNovoBusca) },
            modifier = Modifier.testTag(ExplorarTags.BUSCA_ERRO_TENTAR),
        )
    }
}
