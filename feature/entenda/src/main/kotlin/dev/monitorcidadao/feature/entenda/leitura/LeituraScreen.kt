package dev.monitorcidadao.feature.entenda.leitura

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalUriHandler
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.component.CircleIconButton
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.PrimaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.component.SkeletonBlock
import dev.monitorcidadao.core.designsystem.component.SkeletonView
import dev.monitorcidadao.core.designsystem.component.VisuallyHiddenHeading
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.BlocoLeitura
import dev.monitorcidadao.domain.Leitura
import dev.monitorcidadao.feature.entenda.AvisoDadosSalvos
import dev.monitorcidadao.feature.entenda.R
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.Action
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.Efeito
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel.State

/** Identificadores da página de leitura (contrato § Identificadores + estados, como as outras telas). */
object LeituraTags {
    const val TITULO = "leitura_titulo"
    const val VOLTAR = "leitura_voltar"
    const val CONTEUDO = "leitura_conteudo"
    const val CARREGANDO = "leitura_carregando"
    const val ERRO = "leitura_erro"
    const val ERRO_TENTAR = "leitura_erro_tentar"
    const val DADOS_SALVOS = "leitura_dados_salvos"
    const val ATUALIZADO = "leitura_atualizado"

    /** Fonte [n] do rodapé, contando de 1. */
    fun fonte(n: Int) = "leitura_fonte_$n"
}

/** Liga o [LeituraViewModel] à tela; links externos vão para o navegador do sistema (`Intent.ACTION_VIEW`). */
@Composable
fun LeituraRoute(viewModel: LeituraViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    LaunchedEffect(viewModel) {
        viewModel.efeitos.collect { efeito ->
            when (efeito) {
                is Efeito.AbrirNoNavegador -> runCatching { uriHandler.openUri(efeito.url) }
            }
        }
    }
    LeituraScreen(state, viewModel::send)
}

/**
 * Voltar visível (primeiro foco, a11y §1, como Post e Bancada), título h1, seções h2 com parágrafos e itens, e o
 * rodapé "Fonte:" com os links externos ("… . Abre fora do app", D-33) e "Atualizado em …". Texto em `body`, quebra de linha
 * natural (sem corte nem rolagem horizontal em fonte 200%).
 */
@Composable
fun LeituraScreen(state: State, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val leitura = state.leitura
    val tituloPainel = leitura?.titulo ?: stringResource(R.string.leitura_titulo_padrao)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Monitor.colors.canvas)
            .semantics { paneTitle = tituloPainel }
            .testTag(LeituraTags.CONTEUDO),
        contentPadding = PaddingValues(MonitorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        item(key = "voltar") {
            CircleIconButton(
                icon = MonitorIcons.Voltar,
                contentDescription = stringResource(R.string.leitura_voltar),
                onClick = { send(Action.TocouVoltar) },
                background = Monitor.colors.surface,
                tint = Monitor.colors.ink,
                modifier = Modifier.testTag(LeituraTags.VOLTAR),
            )
        }
        when {
            leitura != null -> conteudo(leitura, state.mostrandoDadosSalvos, send)
            state.erro != null -> item(key = "erro") { Erro(send) }
            else -> item(key = "carregando") { Carregando() }
        }
    }
}

private fun LazyListScope.conteudo(leitura: Leitura, dadosSalvos: Boolean, send: (Action) -> Unit) {
    item(key = "titulo") {
        SectionHeader(text = leitura.titulo, level = HeadingLevel.H1, modifier = Modifier.testTag(LeituraTags.TITULO))
    }
    if (dadosSalvos) {
        item(key = "dados_salvos") { AvisoDadosSalvos(tag = LeituraTags.DADOS_SALVOS) }
    }
    leitura.blocos.forEachIndexed { i, bloco ->
        item(key = "bloco_$i") { Bloco(bloco) }
    }
    item(key = "rodape") { Rodape(leitura, send) }
}

