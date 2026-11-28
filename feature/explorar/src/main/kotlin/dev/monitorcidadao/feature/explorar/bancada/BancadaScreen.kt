package dev.monitorcidadao.feature.explorar.bancada

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.component.CircleIconButton
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.ListFooter
import dev.monitorcidadao.core.designsystem.component.ListFooterState
import dev.monitorcidadao.core.designsystem.component.PrimaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.component.SkeletonBlock
import dev.monitorcidadao.core.designsystem.component.SkeletonView
import dev.monitorcidadao.core.designsystem.format.quantidadePlural
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.CartaoExplorar
import dev.monitorcidadao.feature.explorar.Divisoria
import dev.monitorcidadao.feature.explorar.PessoaLinha
import dev.monitorcidadao.feature.explorar.R
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel.Action
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel.State

/** Identificadores da tela "Bancada" (contrato § Identificadores). */
object BancadaTags {
    const val TITULO = "bancada_titulo"
    const val VOLTAR = "bancada_voltar"
    /** Prefixo do rodapé (`bancada_carregando`, `bancada_erro_tentar`, `bancada_fim`), como no iOS. */
    const val PREFIXO = "bancada"
    const val CARREGANDO = "bancada_carregando"
    const val ERRO = "bancada_erro"
    const val ERRO_TENTAR = "bancada_erro_tentar"
    const val VAZIA = "bancada_vazia"
    const val FIM = "bancada_fim"
    const val LISTA = "bancada_lista"

    fun pessoa(id: String) = "bancada_pessoa_$id"
}

@Composable
fun BancadaRoute(viewModel: BancadaViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    BancadaScreen(viewModel.uf, viewModel.casa, state, viewModel::send)
}

/**
 * "Deputados federais da Paraíba" / "Senadores da Paraíba" (h1), Voltar visível (primeiro foco, a11y §1, como a
 * tela Post) e a lista completa com a mesma linha de pessoa do Explorar. Rodapé do [ListFooter]: carregar a próxima
 * página não rouba foco nem anuncia; erro com "Tentar de novo" focável; fim "Você viu os 12 deputados da Paraíba".
 * Sem pessoas ainda: esqueleto, erro da primeira página ou bancada vazia (mesmos ids do iOS).
 */
@Composable
fun BancadaScreen(uf: UF, casa: Casa, state: State, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val daUf = rememberMonitorFormat().ufComPreposicao(uf.sigla)
    val titulo = stringResource(if (casa == Casa.Senado) R.string.bancada_titulo_senadores else R.string.bancada_titulo_deputados, daUf)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Monitor.colors.canvas)
            .semantics { paneTitle = titulo }
            .testTag(BancadaTags.LISTA),
        contentPadding = PaddingValues(MonitorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
    ) {
        item(key = "topo") {
            Column(verticalArrangement = Arrangement.spacedBy(MonitorSpacing.sm)) {
                CircleIconButton(
                    icon = MonitorIcons.Voltar,
                    contentDescription = stringResource(R.string.explorar_voltar),
                    onClick = { send(Action.TocouVoltar) },
                    background = Monitor.colors.surface,
                    tint = Monitor.colors.ink,
                    modifier = Modifier.testTag(BancadaTags.VOLTAR),
                )
                SectionHeader(text = titulo, level = HeadingLevel.H1, modifier = Modifier.testTag(BancadaTags.TITULO))
            }
        }
        if (state.itens.isEmpty()) {
            item(key = "estado") { SemItens(state.paginacao, send) }
        } else {
            item(key = "lista") {
                CartaoExplorar(Modifier.padding(top = MonitorSpacing.sm)) {
                    state.itens.forEachIndexed { i, p ->
                        if (i > 0) Divisoria()
                        // Paginação: cada linha que entra pede a próxima página; o Paginator só busca perto do fim.
                        LaunchedEffect(p.id) { send(Action.ChegouPerto(p.id)) }
                        PessoaLinha(
                            pessoa = p,
                            comUf = false,
                            tag = BancadaTags.pessoa(p.id.valor),
                            onClick = { send(Action.TocouPessoa(p.id)) },
                        )
                    }
                }
            }
            item(key = "rodape") {
                ListFooter(
                    state = state.paginacao.paraRodape(),
                    onRetry = { send(Action.TocouTentarDeNovo) },
                    loadingLabel = stringResource(R.string.bancada_carregando_mais),
                    errorText = stringResource(R.string.bancada_erro_pagina),
                    retryText = stringResource(R.string.explorar_tentar_de_novo),
                    endText = pluralStringResource(
                        if (casa == Casa.Senado) R.plurals.bancada_fim_senadores else R.plurals.bancada_fim_deputados,
                        quantidadePlural(state.itens.size),
                        state.itens.size,
                        daUf,
                    ),
                    testTagPrefix = BancadaTags.PREFIXO,
                )
            }
        }
    }
}

/**
 * Sem nenhuma pessoa ainda (como no iOS): esqueleto "Carregando a bancada" (um elemento), erro da primeira página com
 * "Tentar de novo", ou a bancada vazia.
 */
@Composable
private fun SemItens(paginacao: StatusPagina, send: (Action) -> Unit) {
    val colors = Monitor.colors
    when {
        paginacao is StatusPagina.Erro -> Column(
            modifier = Modifier.fillMaxWidth().padding(top = MonitorSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
        ) {
            Text(
                stringResource(R.string.bancada_erro),
                style = MonitorType.body,
                color = colors.ink,
                modifier = Modifier.testTag(BancadaTags.ERRO).semantics { liveRegion = LiveRegionMode.Polite },
            )
            PrimaryButton(
                text = stringResource(R.string.explorar_tentar_de_novo),
                onClick = { send(Action.TocouTentarDeNovo) },
                modifier = Modifier.testTag(BancadaTags.ERRO_TENTAR),
            )
        }
        paginacao == StatusPagina.Fim -> Text(
            stringResource(R.string.explorar_bancada_vazia),
            style = MonitorType.body,
            color = colors.body,
            modifier = Modifier.testTag(BancadaTags.VAZIA).padding(top = MonitorSpacing.sm),
        )
        else -> SkeletonView(
            label = stringResource(R.string.bancada_carregando),
            modifier = Modifier.fillMaxWidth().padding(top = MonitorSpacing.sm).testTag(BancadaTags.CARREGANDO),
        ) {
            repeat(6) {
                Row(Modifier.padding(vertical = MonitorSpacing.sm), horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
                    SkeletonBlock(Modifier.size(MonitorSize.avatarSmall), radius = MonitorRadius.pill)
                    Column(verticalArrangement = Arrangement.spacedBy(MonitorSpacing.xs)) {
                        SkeletonBlock(Modifier.width(160.dp).height(16.dp))
                        SkeletonBlock(Modifier.width(120.dp).height(12.dp))
                    }
                }
            }
        }
    }
}

private fun StatusPagina.paraRodape(): ListFooterState = when (this) {
    StatusPagina.Ocioso -> ListFooterState.Ocioso
    StatusPagina.CarregandoPrimeira, StatusPagina.CarregandoMais -> ListFooterState.Carregando
    is StatusPagina.Erro -> ListFooterState.Erro
    StatusPagina.Fim -> ListFooterState.Fim
}
