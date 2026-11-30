package dev.monitorcidadao.feature.entenda

import androidx.compose.runtime.Composable
import dev.monitorcidadao.core.routing.Router

/**
 * O que a feature Entenda precisa que o app monte (arquitetura §4). Só o `AppFactory` implementa: ele conhece o
 * repositório concreto, a sessão e a navegação das abas (o link do card troca para o Explorar).
 */
interface EntendaFactory {
    /** Raiz da aba Entenda. */
    @Composable
    fun makeEntenda(router: Router)

    /** Página de leitura do "Para saber mais" (`Route.Leitura`, deep link `entenda/leitura/{id}`). */
    @Composable
    fun makeLeitura(id: String, router: Router)
}
