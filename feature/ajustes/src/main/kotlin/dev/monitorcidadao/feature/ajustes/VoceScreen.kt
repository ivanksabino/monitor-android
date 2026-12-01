package dev.monitorcidadao.feature.ajustes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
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
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.a11y.isAccessibilityFontScale
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Action
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Efeito
import dev.monitorcidadao.feature.ajustes.VoceViewModel.State

/** O que a feature Ajustes precisa que o app monte (arquitetura §4). Mesmos nomes do iOS (D-14). */
interface VoceFactory {
    /** Raiz da aba Você. A página de leitura do "Sobre" é a do Entenda (`Route.Leitura`), montada pelo app. */
    @Composable
    fun makeVoce(router: Router)
}

/** Identificadores da aba Você (05-voce.md § Identificadores). */
object VoceTags {
    const val TITULO = "voce_titulo"
    const val CONTEUDO = "voce_conteudo"
    const val CONTA = "voce_conta"
    const val SEGUINDO = "voce_seguindo"
    const val TAMANHO_TEXTO = "voce_tamanho_texto"
    const val MODO_DADOS = "voce_modo_dados"
    const val TEMA = "voce_tema"
    const val APAGAR = "voce_apagar"
    const val APAGAR_CONFIRMAR = "voce_apagar_confirmar"
    const val APAGAR_CANCELAR = "voce_apagar_cancelar"
    const val VERSAO = "voce_versao"

    fun notificacao(tipo: Notificacao) = "voce_notif_${tipo.chave}"
    fun leitura(id: String) = "voce_leitura_$id"
}

/** Liga o [VoceViewModel] à tela e anuncia o resultado do "Apagar dados" (a11y §10). */
@Composable
fun VoceRoute(viewModel: VoceViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val announcer = LocalA11yAnnouncer.current
    val resources = LocalResources.current
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    LaunchedEffect(viewModel) {
        viewModel.efeitos.collect { efeito ->
            val texto = when (efeito) {
                Efeito.DadosApagados -> R.string.voce_apagou
                Efeito.FalhaAoApagar -> R.string.voce_apagar_falhou
            }
            announcer.announce(resources.getString(texto))
        }
    }
    VoceScreen(state, viewModel::send)
}

/**
 * Tela burra, rolagem única: h1 "Você", cartão "Sem conta" (com a linha de quem você segue), e as seções Notificações,
 * Leitura, Privacidade e Sobre (h2 em overline, como a prancha), cada uma num card. Rodapé com versão e build.
 * O seletor de tema e o diálogo de apagar devolvem o foco ao botão que os abriu (a11y §4).
 */
