package dev.monitorcidadao.feature.perfil.dinheiro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import dev.monitorcidadao.core.designsystem.a11y.LocalA11yAnnouncer
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Action
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel.Efeito

/**
 * Liga o [DinheiroViewModel] à tela: dispara `Apareceu` quando o filho nasce (chip aberto ou deep link) e executa
 * os efeitos: navegador do sistema (`Intent.ACTION_VIEW` pelo `UriHandler`), anúncios pelo `A11yAnnouncer`
 * (a11y §10) e o pedido de foco no h2 quando o erro se resolve. Devolve o contador desse pedido de foco.
 */
@Composable
internal fun rememberEfeitosDoDinheiro(viewModel: DinheiroViewModel): Int {
    val announcer = LocalA11yAnnouncer.current
    val uriHandler = LocalUriHandler.current
    val textos = rememberDinheiroTextos()
    var focarTitulo by remember(viewModel) { mutableIntStateOf(0) }
    LaunchedEffect(viewModel) { viewModel.send(Action.Apareceu) }
    LaunchedEffect(viewModel) {
        viewModel.efeitos.collect { efeito ->
            when (efeito) {
                // Sem navegador instalado não há o que abrir: o toque não faz nada (não derruba a tela).
                is Efeito.AbrirNoNavegador -> runCatching { uriHandler.openUri(efeito.url) }
                Efeito.FalhouAoCarregar -> announcer.announce(textos.mensagemErro)
                // O foco fica na barra, que já fala mês, valor e selecionado: anuncia só o resto do detalhe.
                is Efeito.TrocouMes -> textos.restoDoDetalhe(efeito.mes)?.let(announcer::announce)
                Efeito.SaiuDoErro -> focarTitulo++
            }
        }
    }
    return focarTitulo
}
