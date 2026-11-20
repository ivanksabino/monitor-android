package dev.monitorcidadao.feature.perfil

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.a11y.decorative

/**
 * Status bar do Perfil (B7, edge-to-edge como o iOS): com a capa visível os ícones contrastam com o
 * `accent` (claros no tema claro, escuros no escuro, cuja capa é clara); com a capa fora da tela, a
 * [FaixaDaStatusBar] (fundo `canvas`) aparece e os ícones seguem o tema.
 */
internal fun iconesClarosNaStatusBar(capaFora: Boolean, temaEscuro: Boolean): Boolean =
    if (capaFora) temaEscuro else !temaEscuro

/** A capa (primeiro item da lista) já saiu da tela por baixo da status bar. */
internal fun LazyListState.capaSaiuDaTela(): Boolean =
    firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0

/** Ajusta a cor dos ícones da status bar enquanto o Perfil está na tela e devolve o valor anterior ao sair. */
@Composable
internal fun IconesDaStatusBar(claros: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, claros) {
        val window = view.context.activity()?.window
        val controle = window?.let { WindowCompat.getInsetsController(it, view) }
        val antes = controle?.isAppearanceLightStatusBars
        // "Light status bar" do Android = ícones ESCUROS.
        controle?.isAppearanceLightStatusBars = !claros
        onDispose { if (antes != null) controle.isAppearanceLightStatusBars = antes }
    }
}

/** Faixa com fundo atrás da status bar quando o conteúdo rola por baixo dela (decorativa). */
@Composable
internal fun FaixaDaStatusBar() {
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Monitor.colors.canvas)
            .testTag(PerfilTags.FAIXA_STATUS_BAR)
            .decorative(),
    )
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
