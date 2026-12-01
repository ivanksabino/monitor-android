package dev.monitorcidadao.feature.participe

import androidx.lifecycle.ViewModel
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Aba Participe no MVP (06-participe.md, D-36): tela estática, sem API e sem estados de carregando/erro. Os dois canais
 * oficiais abrem no navegador do sistema por [Efeito.AbrirNoNavegador] (como "Ver as notas" do Dinheiro), com
 * `abriu_link_externo(destino)`.
 */
class ParticipeViewModel(private val analytics: AnalyticsSink) : ViewModel() {

    /** Canais oficiais. [chave] = `destino` do evento; [url] fica aqui, numa constante (não vem do servidor). */
    enum class Destino(val chave: String, val url: String) {
        CamaraEnquete("camara_enquete", "https://www.camara.leg.br/"),
        SenadoECidadania("senado_ecidadania", "https://www12.senado.leg.br/ecidadania"),
    }

    sealed interface Action {
        data class TocouLink(val destino: Destino) : Action
    }

    sealed interface Efeito {
        data class AbrirNoNavegador(val url: String) : Efeito
    }

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    fun send(action: Action) {
        when (action) {
            is Action.TocouLink -> {
                analytics.track(AnalyticsEvent.AbriuLinkExterno(pessoaId = null, destino = action.destino.chave))
                _efeitos.trySend(Efeito.AbrirNoNavegador(action.destino.url))
            }
        }
    }
}
