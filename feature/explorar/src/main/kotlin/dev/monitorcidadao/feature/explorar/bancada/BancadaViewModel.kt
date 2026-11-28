package dev.monitorcidadao.feature.explorar.bancada

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Paginator
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaListada
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.UF
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tela "Bancada" ("Ver todos" do Explorar): a bancada inteira de [uf] em [casa], paginada pelo [Paginator] (cursor,
 * como os posts), com rodapé de carregando / erro + "Tentar de novo" / fim. Linha → Perfil na pilha da aba.
 */
class BancadaViewModel(
    val uf: UF,
    val casa: Casa,
    private val paginator: Paginator<PessoaListada>,
    private val router: Router,
    private val analytics: AnalyticsSink,
) : ViewModel() {

    data class State(
        val itens: List<PessoaListada> = emptyList(),
        val paginacao: StatusPagina = StatusPagina.CarregandoPrimeira,
    )

    sealed interface Action {
        data object Apareceu : Action
        data class ChegouPerto(val id: PessoaId) : Action
        data object TocouTentarDeNovo : Action
        data class TocouPessoa(val id: PessoaId) : Action
        data object TocouVoltar : Action
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var iniciado = false

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> iniciar()
            is Action.ChegouPerto -> viewModelScope.launch { paginator.loadNextIfNeeded(action.id) }
            Action.TocouTentarDeNovo -> viewModelScope.launch { paginator.retry() }
            is Action.TocouPessoa -> {
                analytics.track(AnalyticsEvent.ExplorarAbriuPerfil(ORIGEM))
                router.push(Route.Perfil(action.id))
            }
            Action.TocouVoltar -> router.pop()
        }
    }

    /** Idempotente: voltar do Perfil não recarrega a lista. */
    private fun iniciar() {
        if (iniciado) return
        iniciado = true
        viewModelScope.launch {
            paginator.state.collect { p -> _state.update { it.copy(itens = p.itens, paginacao = p.status) } }
        }
        viewModelScope.launch { paginator.loadFirst() }
    }

    companion object {
        /** `explorar_abriu_perfil(origem: lista_completa)`. */
        const val ORIGEM = "lista_completa"
    }
}
