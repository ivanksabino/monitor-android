package dev.monitorcidadao.feature.entenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.SeletorDeAba
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.ConteudoDaEsfera
import dev.monitorcidadao.domain.ConteudoEntenda
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.EsferaDaSessao
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.EntendaRepository
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Aba Entenda (tela 04). Fluxo em mão única: a View manda [Action] por [send] e desenha [state].
 *
 * - Conteúdo editorial de `GET /v1/entenda`: cache (7 dias) primeiro e revalida na rede ao abrir; sem cache,
 *   esqueleto e erro com "Tentar de novo"; com cache e falha, o aviso "Mostrando dados salvos".
 * - Esfera: guardada na sessão ([EsferaDaSessao], nunca no disco), escrita pelo segmentado e pelo deep link
 *   `entenda/{esfera}`; trocar para a esfera já selecionada não faz nada (contrato de abas, a11y §5).
 * - Linha de contexto do estadual: UF do Explorar (`explorar_uf`), relida a cada vez que a aba aparece; sem UF,
 *   "Seu estado".
 * - Link do card troca para a aba Explorar sem empilhar ([SeletorDeAba]); "Para saber mais" empilha a leitura.
 */
class EntendaViewModel(
    private val repositorio: EntendaRepository,
    private val preferenciaDeUf: PreferenciaDeUF,
    private val sessao: EsferaDaSessao,
    private val router: Router,
    private val abas: SeletorDeAba,
    private val analytics: AnalyticsSink,
) : ViewModel() {

    data class State(
        val esfera: Esfera = Esfera.Federal,
        val conteudo: ConteudoEntenda? = null,
        /** Primeira carga sem cache: esqueleto "Carregando o Entenda". */
        val carregando: Boolean = true,
        /** Falha sem cache: "Não foi possível carregar o Entenda." + "Tentar de novo". */
        val erro: AppError? = null,
        /** Cache na tela enquanto a rede confirma (sem aviso). */
        val revalidando: Boolean = false,
        /** Cache na tela e a rede falhou: aviso "Mostrando dados salvos". */
        val mostrandoDadosSalvos: Boolean = false,
        /** UF escolhida no Explorar (`null` = nunca escolhida: "Seu estado"). */
        val uf: UF? = null,
    ) {
        /** Conteúdo da esfera selecionada (`null` se o servidor não mandou essa esfera). */
        val daEsfera: ConteudoDaEsfera? get() = conteudo?.esfera(esfera)
    }

    sealed interface Action {
        data object Apareceu : Action
        data class TocouEsfera(val esfera: Esfera) : Action

        /** Link do card (ex.: "Ver a bancada do seu estado"). */
        data class TocouLink(val destino: DestinoEntenda) : Action
        data class TocouLeitura(val id: String) : Action
        data object TocouTentarDeNovo : Action
    }

    private val _state = MutableStateFlow(State(esfera = sessao.atual.value))
    val state: StateFlow<State> = _state.asStateFlow()

    private var iniciado = false
    private var cargaJob: Job? = null

    init {
        // Deep link `entenda/{esfera}` com a aba já aberta: a sessão muda e a tela acompanha.
        viewModelScope.launch { sessao.atual.collect { e -> _state.update { it.copy(esfera = e) } } }
    }

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> aparecer()
            is Action.TocouEsfera -> trocarEsfera(action.esfera)
            is Action.TocouLink -> when (action.destino) {
                DestinoEntenda.Explorar -> {
                    analytics.track(AnalyticsEvent.EntendaFoiExplorar)
                    abas.select(Tab.Explorar)
                }
            }
            is Action.TocouLeitura -> {
                analytics.track(AnalyticsEvent.EntendaLeitura(action.id))
                router.push(Route.Leitura(action.id))
            }
            Action.TocouTentarDeNovo -> if (_state.value.erro != null) carregar()
        }
    }

    /**
     * A aba pode reaparecer (voltar de uma leitura, trocar de aba): carrega uma vez só, mas relê a UF, que pode ter
     * mudado no Explorar.
     */
    private fun aparecer() {
        viewModelScope.launch {
            val uf = try {
                preferenciaDeUf.ufSalva()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // preferência ilegível: "Seu estado"
            }
            _state.update { it.copy(uf = uf) }
        }
        if (iniciado) return
        iniciado = true
        carregar()
    }

    /** Contrato de abas: tocar na esfera já selecionada não muda nada nem registra evento. */
    private fun trocarEsfera(esfera: Esfera) {
        if (_state.value.esfera == esfera) return
        sessao.escolher(esfera)
        _state.update { it.copy(esfera = esfera) }
        analytics.track(AnalyticsEvent.EntendaEsfera(esfera.valorApi))
    }

    private fun carregar() {
        cargaJob?.cancel()
        cargaJob = viewModelScope.launch {
            val salvo = try {
                repositorio.entendaSalvo()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            _state.update {
                it.copy(
                    conteudo = salvo ?: it.conteudo,
                    carregando = salvo == null && it.conteudo == null,
                    erro = null,
                    revalidando = salvo != null || it.conteudo != null,
                    mostrandoDadosSalvos = false,
                )
            }
            val erro = try {
                val novo = repositorio.revalidarEntenda()
                _state.update { it.copy(conteudo = novo, carregando = false, revalidando = false) }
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
                    if (it.conteudo != null) {
                        it.copy(revalidando = false, mostrandoDadosSalvos = true)
                    } else {
                        it.copy(carregando = false, revalidando = false, erro = erro)
                    }
                }
            }
        }
    }
}
