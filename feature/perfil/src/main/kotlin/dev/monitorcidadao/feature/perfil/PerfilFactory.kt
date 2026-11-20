package dev.monitorcidadao.feature.perfil

import androidx.compose.runtime.Composable
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel

/**
 * O que a feature Perfil precisa que o app monte (arquitetura §4). Só o `AppFactory` implementa:
 * ele conhece os repositórios e use cases concretos. Preview e teste usam uma factory falsa.
 */
interface PerfilFactory {
    /** Perfil aberto na seção [secao] (Posts no push normal; Dinheiro pelo deep link `…/dinheiro`). */
    @Composable
    fun makePerfil(id: PessoaId, router: Router, secao: PerfilSecao)

    /**
     * ViewModel filho da seção Dinheiro (o Perfil cria na primeira abertura do chip e o mantém enquanto existir).
     * Não é composable: quem guarda a instância é o `PerfilViewModel`.
     */
    fun makeDinheiro(id: PessoaId): DinheiroViewModel

    /** Placeholder do detalhe do post (destino de "Ver explicação"). */
    @Composable
    fun makePost(id: PostId, router: Router)

    /** Sheet "Alertas — em breve". [fechar] anima a saída da sheet e avisa o [router]. */
    @Composable
    fun makeAlertas(id: PessoaId, router: Router, fechar: () -> Unit)

    /** Sheet "Compartilhar perfil". [fechar] anima a saída da sheet e avisa o [router]. */
    @Composable
    fun makeCompartilharPerfil(id: PessoaId, router: Router, fechar: () -> Unit)
}
