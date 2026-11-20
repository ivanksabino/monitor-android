package dev.monitorcidadao.feature.perfil

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.PrimaryButton
import dev.monitorcidadao.core.designsystem.component.SecondaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.routing.DeepLinkParser
import dev.monitorcidadao.domain.PessoaId

/** Identificadores das sheets do Perfil: os mesmos do iOS (`AlertasView`, `CompartilharPerfilView`). */
object PerfilSheetTags {
    const val ALERTAS_TITULO = "alertas_titulo"
    const val ALERTAS_FECHAR = "alertas_fechar"
    const val COMPARTILHAR_TITULO = "compartilhar_titulo"
    const val COMPARTILHAR_FECHAR = "compartilhar_fechar"
    const val COMPARTILHAR_ENVIAR = "compartilhar_enviar"
}

/**
 * Sheet placeholder "Alertas — em breve" (D-14, D-23): "Fechar" no topo como no iOS, título como
 * cabeçalho e o corpo. A `ModalBottomSheet` do app prende o foco (a11y §11); ao fechar, o Perfil
 * devolve o foco ao botão Alertas (a11y §4).
 */
@Composable
fun AlertasSheet(@Suppress("UNUSED_PARAMETER") pessoa: PessoaId, fechar: () -> Unit) {
    SheetDoPerfil(
        titulo = stringResource(R.string.alertas_titulo),
        tagTitulo = PerfilSheetTags.ALERTAS_TITULO,
        fechar = fechar,
        tagFechar = PerfilSheetTags.ALERTAS_FECHAR,
    ) {
        Text(stringResource(R.string.alertas_descricao), style = MonitorType.body, color = Monitor.colors.body)
    }
}

/**
 * Sheet "Compartilhar perfil" (D-14): envia o link `monitorcidadao://perfil/{id}` (o mesmo do deep link)
 * pelo compartilhamento do sistema. Ao fechar, o Perfil devolve o foco ao botão Compartilhar.
 */
@Composable
fun CompartilharPerfilSheet(pessoa: PessoaId, fechar: () -> Unit) {
    val context = LocalContext.current
    val escolher = stringResource(R.string.compartilhar_titulo)
    SheetDoPerfil(
        titulo = stringResource(R.string.compartilhar_titulo),
        tagTitulo = PerfilSheetTags.COMPARTILHAR_TITULO,
        fechar = fechar,
        tagFechar = PerfilSheetTags.COMPARTILHAR_FECHAR,
    ) {
        Text(stringResource(R.string.compartilhar_descricao), style = MonitorType.body, color = Monitor.colors.body)
        PrimaryButton(
            text = stringResource(R.string.compartilhar_enviar),
            icon = MonitorIcons.Compartilhar,
            onClick = { context.compartilharLink(linkDoPerfil(pessoa), escolher) },
            modifier = Modifier.fillMaxWidth().testTag(PerfilSheetTags.COMPARTILHAR_ENVIAR),
        )
    }
}

/** Link do perfil, o mesmo que o deep link do app abre. */
fun linkDoPerfil(pessoa: PessoaId): String = "${DeepLinkParser.SCHEME}://perfil/${pessoa.valor}"

private fun Context.compartilharLink(link: String, titulo: String) {
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, link)
    }
    startActivity(Intent.createChooser(envio, titulo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Casca comum: "Fechar" no topo (à direita, como o botão da barra do iOS), h1 e conteúdo. */
@Composable
private fun SheetDoPerfil(
    titulo: String,
    tagTitulo: String,
    fechar: () -> Unit,
    tagFechar: String,
    conteudo: @Composable () -> Unit,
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
            text = stringResource(R.string.sheet_perfil_fechar),
            onClick = fechar,
            modifier = Modifier.align(Alignment.End).testTag(tagFechar),
        )
        SectionHeader(text = titulo, level = HeadingLevel.H1, modifier = Modifier.testTag(tagTitulo))
        conteudo()
    }
}
