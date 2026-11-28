package dev.monitorcidadao.feature.explorar

import androidx.compose.runtime.Composable
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.UF

/**
 * O que a feature Explorar precisa que o app monte (arquitetura §4). Só o `AppFactory` implementa: ele conhece os
 * repositórios concretos e a navegação das abas (o card do Entenda troca de aba). Preview e teste usam uma falsa.
 */
interface ExplorarFactory {
    /** Raiz da aba Explorar. */
    @Composable
    fun makeExplorar(router: Router)

    /** Lista completa da bancada (`Route.Bancada`, "Ver todos" e deep link `explorar/bancada/{uf}/{casa}`). */
    @Composable
    fun makeBancada(uf: UF, casa: Casa, router: Router)

    /** "Em breve" de temas e listas (`Route.EmBreve`). */
    @Composable
    fun makeEmBreve(titulo: String, router: Router)
}