@Composable
fun VoceScreen(state: State, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val titulo = stringResource(R.string.voce_titulo)
    val focoTema = remember { FocusRequester() }
    val focoApagar = remember { FocusRequester() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Monitor.colors.canvas)
            .semantics { paneTitle = titulo }
            .testTag(VoceTags.CONTEUDO)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MonitorSpacing.md)
            .padding(bottom = MonitorSpacing.xl),
    ) {
        SectionHeader(
            text = titulo,
            level = HeadingLevel.H1,
            modifier = Modifier.padding(horizontal = MonitorSpacing.xs).padding(top = MonitorSpacing.lg).testTag(VoceTags.TITULO),
        )
        CartaoConta(state.seguindo, send, Modifier.padding(top = MonitorSpacing.md))

        Secao(R.string.voce_notificacoes) {
            Text(
                stringResource(R.string.voce_notificacoes_nota),
                style = MonitorType.caption,
                color = Monitor.colors.muted,
                modifier = Modifier.padding(horizontal = MonitorSpacing.xs).padding(bottom = MonitorSpacing.sm),
            )
            Cartao {
                Notificacao.entries.forEachIndexed { i, tipo ->
                    if (i > 0) Divisoria()
                    val (t, sub, falado) = tipo.textos()
                    Interruptor(
                        titulo = stringResource(t),
                        subtitulo = stringResource(sub),
                        falado = stringResource(falado),
                        ligado = state.preferencias.notificacao(tipo),
                        tag = VoceTags.notificacao(tipo),
                        onAlternar = { send(Action.AlternouNotificacao(tipo, it)) },
                    )
                }
            }
        }

        Secao(R.string.voce_leitura) {
            Cartao {
                TamanhoDoTexto()
                Divisoria()
                Interruptor(
                    titulo = stringResource(R.string.voce_modo_dados_titulo),
                    subtitulo = stringResource(R.string.voce_modo_dados_sub),
                    falado = stringResource(R.string.voce_modo_dados_falado),
                    ligado = state.preferencias.modoDados,
                    tag = VoceTags.MODO_DADOS,
                    onAlternar = { send(Action.AlternouModoDados(it)) },
                )
                Divisoria()
                LinhaTema(state.preferencias.tema, focoTema) { send(Action.TocouTema) }
            }
        }

        Secao(R.string.voce_privacidade) {
            Cartao { BotaoApagar(focoApagar) { send(Action.TocouApagar) } }
        }

        Secao(R.string.voce_sobre) {
            Cartao {
                LinhaLeitura(VoceViewModel.LEITURA_FONTES, R.string.voce_leitura_fontes, send)
                Divisoria()
                LinhaLeitura(VoceViewModel.LEITURA_IA, R.string.voce_leitura_ia, send)
            }
        }

        Versao(state.versao, Modifier.padding(top = MonitorSpacing.xl, start = MonitorSpacing.xs))
    }

    if (state.escolhendoTema) TemaSheet(state.preferencias.tema, send)
    DevolverFocoAoFechar(aberta = state.escolhendoTema, alvo = focoTema)

    if (state.confirmandoApagar) DialogoApagar(send)
    DevolverFocoAoFechar(aberta = state.confirmandoApagar || state.apagando, alvo = focoApagar)
}

/** Título h2 da seção (overline da prancha; o leitor recebe o texto original, a11y §2) e o conteúdo. */
@Composable
private fun Secao(titulo: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = MonitorSpacing.xl)) {
        SectionHeader(
            text = stringResource(titulo),
            level = HeadingLevel.Overline,
            modifier = Modifier.padding(horizontal = MonitorSpacing.xs).padding(bottom = MonitorSpacing.sm),
        )
        content()
    }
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

@Composable
private fun Divisoria() {
    Box(Modifier.fillMaxWidth().height(MonitorSize.cardBorder).background(Monitor.colors.border).decorative())
}

// --- Cartão "Sem conta" ---

/**
 * Não é botão: ícone decorativo + título e texto como UM elemento (`voce_conta`). Abaixo, a linha "3 · pessoas que você
 * segue" é UM botão que leva à aba Início; some sem dado.
 */
