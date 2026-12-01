package dev.monitorcidadao.feature.participe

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorRadius
import dev.monitorcidadao.core.designsystem.MonitorSize
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.a11y.decorative
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.designsystem.icon.MonitorIcons
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Action
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Destino
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Efeito

/** O que a feature Participe precisa que o app monte (arquitetura §4). */
interface ParticipeFactory {
    @Composable
    fun makeParticipe(router: Router)
}

/** Identificadores do Participe (06-participe.md § Identificadores). */
object ParticipeTags {
    const val TITULO = "participe_titulo"
    const val CONTEUDO = "participe_conteudo"
    const val EM_BREVE = "participe_em_breve"

    fun link(destino: Destino) = when (destino) {
        Destino.CamaraEnquete -> "participe_link_camara"
        Destino.SenadoECidadania -> "participe_link_senado"
    }
}

/** Liga o [ParticipeViewModel] à tela; os links abrem no navegador do sistema (`Intent.ACTION_VIEW`). */
@Composable
fun ParticipeRoute(viewModel: ParticipeViewModel) {
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.efeitos.collect { efeito ->
            when (efeito) {
                is Efeito.AbrirNoNavegador -> runCatching { uriHandler.openUri(efeito.url) }
            }
        }
    }
    ParticipeScreen(viewModel::send)
}

/**
 * Tela estática, rolagem única: cabeçalho (h1 + subtítulo), card "Em breve" (h2 "Consultas sobre os projetos", um
 * elemento por parágrafo; o chip é decorativo porque o título já diz) e "Mais jeitos de agir" (h2) com os dois canais
 * oficiais, cada um UM botão com o texto visível primeiro e "Abre fora do app" no fim (D-33).
 */
@Composable
fun ParticipeScreen(send: (Action) -> Unit, modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    val titulo = stringResource(R.string.participe_titulo)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .semantics { paneTitle = titulo }
            .testTag(ParticipeTags.CONTEUDO)
            .verticalScroll(rememberScrollState())
            .padding(bottom = MonitorSpacing.xl),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = MonitorSpacing.lg)
                .padding(top = MonitorSpacing.lg, bottom = MonitorSpacing.lg),
        ) {
            SectionHeader(text = titulo, level = HeadingLevel.H1, modifier = Modifier.testTag(ParticipeTags.TITULO))
            Text(
                stringResource(R.string.participe_subtitulo),
                style = MonitorType.body,
                color = colors.body,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(MonitorSize.cardBorder).background(colors.border).decorative())

        CartaoEmBreve(Modifier.padding(horizontal = MonitorSpacing.md).padding(top = MonitorSpacing.md))

        SectionHeader(
            text = stringResource(R.string.participe_mais_jeitos),
            level = HeadingLevel.Overline,
            modifier = Modifier.padding(horizontal = MonitorSpacing.lg).padding(top = MonitorSpacing.xl, bottom = MonitorSpacing.sm),
        )
        Cartao(Modifier.padding(horizontal = MonitorSpacing.md)) {
            Destino.entries.forEachIndexed { i, destino ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(MonitorSize.cardBorder).background(colors.border).decorative())
                LinhaLink(destino) { send(Action.TocouLink(destino)) }
            }
        }
    }
}

/** Card da prancha: `bg/surface`, raio 16, borda. Não é botão. */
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

private val ChipEmBreve = MonitorType.overline.copy(fontSize = 11.sp, letterSpacing = 0.1.em)

@Composable
private fun CartaoEmBreve(modifier: Modifier = Modifier) {
    val colors = Monitor.colors
    Cartao(modifier) {
        Column(Modifier.padding(MonitorSpacing.lg)) {
            Text(
                stringResource(R.string.participe_em_breve_chip).uppercase(),
                style = ChipEmBreve,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(MonitorRadius.md))
                    .background(colors.canvas)
                    .padding(horizontal = 10.dp, vertical = MonitorSpacing.xs)
                    .decorative(),
            )
            SectionHeader(
                text = stringResource(R.string.participe_em_breve_titulo),
                level = HeadingLevel.H3,
                modifier = Modifier.padding(top = MonitorSpacing.sm).testTag(ParticipeTags.EM_BREVE),
            )
            Text(
                stringResource(R.string.participe_em_breve_texto),
                style = MonitorType.body,
                color = colors.body,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                stringResource(R.string.participe_em_breve_nota),
                style = MonitorType.caption,
                color = colors.muted,
                modifier = Modifier.padding(top = MonitorSpacing.md),
            )
        }
    }
}

private val TituloDoLink = MonitorType.label.copy(fontWeight = FontWeight.SemiBold)

@Composable
private fun LinhaLink(destino: Destino, onClick: () -> Unit) {
    val colors = Monitor.colors
    val (t, s) = when (destino) {
        Destino.CamaraEnquete -> R.string.participe_camara_titulo to R.string.participe_camara_sub
        Destino.SenadoECidadania -> R.string.participe_senado_titulo to R.string.participe_senado_sub
    }
    val titulo = stringResource(t)
    val sub = stringResource(s)
    val falado = stringResource(R.string.participe_link_falado, titulo, sub)
    Row(
        modifier = Modifier
            .testTag(ParticipeTags.link(destino))
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            // Papel de link: Role.Button + o aviso no nome, como no Entenda (a11y §7, D-33).
            .clearAndSetSemantics {
                contentDescription = falado
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = MonitorSpacing.lg, vertical = MonitorSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = TituloDoLink, color = colors.ink)
            Text(sub, style = MonitorType.caption, color = colors.muted)
        }
        Icon(MonitorIcons.AbrirFora, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
    }
}
