package dev.monitorcidadao.core.routing

/**
 * Troca de aba pedida de dentro de uma tela (o `navigation.select(.entenda)` do iOS), sem empilhar nada na pilha
 * da aba atual. O app implementa (a navegação das abas mora lá); a tela recebe pela factory.
 */
fun interface SeletorDeAba {
    fun select(tab: Tab)
}