@Composable
private fun CartaoConta(seguindo: Int?, send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val titulo = stringResource(R.string.voce_sem_conta_titulo)
    val texto = stringResource(R.string.voce_sem_conta_texto)
    Cartao(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(MonitorSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(colors.canvas).decorative(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MonitorIcons.Voce, contentDescription = null, tint = colors.ink, modifier = Modifier.size(24.dp))
            }
            Column(
                Modifier.weight(1f)
                    .testTag(VoceTags.CONTA)
                    .a11yElement(stringResource(R.string.voce_sem_conta_falado, titulo, texto)),
            ) {
                Text(titulo, style = MonitorType.body.copy(fontWeight = FontWeight.Bold), color = colors.ink)
                Text(texto, style = MonitorType.caption, color = colors.muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (seguindo != null) {
            Divisoria()
            LinhaSeguindo(seguindo) { send(Action.TocouSeguindo) }
        }
    }
}

@Composable
private fun LinhaSeguindo(n: Int, onClick: () -> Unit) {
    val colors = Monitor.colors
    val falado = pluralStringResource(R.plurals.voce_seguindo_falado, n, n)
    Row(
        modifier = Modifier
            .testTag(VoceTags.SEGUINDO)
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
    ) {
        Text(n.toString(), style = MonitorType.headline, color = colors.ink)
        Text(
            pluralStringResource(R.plurals.voce_seguindo_rotulo, n),
            style = MonitorType.caption,
            color = colors.muted,
            modifier = Modifier.weight(1f),
        )
        Chevron()
    }
}

@Composable
private fun Chevron() {
    Icon(MonitorIcons.ChevronDireita, contentDescription = null, tint = Monitor.colors.graphNeutral, modifier = Modifier.size(18.dp))
}

// --- Linhas ---

private val TituloDaLinha = MonitorType.label.copy(fontWeight = FontWeight.SemiBold)
private val ValorDaLinha = MonitorType.caption.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium)

private fun Notificacao.textos(): Triple<Int, Int, Int> = when (this) {
    Notificacao.Votos -> Triple(R.string.voce_notif_votos_titulo, R.string.voce_notif_votos_sub, R.string.voce_notif_votos_falado)
    Notificacao.Gastos -> Triple(R.string.voce_notif_gastos_titulo, R.string.voce_notif_gastos_sub, R.string.voce_notif_gastos_falado)
    Notificacao.Resumo -> Triple(R.string.voce_notif_resumo_titulo, R.string.voce_notif_resumo_sub, R.string.voce_notif_resumo_falado)
}

/**
 * Linha inteira = UM interruptor (a11y §6): id, nome fixo (título + subtítulo), papel de interruptor e estado no MESMO
 * nó (QA-A1: `clearAndSetSemantics` depois do `toggleable`, que guarda papel, estado e ação). O `Switch` é só visual.
 * Em fonte de acessibilidade o interruptor desce para a linha de baixo.
 */
@Composable
private fun Interruptor(
    titulo: String,
    subtitulo: String,
    falado: String,
    ligado: Boolean,
    tag: String,
    onAlternar: (Boolean) -> Unit,
) {
    val colors = Monitor.colors
    val linha = Modifier
        .testTag(tag)
        .fillMaxWidth()
        .defaultMinSize(minHeight = 60.dp)
        .toggleable(value = ligado, role = Role.Switch, onValueChange = onAlternar)
        .clearAndSetSemantics {
            contentDescription = falado
            role = Role.Switch
            toggleableState = ToggleableState(ligado)
            onClick { onAlternar(!ligado); true }
        }
        .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm)
    val textos: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(titulo, style = TituloDaLinha, color = colors.ink)
            Text(subtitulo, style = MonitorType.caption, color = colors.muted)
        }
    }
    val chave: @Composable () -> Unit = {
        Switch(
            checked = ligado,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.accent,
                checkedThumbColor = colors.onAccent,
                uncheckedTrackColor = colors.segmentTrack,
                uncheckedBorderColor = colors.border,
                uncheckedThumbColor = colors.muted,
            ),
        )
    }
    if (isAccessibilityFontScale()) {
        Column(linha, verticalArrangement = Arrangement.spacedBy(MonitorSpacing.sm)) {
            textos(Modifier.fillMaxWidth())
            chave()
        }
    } else {
        Row(linha, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
            textos(Modifier.weight(1f))
            chave()
        }
    }
}

/** Título + valor à direita (ou embaixo, em fonte de acessibilidade). */
@Composable
private fun LinhaComValor(titulo: String, valor: String, modifier: Modifier, chevron: Boolean) {
    val colors = Monitor.colors
    val conteudo = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 52.dp)
        .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm)
    if (isAccessibilityFontScale()) {
        Row(conteudo, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = TituloDaLinha, color = colors.ink)
                Text(valor, style = ValorDaLinha, color = colors.muted)
            }
            if (chevron) Chevron()
        }
    } else {
        Row(conteudo, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md)) {
            Text(titulo, style = TituloDaLinha, color = colors.ink, modifier = Modifier.weight(1f))
            Text(valor, style = ValorDaLinha, color = colors.muted)
            if (chevron) Chevron()
        }
    }
}

/** Informativa, não é botão: UM elemento "Tamanho do texto: segue o ajuste do aparelho". */
@Composable
private fun TamanhoDoTexto() {
    LinhaComValor(
        titulo = stringResource(R.string.voce_tamanho_texto),
        valor = stringResource(R.string.voce_tamanho_texto_valor),
        modifier = Modifier.testTag(VoceTags.TAMANHO_TEXTO).a11yElement(stringResource(R.string.voce_tamanho_texto_falado)),
        chevron = false,
    )
}

@Composable
internal fun Tema.rotulo(): String = stringResource(
    when (this) {
        Tema.Auto -> R.string.voce_tema_auto
        Tema.Claro -> R.string.voce_tema_claro
        Tema.Escuro -> R.string.voce_tema_escuro
    },
)