@Composable
private fun Bloco(bloco: BlocoLeitura) {
    val colors = Monitor.colors
    when (bloco) {
        is BlocoLeitura.Titulo -> SectionHeader(text = bloco.texto, level = HeadingLevel.H2, modifier = Modifier.padding(top = MonitorSpacing.sm))
        is BlocoLeitura.Paragrafo -> Text(bloco.texto, style = MonitorType.body, color = colors.body)
        // Marcador decorativo: o item é o texto.
        is BlocoLeitura.Item -> Row(horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm)) {
            Text("•", style = MonitorType.body, color = colors.muted, modifier = Modifier.decorative())
            Text(bloco.texto, style = MonitorType.body, color = colors.body, modifier = Modifier.weight(1f))
        }
    }
}

/** "Fonte:" + um botão por link externo ("Constituição Federal. Abre fora do app", D-33) e "Atualizado em 12 de março de 2027". */
@Composable
private fun Rodape(leitura: Leitura, send: (Action) -> Unit) {
    val colors = Monitor.colors
    val format = rememberMonitorFormat()
    Column(Modifier.fillMaxWidth().padding(top = MonitorSpacing.md)) {
        if (leitura.fontes.isNotEmpty()) {
            Text(stringResource(R.string.leitura_fonte), style = MonitorType.label, color = colors.ink)
            leitura.fontes.forEachIndexed { i, fonte ->
                // Sem ponto duplo quando o texto do servidor já termina em ponto.
                val falado = stringResource(R.string.leitura_abre_fora, fonte.texto.trimEnd().trimEnd('.'))
                val abrir = { send(Action.TocouFonte(fonte.url)) }
                Row(
                    modifier = Modifier
                        .testTag(LeituraTags.fonte(i + 1))
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = MonitorTouch.minTarget)
                        .clip(RoundedCornerShape(MonitorRadius.sm))
                        .clickable(role = Role.Button, onClick = abrir)
                        .clearAndSetSemantics {
                            contentDescription = falado
                            role = Role.Button
                            onClick { abrir(); true }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
                ) {
                    Text(fonte.texto, style = MonitorType.body, color = colors.accent, modifier = Modifier.weight(1f, fill = false))
                    Icon(MonitorIcons.LinkExterno, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.iconSmall))
                }
            }
        }
        leitura.atualizadoEm?.let { data ->
            Text(
                stringResource(R.string.leitura_atualizado_em, format.dataLonga(data.toLocalDate())),
                style = MonitorType.caption,
                color = colors.muted,
                modifier = Modifier.testTag(LeituraTags.ATUALIZADO).padding(top = MonitorSpacing.sm),
            )
        }
    }
}

/** Carregando sem cache: h1 oculto (a tela sempre tem título) + esqueleto como UM elemento. */
@Composable
private fun Carregando() {
    Column {
        VisuallyHiddenHeading(stringResource(R.string.leitura_titulo_padrao), Modifier.testTag(LeituraTags.TITULO))
        SkeletonView(label = stringResource(R.string.leitura_carregando), modifier = Modifier.fillMaxWidth().testTag(LeituraTags.CARREGANDO)) {
            SkeletonBlock(Modifier.fillMaxWidth(0.8f).height(32.dp))
            repeat(5) { SkeletonBlock(Modifier.padding(top = MonitorSpacing.md).fillMaxWidth().height(18.dp)) }
        }
    }
}

/** Erro sem cache (inclusive leitura que não existe): h1 oculto, mensagem (live region) e "Tentar de novo". */
@Composable
private fun Erro(send: (Action) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
        VisuallyHiddenHeading(stringResource(R.string.leitura_titulo_padrao), Modifier.testTag(LeituraTags.TITULO))
        Text(
            stringResource(R.string.leitura_erro),
            style = MonitorType.body,
            color = Monitor.colors.ink,
            modifier = Modifier.testTag(LeituraTags.ERRO).semantics { liveRegion = LiveRegionMode.Polite },
        )
        PrimaryButton(
            text = stringResource(R.string.entenda_tentar_de_novo),
            onClick = { send(Action.TocouTentarDeNovo) },
            modifier = Modifier.testTag(LeituraTags.ERRO_TENTAR),
        )
    }
}
