package dev.monitorcidadao.feature.entenda.leitura

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Leitura
import dev.monitorcidadao.domain.repository.EntendaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Página de leitura do "Para saber mais" (`Route.Leitura(id)`): cache de 7 dias primeiro e revalida na rede; erro sem
 * cache com "Tentar de novo"; com cache e falha, "Mostrando dados salvos". Links das fontes abrem no navegador do
 * sistema ([Efeito.AbrirNoNavegador]).
 */
class LeituraViewModel(
    val id: String,
    private val repositorio: EntendaRepository,
    private val router: Router,
) : ViewModel() {

    data class State(
        val leitura: Leitura? = null,
        val carregando: Boolean = true,
        val erro: AppError? = null,
        val mostrandoDadosSalvos: Boolean = false,
    )

    sealed interface Action {
        data object Apareceu : Action
        data object TocouVoltar : Action
        data object TocouTentarDeNovo : Action
        data class TocouFonte(val url: String) : Action
    }

    sealed interface Efeito {
        data class AbrirNoNavegador(val url: String) : Efeito
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    private var iniciado = false
    private var cargaJob: Job? = null

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> if (!iniciado) {
                iniciado = true
                carregar()
            }
            Action.TocouVoltar -> router.pop()
            Action.TocouTentarDeNovo -> if (_state.value.erro != null) carregar()
            is Action.TocouFonte -> _efeitos.trySend(Efeito.AbrirNoNavegador(action.url))
        }
    }

    private fun carregar() {
        cargaJob?.cancel()
        cargaJob = viewModelScope.launch {
            val salva = try {
                repositorio.leituraSalva(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            _state.update {
                it.copy(leitura = salva ?: it.leitura, carregando = salva == null && it.leitura == null, erro = null, mostrandoDadosSalvos = false)
            }
            val erro = try {
                val nova = repositorio.revalidarLeitura(id)
                _state.update { it.copy(leitura = nova, carregando = false) }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppException) {
                e.erro
            } catch (_: Exception) {
                AppError.Desconhecido
            }
            if (erro != null) {
                _state.update {
                    if (it.leitura != null) it.copy(mostrandoDadosSalvos = true) else it.copy(carregando = false, erro = erro)
                }
            }
        }
    }
}
