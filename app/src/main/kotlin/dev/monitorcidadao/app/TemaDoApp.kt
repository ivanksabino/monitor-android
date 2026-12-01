package dev.monitorcidadao.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.monitorcidadao.domain.repository.PreferenciasRepository

/**
 * Tema da raiz (05-voce.md, D-37): o escolhido na aba Você vence o do aparelho; "Automático" segue o aparelho. Troca na
 * hora (a raiz observa as preferências) e volta ao aparelho depois de "Apagar dados deste aparelho".
 */
@Composable
internal fun rememberTemaEscuro(preferencias: PreferenciasRepository, aparelhoEscuro: Boolean = isSystemInDarkTheme()): Boolean {
    val salvas by preferencias.preferencias.collectAsState()
    return salvas.tema.escuro(aparelhoEscuro)
}
