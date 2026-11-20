package dev.monitorcidadao.feature.ajustes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.monitorcidadao.core.designsystem.component.PlaceholderScreen
import dev.monitorcidadao.core.routing.Router

/** O que a feature Ajustes precisa que o app monte (arquitetura §4). Mesmos nomes do iOS (D-14). */
interface VoceFactory {
    /** Raiz da aba Você. */
    @Composable
    fun makeVoce(router: Router)
}

/** Aba Você (ajustes e preferências). Placeholder desta entrega: título (h1) + "Em construção". */
@Composable
fun VoceScreen(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.ajustes_titulo),
        message = stringResource(R.string.ajustes_em_construcao),
        titleTag = "voce_titulo",
        modifier = modifier,
    )
}
