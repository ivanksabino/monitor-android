package dev.monitorcidadao.core.routing

import androidx.navigation3.runtime.NavKey
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.TemaId
import kotlinx.serialization.Serializable

/**
 * Seção (chip) do Perfil com que a tela abre. Fica no Routing porque a rota e o deep link a carregam e o
 * Routing não importa a feature (mesmo tipo e mesmos casos do iOS). [chave]: segmento do deep link.
 */
@Serializable
enum class PerfilSecao(val chave: String) {
    Posts("posts"),
    Sobre("sobre"),
    Atuacao("atuacao"),
    Dinheiro("dinheiro"),
    Votos("votos"),
    Imprensa("imprensa"),
    ;

    companion object {
        /** Seção desconhecida abre o Perfil em Posts (02-dinheiro.md § Navegação). */
        fun de(chave: String): PerfilSecao = entries.firstOrNull { it.chave == chave.lowercase() } ?: Posts
    }
}

/** Destinos empilháveis. Navegação entre features é sempre por `Route` (feature não importa feature). */
@Serializable
sealed interface Route : NavKey {
    // Raízes das abas
    @Serializable data object Inicio : Route
    @Serializable data object Explorar : Route
    @Serializable data object Entenda : Route
    @Serializable data object Participe : Route
    @Serializable data object Voce : Route

    // Destinos
    /**
     * Perfil aberto na seção [secao] (deep link `monitorcidadao://perfil/{id}/dinheiro`). O dedupe do push
     * (D-10) compara a rota inteira, seção inclusive.
     */
    @Serializable data class Perfil(val id: PessoaId, val secao: PerfilSecao = PerfilSecao.Posts) : Route
    @Serializable data class Post(val id: PostId) : Route
    @Serializable data class Tema(val id: TemaId) : Route
    @Serializable data object Veiculos : Route

    /**
     * Lista completa da bancada federal de [uf] (sigla em maiúsculas) em [casa] ("Ver todos" do Explorar, deep link
     * `monitorcidadao://explorar/bancada/{uf}/{casa}`). Mesmos parâmetros do `.bancada(uf:casa:)` do iOS.
     */
    @Serializable data class Bancada(val uf: String, val casa: Casa) : Route

    /** Tela "Em breve" com o [titulo] já localizado (temas e listas do Explorar, F1.5). */
    @Serializable data class EmBreve(val titulo: String) : Route

    /**
     * Página de leitura do "Para saber mais" do Entenda (`GET /v1/entenda/leituras/{id}`), deep link
     * `monitorcidadao://entenda/leitura/{id}` (04-entenda.md § Navegação).
     */
    @Serializable data class Leitura(val id: String) : Route
}

/** Conteúdo apresentado por cima da pilha (sheet/diálogo). Devolve o foco ao gatilho ao fechar (a11y §4). */
sealed interface Sheet {
    data class Compartilhar(val post: PostId) : Sheet
    data class CompartilharPerfil(val pessoa: PessoaId) : Sheet
    data class Alertas(val pessoa: PessoaId) : Sheet
    data object Filtro : Sheet
}

/** Abas da barra inferior, cada uma com seu `Router`. [testID]: identificador estável (`tab_<nome>`), mesmo nome do iOS. */
enum class Tab(val root: Route, val testID: String) {
    Inicio(Route.Inicio, "tab_inicio"),
    Explorar(Route.Explorar, "tab_explorar"),
    Entenda(Route.Entenda, "tab_entenda"),
    Participe(Route.Participe, "tab_participe"),
    Voce(Route.Voce, "tab_voce"),
}
