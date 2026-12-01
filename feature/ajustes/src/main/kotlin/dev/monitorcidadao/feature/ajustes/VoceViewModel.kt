package dev.monitorcidadao.feature.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.SeletorDeAba
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.domain.repository.DadosDoAparelho
import dev.monitorcidadao.domain.repository.PreferenciasRepository
import dev.monitorcidadao.domain.repository.SeguindoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Versão e build reais do app (`versionName`, `versionCode`), do rodapé "Versão 1.0 (42)". */
data class VersaoDoApp(val nome: String, val build: Long)

/**
 * Aba Você (05-voce.md, D-36/D-37): as escolhas DESTE aparelho, sem conta.
 *
 * - Interruptores (avisos e modo dados): o estado muda na hora e salva em seguida; se o disco falhar, volta ao que
 *   está salvo. Sem anúncio (o leitor já fala o novo estado do interruptor).
 * - Tema: seletor numa sheet; escolher salva e fecha (o app inteiro troca pela [PreferenciasRepository]).
 * - "N pessoas que você segue": lista local de seguidos (mesma do Início). Some enquanto não houver dado: carregando,
 *   ou a importação de `GET /v1/seguindo` falhou sem nada no aparelho.
 * - Apagar dados: diálogo de confirmação; depois [Efeito.DadosApagados] (a View anuncia).
 * - Sobre: empilha a página de leitura do Entenda na pilha desta aba.
 */
class VoceViewModel(
    private val preferencias: PreferenciasRepository,
    private val dados: DadosDoAparelho,
    private val seguindo: SeguindoRepository,
    private val router: Router,
    private val abas: SeletorDeAba,
    private val analytics: AnalyticsSink,
    versao: VersaoDoApp,
) : ViewModel() {

    data class State(
        val preferencias: PreferenciasDoAparelho = PreferenciasDoAparelho(),
        /** Quantas pessoas você segue. `null` = sem dado (a linha não aparece). */
        val seguindo: Int? = null,
        val escolhendoTema: Boolean = false,
        val confirmandoApagar: Boolean = false,
        val apagando: Boolean = false,
        val versao: VersaoDoApp,
    )

    sealed interface Action {
        data object Apareceu : Action
        data class AlternouNotificacao(val tipo: Notificacao, val ligada: Boolean) : Action
        data class AlternouModoDados(val ligado: Boolean) : Action
        data object TocouTema : Action
        data class EscolheuTema(val tema: Tema) : Action
        data object FechouSeletorTema : Action
        data object TocouApagar : Action
        data object ConfirmouApagar : Action
        data object CancelouApagar : Action
        data class TocouLeitura(val id: String) : Action
        data object TocouSeguindo : Action
    }

    /** Efeitos únicos: a View traduz para texto e anuncia (a11y §10). */
    sealed interface Efeito {
        data object DadosApagados : Efeito
        data object FalhaAoApagar : Efeito
    }

    private val _state = MutableStateFlow(State(preferencias = preferencias.preferencias.value, versao = versao))
    val state: StateFlow<State> = _state.asStateFlow()

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    private var iniciado = false
    private var seguidos: Int? = null
    private var importou = false

    init {
        // O que está salvo manda: troca de outra tela, volta ao padrão depois de apagar.
        viewModelScope.launch {
            preferencias.preferencias.collect { salvas -> _state.update { it.copy(preferencias = salvas) } }
        }
    }

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> iniciar()
            is Action.AlternouNotificacao -> alternarNotificacao(action.tipo, action.ligada)
            is Action.AlternouModoDados -> alternarModoDados(action.ligado)
            Action.TocouTema -> _state.update { it.copy(escolhendoTema = true) }
            is Action.EscolheuTema -> escolherTema(action.tema)
            Action.FechouSeletorTema -> _state.update { it.copy(escolhendoTema = false) }
            Action.TocouApagar -> if (!_state.value.apagando) _state.update { it.copy(confirmandoApagar = true) }
            Action.ConfirmouApagar -> apagar()
            Action.CancelouApagar -> _state.update { it.copy(confirmandoApagar = false) }
            is Action.TocouLeitura -> {
                analytics.track(AnalyticsEvent.VoceLeitura(action.id))
                router.push(Route.Leitura(action.id))
            }
            Action.TocouSeguindo -> {
                analytics.track(AnalyticsEvent.VoceFoiInicio)
                abas.select(Tab.Inicio)
            }
        }
    }

    /** Idempotente: a aba reaparece (voltar da leitura, trocar de aba) sem reabrir a observação. */
    private fun iniciar() {
        if (iniciado) return
        iniciado = true
        viewModelScope.launch {
            seguindo.observarSeguidos().collect { lista ->
                seguidos = lista.size
                atualizarContagem()
            }
        }
        viewModelScope.launch {
            try {
                seguindo.importarSeNecessario()
                importou = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: AppException) {
                // Sem rede e sem nada no aparelho: a linha não aparece (a tela não mostra erro por isso).
            }
            atualizarContagem()
        }
    }

    /** Lista com alguém já basta; lista vazia só vira "0 pessoas" depois que a importação deu certo. */
    private fun atualizarContagem() {
        val n = seguidos
        _state.update { it.copy(seguindo = n?.takeIf { it > 0 || importou }) }
    }

    private fun alternarNotificacao(tipo: Notificacao, ligada: Boolean) {
        val atual = _state.value.preferencias
        if (atual.notificacao(tipo) == ligada) return
        _state.update { it.copy(preferencias = atual.copy(notificacoes = atual.notificacoes + (tipo to ligada))) }
        analytics.track(AnalyticsEvent.VoceNotificacao(tipo.chave, ligada))
        salvar { preferencias.salvarNotificacao(tipo, ligada) }
    }

    private fun alternarModoDados(ligado: Boolean) {
        val atual = _state.value.preferencias
        if (atual.modoDados == ligado) return
        _state.update { it.copy(preferencias = atual.copy(modoDados = ligado)) }
        analytics.track(AnalyticsEvent.VoceModoDados(ligado))
        salvar { preferencias.salvarModoDados(ligado) }
    }

    /** Escolher o tema que já estava só fecha (nada salvo nem registrado). */
    private fun escolherTema(tema: Tema) {
        val atual = _state.value.preferencias
        _state.update { it.copy(escolhendoTema = false) }
        if (atual.tema == tema) return
        _state.update { it.copy(preferencias = atual.copy(tema = tema)) }
        analytics.track(AnalyticsEvent.VoceTema(tema.chave))
        salvar { preferencias.salvarTema(tema) }
    }

    /** Não salvou (disco): a tela volta ao que está salvo. */
    private fun salvar(bloco: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                bloco()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(preferencias = preferencias.preferencias.value) }
            }
        }
    }

    private fun apagar() {
        if (_state.value.apagando) return
        _state.update { it.copy(confirmandoApagar = false, apagando = true) }
        viewModelScope.launch {
            val efeito = try {
                dados.apagar()
                analytics.track(AnalyticsEvent.VoceApagouDados)
                Efeito.DadosApagados
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Efeito.FalhaAoApagar
            }
            _state.update { it.copy(apagando = false, preferencias = preferencias.preferencias.value) }
            _efeitos.trySend(efeito)
        }
    }

    companion object {
        /** Páginas do "Sobre" (leituras do Entenda, `GET /v1/entenda/leituras/{id}`). */
        const val LEITURA_FONTES = "fontes-e-metodologia"
        const val LEITURA_IA = "como-usamos-ia"
    }
}