/** Botão "Tema": nome fixo "Tema" e o valor na semântica (`stateDescription`); recebe o foco de volta da sheet. */
@Composable
private fun LinhaTema(tema: Tema, foco: FocusRequester, onClick: () -> Unit) {
    val nome = stringResource(R.string.voce_tema)
    val valor = tema.rotulo()
    LinhaComValor(
        titulo = nome,
        valor = valor,
        modifier = Modifier
            .testTag(VoceTags.TEMA)
            .focusRequester(foco)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = nome
                stateDescription = valor
                role = Role.Button
                onClick { onClick(); true }
            },
        chevron = true,
    )
}

/** UM botão: título (`text/ink`) + subtítulo; lixeira decorativa. Recebe o foco de volta do diálogo. */
@Composable
private fun BotaoApagar(foco: FocusRequester, onClick: () -> Unit) {
    val colors = Monitor.colors
    val titulo = stringResource(R.string.voce_apagar)
    val sub = stringResource(R.string.voce_apagar_sub)
    val falado = stringResource(R.string.voce_apagar_falado, titulo, sub)
    Row(
        modifier = Modifier
            .testTag(VoceTags.APAGAR)
            .focusRequester(foco)
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(MonitorIcons.Lixeira, contentDescription = null, tint = colors.ink, modifier = Modifier.padding(top = 2.dp).size(MonitorSize.icon))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = TituloDaLinha, color = colors.ink)
            Text(sub, style = MonitorType.caption, color = colors.muted, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Página do "Sobre": UM botão com o título; chevron decorativo. */
@Composable
private fun LinhaLeitura(id: String, titulo: Int, send: (Action) -> Unit) {
    val colors = Monitor.colors
    val texto = stringResource(titulo)
    val abrir = { send(Action.TocouLeitura(id)) }
    Row(
        modifier = Modifier
            .testTag(VoceTags.leitura(id))
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(role = Role.Button, onClick = abrir)
            .clearAndSetSemantics {
                contentDescription = texto
                role = Role.Button
                onClick { abrir(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        Text(texto, style = TituloDaLinha, color = colors.ink, modifier = Modifier.weight(1f))
        Chevron()
    }
}

/** "Versão 0.1.0 (1)" na tela; UM elemento "Versão 0.1.0, build 1". */
@Composable
private fun Versao(versao: VersaoDoApp, modifier: Modifier = Modifier) {
    val build = versao.build.toString()
    Text(
        stringResource(R.string.voce_versao, versao.nome, build),
        style = MonitorType.caption,
        color = Monitor.colors.muted,
        modifier = modifier
            .testTag(VoceTags.VERSAO)
            .a11yElement(stringResource(R.string.voce_versao_falado, versao.nome, build)),
    )
}

// --- Diálogo "Apagar dados deste aparelho" ---

/** `AlertDialog` do sistema: prende o foco (a11y §11). "Apagar" em `signal/nao` (destrutivo, com o texto dizendo). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DialogoApagar(send: (Action) -> Unit) {
    val colors = Monitor.colors
    AlertDialog(
        onDismissRequest = { send(Action.CancelouApagar) },
        // O diálogo é outra janela: sem isto os testTags não viram resource-id para o Trail (BUG-004).
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        containerColor = colors.surface,
        titleContentColor = colors.ink,
        textContentColor = colors.body,
        title = { Text(stringResource(R.string.voce_apagar_dialogo_titulo), style = MonitorType.headline) },
        text = { Text(stringResource(R.string.voce_apagar_dialogo_texto), style = MonitorType.body) },
        confirmButton = {
            TextButton(
                onClick = { send(Action.ConfirmouApagar) },
                modifier = Modifier.testTag(VoceTags.APAGAR_CONFIRMAR),
            ) {
                Text(stringResource(R.string.voce_apagar_dialogo_apagar), style = MonitorType.label, color = colors.signalNao)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { send(Action.CancelouApagar) },
                modifier = Modifier.testTag(VoceTags.APAGAR_CANCELAR),
            ) {
                Text(stringResource(R.string.voce_apagar_dialogo_cancelar), style = MonitorType.label, color = colors.accent)
            }
        },
    )
}
