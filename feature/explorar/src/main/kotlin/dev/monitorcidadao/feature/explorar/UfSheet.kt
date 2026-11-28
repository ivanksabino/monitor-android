package dev.monitorcidadao.feature.explorar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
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
import dev.monitorcidadao.core.designsystem.format.rememberMonitorFormat
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.explorar.ExplorarViewModel.Action
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Collator

/** Identificadores da sheet "Seu estado" (contrato § Identificadores). */
object UfSheetTags {
    const val TITULO = "uf_sheet_titulo"
    const val FECHAR = "uf_sheet_fechar"

    fun uf(uf: UF) = "uf_${uf.sigla}"
}

/**
 * Sheet "Seu estado": "Fechar" no topo (como as sheets do Perfil, D-23), h1 e as 27 UFs por nome ("Acre" …
 * "Tocantins"). Cada UF é um botão com o selecionado na semântica (não no label) e uma marca visual (cor nunca
 * sozinha). Tocar seleciona, salva e fecha. A `ModalBottomSheet` prende o foco (a11y §11); ao fechar, a tela devolve
 * o foco ao "Mudar estado" (a11y §4).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun UfSheet(selecionada: UF?, send: (Action) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val fecharCom: (Action) -> Unit = { acao -> scope.launch { sheet.hide() }.invokeOnCompletion { send(acao) } }
    val format = rememberMonitorFormat()
    val porNome = remember(format) {
        val collator = Collator.getInstance(format.locale)
        UF.entries.map { it to format.uf(it.sigla) }.sortedWith { a, b -> collator.compare(a.second, b.second) }
    }
    ModalBottomSheet(
        onDismissRequest = { send(Action.FechouSeletorUf) },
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
                text = stringResource(R.string.uf_sheet_fechar),
                onClick = { fecharCom(Action.FechouSeletorUf) },
                modifier = Modifier.align(Alignment.End).testTag(UfSheetTags.FECHAR),
            )
            SectionHeader(
                text = stringResource(R.string.uf_sheet_titulo),
                level = HeadingLevel.H1,
                modifier = Modifier.testTag(UfSheetTags.TITULO),
            )
            LazyColumn {
                items(porNome, key = { it.first.sigla }) { (uf, nome) ->
                    LinhaUf(uf, nome, selecionada = uf == selecionada) { fecharCom(Action.EscolheuUf(uf)) }
                }
            }
        }
    }
}

@Composable
private fun LinhaUf(uf: UF, nome: String, selecionada: Boolean, onClick: () -> Unit) {
    val colors = Monitor.colors
    Row(
        modifier = Modifier
            .testTag(UfSheetTags.uf(uf))
            .fillMaxWidth()
            .defaultMinSize(minHeight = MonitorTouch.minTarget)
            .selectable(selected = selecionada, role = Role.Button, onClick = onClick)
            // id, nome, papel e selecionado no MESMO nó; o texto e a marca saem da árvore (BUG-006).
            .clearAndSetSemantics { text = AnnotatedString(nome) }
            .padding(vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        Text(
            nome,
            style = MonitorType.body.copy(fontWeight = if (selecionada) FontWeight.Bold else FontWeight.Normal),
            color = if (selecionada) colors.ink else colors.body,
            modifier = Modifier.weight(1f),
        )
        if (selecionada) {
            Icon(MonitorIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(MonitorSize.icon))
        } else {
            Spacer(Modifier.size(MonitorSize.icon))
        }
    }
}

/** Última abertura vista da sheet (não é estado de UI: mudar não recompõe). */
private class SheetAnterior(var aberta: Boolean)

/**
 * Ao fechar a sheet (escolhendo, Fechar ou gesto), devolve o foco ao "Mudar estado" — só com leitor de tela ativo e
 * depois que a sheet saiu da composição (um foco imediato se perde na animação), como no Perfil.
 */
@Composable
internal fun DevolverFocoAoFecharSheet(aberta: Boolean, alvo: FocusRequester) {
    val anterior = remember { SheetAnterior(aberta) }
    val leitorAtivo = LocalScreenReaderEnabled.current
    LaunchedEffect(aberta) {
        val fechou = anterior.aberta && !aberta
        anterior.aberta = aberta
        if (!fechou || !leitorAtivo) return@LaunchedEffect
        delay(FOCO_APOS_SHEET_MS)
        // O botão pode ter saído da tela (lista rolada): sem alvo, o foco fica onde o sistema pôs.
        runCatching { alvo.requestFocus() }
    }
}
