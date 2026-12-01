package dev.monitorcidadao.feature.explorar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.analytics.OrigemPerfilExplorar
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.SeletorDeAba
import dev.monitorcidadao.core.routing.Tab
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaComPresenca
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.BancadaRepository
import dev.monitorcidadao.domain.repository.BuscaRepository
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Aba Explorar (tela 03). Fluxo em mão única: a View manda [Action] por [send] e desenha [state].
 *
 * - "Sua bancada em Brasília": primeira página da bancada da UF salva (padrão [UF.PADRAO]) na casa escolhida, cache
 *   primeiro e revalida na rede; sem cache, esqueleto e erro com "Tentar de novo"; com cache e falha, o aviso
 *   "Mostrando dados salvos". A casa fica só na sessão (volta para Câmara ao reabrir).
 * - Mudar estado: sheet das 27 UFs; a escolha é salva, a bancada recarrega e [Efeito.MostrandoBancadaDe] pede o
 *   anúncio "Mostrando a bancada de Pernambuco" (a View anuncia depois de devolver o foco ao botão).
 * - Busca: debounce de [debounceMs], mínimo de [MINIMO_TERMO] caracteres; um [Efeito.ResultadosDaBusca] por busca
 *   que chega (anúncio único, nunca a cada tecla). O termo nunca vai para analytics.
 * - Entenda troca de aba sem empilhar ([SeletorDeAba]); temas e listas abrem "Em breve".
 */
