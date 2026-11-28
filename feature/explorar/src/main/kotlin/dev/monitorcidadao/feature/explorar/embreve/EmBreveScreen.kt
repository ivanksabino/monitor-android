package dev.monitorcidadao.feature.explorar.embreve

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.component.CircleIconButton
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.feature.explorar.R

object EmBreveTags {
    const val TITULO = "em_breve_titulo"
    const val TEXTO = "em_breve_texto"
    const val VOLTAR = "em_breve_voltar"
}

/**
 * "Em breve" de temas e listas do Explorar: Voltar visível (primeiro foco, a11y §1), h1 com o [titulo] recebido e o
 * texto do contrato.
 */
@Composable
fun EmBreveScreen(titulo: String, onVoltar: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .semantics { paneTitle = titulo }
            .verticalScroll(rememberScrollState())
            .padding(MonitorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(MonitorSpacing.sm),
    ) {
        CircleIconButton(
            icon = MonitorIcons.Voltar,
            contentDescription = stringResource(R.string.explorar_voltar),
            onClick = onVoltar,
            background = colors.surface,
            tint = colors.ink,
            modifier = Modifier.testTag(EmBreveTags.VOLTAR),
        )
        SectionHeader(text = titulo, level = HeadingLevel.H1, modifier = Modifier.testTag(EmBreveTags.TITULO))
        Text(stringResource(R.string.em_breve_texto), style = MonitorType.body, color = colors.body, modifier = Modifier.testTag(EmBreveTags.TEXTO))
    }
}
