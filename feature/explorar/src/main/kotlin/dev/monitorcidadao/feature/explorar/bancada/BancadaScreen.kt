package dev.monitorcidadao.feature.explorar.bancada

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.component.CircleIconButton
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.ListFooter
import dev.monitorcidadao.core.designsystem.component.ListFooterState
import dev.monitorcidadao.core.designsystem.component.SectionHeader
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
    const val FIM = "bancada_fim"
    const val ERRO_TENTAR = "bancada_erro_tentar"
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
        if (state.itens.isNotEmpty()) {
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
        }
        item(key = "rodape") {
            val erroPrimeira = (state.paginacao as? StatusPagina.Erro)?.primeiraPagina == true
            ListFooter(
                state = state.paginacao.paraRodape(),
                onRetry = { send(Action.TocouTentarDeNovo) },
                loadingLabel = stringResource(
                    if (state.itens.isEmpty()) R.string.bancada_carregando else R.string.bancada_carregando_mais,
                ),
                errorText = stringResource(if (erroPrimeira) R.string.bancada_erro else R.string.bancada_erro_pagina),
                retryText = stringResource(R.string.explorar_tentar_de_novo),
                endText = if (state.itens.isEmpty()) {
                    stringResource(R.string.explorar_bancada_vazia)
                } else {
                    pluralStringResource(
                        if (casa == Casa.Senado) R.plurals.bancada_fim_senadores else R.plurals.bancada_fim_deputados,
                        quantidadePlural(state.itens.size),
                        state.itens.size,
                        daUf,
                    )
                },
                retryTag = BancadaTags.ERRO_TENTAR,
                endTag = BancadaTags.FIM,
            )
        }
    }
}

private fun StatusPagina.paraRodape(): ListFooterState = when (this) {
    StatusPagina.Ocioso -> ListFooterState.Ocioso
    StatusPagina.CarregandoPrimeira, StatusPagina.CarregandoMais -> ListFooterState.Carregando
    is StatusPagina.Erro -> ListFooterState.Erro
    StatusPagina.Fim -> ListFooterState.Fim
}