class ExplorarViewModel(
    private val bancadas: BancadaRepository,
    private val busca: BuscaRepository,
    private val preferenciaDeUf: PreferenciaDeUF,
    private val router: Router,
    private val abas: SeletorDeAba,
    private val analytics: AnalyticsSink,
    private val debounceMs: Long = DEBOUNCE_MS,
) : ViewModel() {

    /** Estado da busca. [Inativa] = campo vazio ou com menos de [MINIMO_TERMO] caracteres: a tela normal. */
    sealed interface Busca {
        data object Inativa : Busca
        data object Buscando : Busca

        /** [termo]: o que foi buscado (para "Ninguém encontrado para “fulano”"). */
        data class Resultados(val termo: String, val itens: List<PessoaComPresenca>) : Busca
        data class Erro(val erro: AppError) : Busca
    }

    data class State(
        /** `null` até ler a preferência (a linha "Seu estado" só aparece com a UF certa). */
        val uf: UF? = null,
        val casa: Casa = Casa.Camara,
        val bancada: Bancada? = null,
        /** Primeira carga sem cache: esqueleto "Carregando a bancada". */
        val carregando: Boolean = true,
        /** Falha sem cache: "Não foi possível carregar a bancada." + "Tentar de novo" no lugar do card. */
        val erro: AppError? = null,
        /** Cache na tela enquanto a rede confirma (sem anúncio). */
        val revalidando: Boolean = false,
        /** Cache na tela e a rede falhou: aviso "Mostrando dados salvos". */
        val mostrandoDadosSalvos: Boolean = false,
        /** Texto do campo, como digitado. */
        val termo: String = "",
        val busca: Busca = Busca.Inativa,
        /** Sheet "Seu estado" aberta. */
        val escolhendoUf: Boolean = false,
    ) {
        /** As até 3 primeiras pessoas do card (ordem do servidor: alfabética). */
        val pessoasDoCard: List<PessoaComPresenca> get() = bancada?.pessoas?.take(PESSOAS_NO_CARD).orEmpty()
    }

    sealed interface Action {
        data object Apareceu : Action
        data class TocouCasa(val casa: Casa) : Action
        data object TocouMudarUf : Action
        data class EscolheuUf(val uf: UF) : Action

        /** Fechar, gesto ou toque fora da sheet sem escolher. */
        data object FechouSeletorUf : Action
        /** [origem]: `Bancada` (card) ou `Busca` (resultado). */
        data class TocouPessoa(val id: PessoaId, val origem: OrigemPerfilExplorar) : Action
        data object TocouVerTodos : Action
        data object TocouEntenda : Action

        /** Tema e lista recebem o título já localizado (vai na rota "Em breve"). */
        data class TocouTema(val titulo: String) : Action
        data class TocouLista(val titulo: String) : Action

        /** "Tentar de novo" do erro da bancada. */
        data object TocouTentarDeNovo : Action
        data class Digitou(val texto: String) : Action

        /** "Buscar" do teclado: busca já, sem esperar o debounce. */
        data object EnviouBusca : Action
        data object LimpouBusca : Action
        data object TocouTentarDeNovoBusca : Action
    }

    /** Efeitos únicos (não são estado): a View traduz para texto localizado e anuncia (a11y §10). */
    sealed interface Efeito {
        data class MostrandoBancadaDe(val uf: UF) : Efeito

        /** Uma busca chegou: "3 resultados" / "Nenhum resultado". */
        data class ResultadosDaBusca(val quantidade: Int) : Efeito
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    private var iniciado = false
    private var bancadaJob: Job? = null
    private var buscaJob: Job? = null

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> iniciar()
            is Action.TocouCasa -> trocarCasa(action.casa)
            Action.TocouMudarUf -> _state.update { it.copy(escolhendoUf = true) }
            is Action.EscolheuUf -> escolherUf(action.uf)
            Action.FechouSeletorUf -> _state.update { it.copy(escolhendoUf = false) }
            is Action.TocouPessoa -> {
                analytics.track(AnalyticsEvent.ExplorarAbriuPerfil(action.origem))
                router.push(Route.Perfil(action.id))
            }
            Action.TocouVerTodos -> _state.value.uf?.let { router.push(Route.Bancada(it.sigla, _state.value.casa)) }
            Action.TocouEntenda -> abas.select(Tab.Entenda)
            is Action.TocouTema -> router.push(Route.EmBreve(action.titulo))
            is Action.TocouLista -> router.push(Route.EmBreve(action.titulo))
            Action.TocouTentarDeNovo -> if (_state.value.erro != null) carregarBancada()
            is Action.Digitou -> mudarTermo(action.texto)
            Action.EnviouBusca -> buscarJa()
            Action.LimpouBusca -> limparBusca()
            Action.TocouTentarDeNovoBusca -> if (_state.value.busca is Busca.Erro) buscarJa()
        }
    }

    /**
     * Idempotente: a aba pode reaparecer (voltar de um push, trocar de aba) sem recarregar. Ao reaparecer, relê a UF
     * salva: se mudou fora daqui ("Apagar dados deste aparelho" da aba Você volta ao padrão), a bancada recarrega,
     * sem anúncio nem evento (não foi uma escolha nesta tela).
     */
    private fun iniciar() {
        if (iniciado) {
            reler()
            return
        }
        iniciado = true
        viewModelScope.launch {
            val uf = lerUfSalva()
            _state.update { it.copy(uf = uf) }
            carregarBancada()
        }
    }

    private fun reler() {
        viewModelScope.launch {
            val uf = lerUfSalva()
            if (uf == _state.value.uf) return@launch
            _state.update { it.copy(uf = uf) }
            carregarBancada()
        }
    }

    private suspend fun lerUfSalva(): UF = try {
        preferenciaDeUf.ufSalva() ?: UF.PADRAO
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        UF.PADRAO // preferência ilegível: a tela abre no padrão
    }

    /** Contrato de abas (a11y §5): tocar na casa já selecionada não recarrega nem registra evento. */
    private fun trocarCasa(casa: Casa) {
        if (_state.value.casa == casa) return
        _state.update { it.copy(casa = casa) }
        analytics.track(AnalyticsEvent.ExplorarCasa(casa.valorApi))
        carregarBancada()
    }

    private fun escolherUf(uf: UF) {
        val anterior = _state.value.uf
        _state.update { it.copy(escolhendoUf = false, uf = uf) }
        // Escolher a UF que já estava: só fecha (nada recarrega nem é anunciado).
        if (uf == anterior) return
        analytics.track(AnalyticsEvent.ExplorarMudouUf(uf.sigla))
        viewModelScope.launch {
            try {
                preferenciaDeUf.salvar(uf)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Não salvou: vale para esta sessão.
            }
        }
        carregarBancada()
        _efeitos.trySend(Efeito.MostrandoBancadaDe(uf))
    }

    /** Cache primeiro, revalida na rede. Trocar UF ou casa no meio cancela a carga anterior. */
    private fun carregarBancada() {
        val uf = _state.value.uf ?: return
        val casa = _state.value.casa
        bancadaJob?.cancel()
        bancadaJob = viewModelScope.launch {
            val salva = bancadas.bancadaSalva(uf, casa)
            _state.update {
                it.copy(bancada = salva, carregando = salva == null, erro = null, revalidando = salva != null, mostrandoDadosSalvos = false)
            }
            val erro = try {
                val nova = bancadas.revalidarBancada(uf, casa)
                _state.update { it.copy(bancada = nova, carregando = false, revalidando = false) }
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
                    if (it.bancada != null) {
                        it.copy(revalidando = false, mostrandoDadosSalvos = true)
                    } else {
                        it.copy(carregando = false, revalidando = false, erro = erro)
                    }
                }
            }
        }
    }

    private fun mudarTermo(texto: String) {
        if (texto == _state.value.termo) return
        _state.update { it.copy(termo = texto) }
        buscaJob?.cancel()
        val termo = texto.trim()
        if (termo.length < MINIMO_TERMO) {
            _state.update { it.copy(busca = Busca.Inativa) }
            return
        }
        buscaJob = viewModelScope.launch {
            delay(debounceMs)
            buscar(termo)
        }
    }

    private fun buscarJa() {
        val termo = _state.value.termo.trim()
        if (termo.length < MINIMO_TERMO) return
        buscaJob?.cancel()
        buscaJob = viewModelScope.launch { buscar(termo) }
    }

    private suspend fun buscar(termo: String) {
        _state.update { it.copy(busca = Busca.Buscando) }
        val resultado = try {
            Busca.Resultados(termo, busca.buscar(termo))
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppException) {
            Busca.Erro(e.erro)
        } catch (_: Exception) {
            Busca.Erro(AppError.Desconhecido)
        }
        _state.update { it.copy(busca = resultado) }
        if (resultado is Busca.Resultados) {
            // Só o tamanho do termo e quantos vieram: o termo é dado sensível.
            analytics.track(AnalyticsEvent.ExplorarBusca(termo.length, resultado.itens.size))
            _efeitos.send(Efeito.ResultadosDaBusca(resultado.itens.size))
        }
    }

    private fun limparBusca() {
        buscaJob?.cancel()
        _state.update { it.copy(termo = "", busca = Busca.Inativa) }
    }

    companion object {
        const val DEBOUNCE_MS = 300L
        const val MINIMO_TERMO = 2
        const val PESSOAS_NO_CARD = 3
    }
}
