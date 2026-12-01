package dev.monitorcidadao.feature.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorTouch
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.LocalScreenReaderEnabled
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SecondaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.feature.ajustes.VoceViewModel.Action
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Identificadores do seletor de tema (05-voce.md § Identificadores). */
object TemaSheetTags {
    const val TITULO = "tema_sheet_titulo"
    const val FECHAR = "tema_sheet_fechar"

    fun opcao(tema: Tema) = "tema_${tema.chave}"
}

/**
 * Seletor de tema: "Fechar" no topo (como as outras sheets, D-23), h1 "Tema" e as 3 opções num grupo de escolha única
 * (`selectableGroup` + cada uma `selectable` com `Role.RadioButton`; a atual com selecionado na semântica e uma marca
 * de check decorativa). Tocar salva, aplica e fecha. A `ModalBottomSheet` prende o foco (a11y §11).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun TemaSheet(atual: Tema, send: (Action) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val fecharCom: (Action) -> Unit = { acao -> scope.launch { sheet.hide() }.invokeOnCompletion { send(acao) } }
    ModalBottomSheet(
        onDismissRequest = { send(Action.FechouSeletorTema) },
        sheetState = sheet,
        containerColor = Monitor.colors.surface,
        // A sheet é outra janela (dialog): sem isto os testTags não viram resource-id para o Trail (BUG-004).
        modifier = Modifier.semantics { testTagsAsResourceId = true },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MonitorSpacing.lg)
                .padding(bottom = MonitorSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
        ) {
            SecondaryButton(
                text = stringResource(R.string.tema_sheet_fechar),
                onClick = { fecharCom(Action.FechouSeletorTema) },
                modifier = Modifier.align(Alignment.End).testTag(TemaSheetTags.FECHAR),
            )
            SectionHeader(
                text = stringResource(R.string.voce_tema),
                level = HeadingLevel.H1,
                modifier = Modifier.testTag(TemaSheetTags.TITULO),
            )
            Column(Modifier.selectableGroup()) {
                Tema.entries.forEach { tema ->
                    OpcaoTema(tema, selecionada = tema == atual) { fecharCom(Action.EscolheuTema(tema)) }
                }
            }
        }
    }
}

@Composable
private fun OpcaoTema(tema: Tema, selecionada: Boolean, onClick: () -> Unit) {
    val colors = Monitor.colors
    val nome = tema.rotulo()
    val falado = if (tema == Tema.Auto) stringResource(R.string.tema_auto_falado) else nome
    Row(
        modifier = Modifier
            .testTag(TemaSheetTags.opcao(tema))
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .selectable(selected = selecionada, role = Role.RadioButton, onClick = onClick)
            // id, nome, papel e selecionado no MESMO nó; textos e marca saem da árvore (BUG-006).
            .clearAndSetSemantics { contentDescription = falado }
            .padding(vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                nome,
                style = MonitorType.body.copy(fontWeight = if (selecionada) FontWeight.Bold else FontWeight.Normal),
                color = if (selecionada) colors.ink else colors.body,
            )
            if (tema == Tema.Auto) {
                Text(stringResource(R.string.tema_auto_sub), style = MonitorType.caption, color = colors.muted)
            }
        }
        if (selecionada) {
            Icon(MonitorIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.icon))
        } else {
            Spacer(Modifier.size(MonitorSize.icon))
        }
    }
}

/** Espera a sheet/diálogo sair da composição antes de mover o foco (um foco imediato se perde na animação). */
internal const val FOCO_APOS_FECHAR_MS = 350L

/** Última abertura vista (não é estado de UI: mudar não recompõe). */
private class AberturaAnterior(var aberta: Boolean)

/**
 * Ao fechar a sheet do tema ou o diálogo de apagar (escolhendo, confirmando, cancelando ou por gesto), devolve o foco
 * ao botão que abriu (a11y §4) — só com leitor de tela ativo e depois que a janela saiu.
 */
@Composable
internal fun DevolverFocoAoFechar(aberta: Boolean, alvo: FocusRequester) {
    val anterior = remember { AberturaAnterior(aberta) }
    val leitorAtivo = LocalScreenReaderEnabled.current
    LaunchedEffect(aberta) {
        val fechou = anterior.aberta && !aberta
        anterior.aberta = aberta
        if (!fechou || !leitorAtivo) return@LaunchedEffect
        delay(FOCO_APOS_FECHAR_MS)
        runCatching { alvo.requestFocus() }
    }
}
