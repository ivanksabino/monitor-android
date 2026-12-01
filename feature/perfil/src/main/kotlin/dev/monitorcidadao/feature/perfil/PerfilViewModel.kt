package dev.monitorcidadao.feature.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.featureflags.FeatureFlag
import dev.monitorcidadao.core.featureflags.FeatureFlags
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.Sheet
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.Paginator
import dev.monitorcidadao.domain.Pessoa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.Post
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.StatusPagina
import dev.monitorcidadao.domain.repository.SeguindoRepository
import dev.monitorcidadao.domain.usecase.ObterPerfil
import dev.monitorcidadao.domain.usecase.PerfilCarregado
import dev.monitorcidadao.domain.usecase.ResultadoSeguir
import dev.monitorcidadao.domain.usecase.SeguirPessoa
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Perfil de uma pessoa (tela 01). Fluxo em mão única: a View manda [Action] por [send] e desenha [state].
 * Mesmas ações e mesmo `State` do `PerfilViewModel` do iOS.
 *
 * - Perfil: cache primeiro e revalida na rede ([ObterPerfil]); falha sem cache = erro de tela cheia,
 *   com cache = aviso discreto "Mostrando dados salvos".
 * - Posts: [Paginator] (cache + rede, rodapé de carregando/erro/fim).
 * - Seguir: otimista pelo banco local ([SeguirPessoa]); reversão vira [Efeito.FalhaAoSeguir] (a View anuncia).
 * - Analytics e flags chegam pela factory (D-02, catálogo do iOS); as flags são lidas na criação da tela.
 * - Seção Dinheiro (02-dinheiro.md): [DinheiroViewModel] filho, criado por [makeDinheiro] na primeira seleção do
 *   chip (ou já na criação, pelo deep link) e mantido enquanto este Perfil existir.
 */
class PerfilViewModel(
    private val id: PessoaId,
    private val obterPerfil: ObterPerfil,
    private val seguir: SeguirPessoa,
    private val seguindo: SeguindoRepository,
    private val router: Router,
    private val paginator: Paginator<Post>,
    private val analytics: AnalyticsSink,
    featureFlags: FeatureFlags,
    /** Seção com que a tela abre (`Route.Perfil.secao`; Dinheiro pelo deep link `…/dinheiro`). */
    secaoInicial: PerfilSecao = PerfilSecao.Posts,
    /** `PerfilFactory.makeDinheiro`; `null` = seção Dinheiro indisponível (chip em "Em breve"). */
    private val makeDinheiro: ((PessoaId) -> DinheiroViewModel)? = null,
    /**
     * "Modo dados" da aba Você (05-voce.md), lido na criação da tela: ligado, o Perfil abre em "Em números" (se a flag
     * `perfil_em_numeros` estiver ligada). Trocar o segmento aqui dentro não muda a preferência.
     */
    modoDados: Boolean = false,
) : ViewModel() {

    /** Segmentado "Resumo | Em números". [chave]: nome estável (analytics), o mesmo do iOS. */
    enum class Segmento(val chave: String) { Resumo("resumo"), EmNumeros("numeros") }

    /**
     * Seções do perfil (pílulas roláveis). [Posts] e [Dinheiro] (atrás da flag `mostraDinheiro`) têm conteúdo; as
     * outras mostram "Em breve". [chave]: testID e analytics. Mesmos casos do `PerfilSecao` do Routing (a rota e o
     * deep link levam a seção inicial).
     */
    enum class Secao(val chave: String) {
        Posts("posts"),
        Sobre("sobre"),
        Atuacao("atuacao"),
        Dinheiro("dinheiro"),
        Votos("votos"),
        Imprensa("imprensa"),
        ;

        companion object {
            fun de(secao: PerfilSecao): Secao = entries.first { it.chave == secao.chave }
        }
    }

    data class State(
        val pessoa: Pessoa? = null,
        val posts: List<Post> = emptyList(),
        /** Primeira carga sem cache: esqueleto "Carregando perfil". */
        val carregando: Boolean = false,
        /** Falha sem nada para mostrar: tela de erro com "Tentar de novo". */
        val erro: AppError? = null,
        /** Cache na tela enquanto a rede confirma (sem anúncio). */
        val revalidando: Boolean = false,
        /** Offline com cache: aviso discreto. */
        val mostrandoDadosSalvos: Boolean = false,
        val seguindo: Boolean = false,
        val segmento: Segmento = Segmento.Resumo,
        val secao: Secao = Secao.Posts,
        /** Rodapé da lista (carregando mais / erro de página / fim). */
        val paginacao: StatusPagina = StatusPagina.Ocioso,
        /** Puxar para atualizar em andamento. */
        val atualizando: Boolean = false,
        // Feature flags lidas na criação da tela (mesmas do iOS).
        val mostraEmNumeros: Boolean = true,
        val mostraAlertas: Boolean = true,
        val mostraExplicacao: Boolean = true,
        /** Seção Dinheiro (flag `mostraDinheiro`); desligada = chip Dinheiro em "Em breve". */
        val mostraDinheiro: Boolean = true,
    )

    sealed interface Action {
        data object Apareceu : Action
        data class ChegouPerto(val id: PostId) : Action
        data object TocouSeguir : Action
        data class TocouPost(val id: PostId) : Action
        data object PuxouParaAtualizar : Action
        data class TocouSegmento(val segmento: Segmento) : Action
        data class TocouSecao(val secao: Secao) : Action
        /** "Tentar de novo" do erro de tela cheia. */
        data object TocouTentarDeNovo : Action
        /** "Tentar de novo" do rodapé da lista. */
        data object TocouTentarDeNovoPagina : Action
        data object TocouVoltar : Action
        data object TocouCompartilhar : Action
        data object TocouAlertas : Action
    }

    /** Efeitos únicos (não são estado): a View traduz para texto localizado e anuncia (a11y §10). */
    sealed interface Efeito {
        /** O servidor recusou e o botão voltou ao estado anterior. [seguir] = o que a pessoa tentou. */
        data class FalhaAoSeguir(val nome: String, val seguir: Boolean) : Efeito
    }

    private val _state = MutableStateFlow(
        State(
            carregando = true,
            mostraEmNumeros = featureFlags.isEnabled(FeatureFlag.PerfilEmNumeros),
            segmento = if (modoDados && featureFlags.isEnabled(FeatureFlag.PerfilEmNumeros)) Segmento.EmNumeros else Segmento.Resumo,
            mostraAlertas = featureFlags.isEnabled(FeatureFlag.Alertas),
            mostraExplicacao = featureFlags.isEnabled(FeatureFlag.ExplicacaoDoPost),
            mostraDinheiro = featureFlags.isEnabled(FeatureFlag.MostraDinheiro) && makeDinheiro != null,
            // Deep link `…/perfil/{id}/dinheiro`: abre já na seção (sem anúncio, sem foco forçado, sem `trocou_secao`).
            secao = Secao.de(secaoInicial),
        ),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    private val _dinheiro = MutableStateFlow<DinheiroViewModel?>(null)

    /**
     * ViewModel filho da seção Dinheiro: criado na primeira seleção do chip (ou já na criação, pelo deep link) e
     * mantido enquanto este Perfil existir (trocar de seção e voltar não recarrega). `null` até lá.
     */
    val dinheiro: StateFlow<DinheiroViewModel?> = _dinheiro.asStateFlow()

    init {
        criarDinheiroSePreciso()
    }

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    private var iniciado = false
    private var perfilJob: Job? = null

    /**
     * Seguir: o banco emite de forma assíncrona, então o próximo alvo sai da tela (já otimista),
     * não da última emissão. Enquanto houver envio em andamento a emissão do banco não sobrescreve
     * a tela; quando o último termina, a tela volta a refletir o banco (inclusive uma reversão).
     */
    private var enviosSeguir = 0
    private var seguindoNoBanco = false

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> iniciar()
            is Action.ChegouPerto -> viewModelScope.launch { paginator.loadNextIfNeeded(action.id) }
            Action.TocouSeguir -> tocouSeguir()
            is Action.TocouPost -> {
                analytics.track(AnalyticsEvent.AbriuExplicacao(action.id.valor))
                router.push(Route.Post(action.id))
            }
            Action.PuxouParaAtualizar -> atualizar()
            is Action.TocouSegmento -> trocarSegmento(action.segmento)
            is Action.TocouSecao -> trocarSecao(action.secao)
            Action.TocouTentarDeNovo -> tentarDeNovo()
            Action.TocouTentarDeNovoPagina -> viewModelScope.launch { paginator.retry() }
            Action.TocouVoltar -> router.pop()
            Action.TocouCompartilhar -> {
                analytics.track(AnalyticsEvent.CompartilhouPerfil(id.valor))
                router.present(Sheet.CompartilharPerfil(id))
            }
            Action.TocouAlertas -> {
                analytics.track(AnalyticsEvent.AbriuAlertas(id.valor))
                router.present(Sheet.Alertas(id))
            }
        }
    }

    /** Idempotente (a11y §5): tocar no segmento já selecionado não muda nada nem registra evento. */
    private fun trocarSegmento(segmento: Segmento) {
        if (_state.value.segmento == segmento) return
        _state.update { it.copy(segmento = segmento) }
        analytics.track(AnalyticsEvent.TrocouSegmento(Tela.Perfil, segmento.chave))
    }

    private fun trocarSecao(secao: Secao) {
        if (_state.value.secao == secao) return
        _state.update { it.copy(secao = secao) }
        criarDinheiroSePreciso()
        analytics.track(AnalyticsEvent.TrocouSecao(Tela.Perfil, secao.chave))
    }

    /** Lazy: nada da seção Dinheiro é criado (nem pedido) antes de ela abrir. */
    private fun criarDinheiroSePreciso() {
        val s = _state.value
        if (s.secao != Secao.Dinheiro || !s.mostraDinheiro || _dinheiro.value != null) return
        val filho = makeDinheiro?.invoke(id) ?: return
        // O filho não está num ViewModelStore: o escopo dele termina junto com o deste Perfil.
        addCloseable { filho.viewModelScope.cancel() }
        _dinheiro.value = filho
    }

    /** Idempotente: a tela pode reaparecer (voltar de um push) sem recarregar. */
    private fun iniciar() {
        if (iniciado) return
        iniciado = true
        observarPerfil(forcarRede = false)
        viewModelScope.launch {
            seguindo.observarSeguindo(id).collect { s ->
                seguindoNoBanco = s
                if (enviosSeguir == 0) _state.update { it.copy(seguindo = s) }
            }
        }
        viewModelScope.launch {
            paginator.state.collect { p -> _state.update { it.copy(posts = p.itens, paginacao = p.status) } }
        }
        viewModelScope.launch { paginator.loadFirst() }
    }

    /** (Re)assina o perfil. [pronto] completa quando a revalidação desta assinatura terminar. */
    private fun observarPerfil(forcarRede: Boolean, pronto: CompletableDeferred<Unit>? = null) {
        perfilJob?.cancel()
        perfilJob = viewModelScope.launch {
            obterPerfil(id, forcarRede).collect { carregado ->
                _state.update { it.com(carregado) }
                if (!carregado.revalidando) pronto?.complete(Unit)
            }
        }
    }

    /**
     * Cache apagado com a tela aberta ("Apagar dados deste aparelho", aba Você): o banco emite `null`, mas a pessoa que
     * já está na tela fica (a próxima revalidação grava de novo).
     */
    private fun State.com(c: PerfilCarregado): State {
        val naTela = c.pessoa ?: pessoa
        return copy(
            pessoa = naTela,
            carregando = naTela == null && c.revalidando,
            erro = if (naTela == null) c.erro else null,
            revalidando = naTela != null && c.revalidando,
            mostrandoDadosSalvos = naTela != null && c.erro != null,
        )
    }

    private fun tocouSeguir() {
        val atual = _state.value
        val pessoa = atual.pessoa ?: return
        val alvo = !atual.seguindo
        enviosSeguir++
        _state.update { it.copy(seguindo = alvo) }
        viewModelScope.launch {
            val resultado = try {
                seguir(pessoa.paraResumo(), alvo)
            } finally {
                if (--enviosSeguir == 0) _state.update { it.copy(seguindo = seguindoNoBanco) }
            }
            when (resultado) {
                is ResultadoSeguir.Revertido -> {
                    analytics.track(AnalyticsEvent.FalhaAoSeguir(id.valor))
                    _efeitos.send(Efeito.FalhaAoSeguir(pessoa.nome, alvo))
                }
                is ResultadoSeguir.Confirmado, is ResultadoSeguir.Pendente -> analytics.track(
                    if (resultado.seguindo) AnalyticsEvent.Seguiu(id.valor) else AnalyticsEvent.DeixouDeSeguir(id.valor),
                )
            }
        }
    }

    private fun atualizar() {
        if (_state.value.atualizando || _state.value.pessoa == null) return
        _state.update { it.copy(atualizando = true) }
        val dinheiro = _dinheiro.value.takeIf { _state.value.secao == Secao.Dinheiro && _state.value.mostraDinheiro }
        viewModelScope.launch {
            val perfilPronto = CompletableDeferred<Unit>()
            observarPerfil(forcarRede = true, pronto = perfilPronto)
            if (dinheiro != null) {
                // Com Dinheiro selecionado: revalida pessoa e dinheiro, não os posts.
                dinheiro.atualizar()
            } else {
                paginator.refresh()
            }
            perfilPronto.await()
            _state.update { it.copy(atualizando = false) }
        }
    }

    private fun tentarDeNovo() {
        if (_state.value.erro == null) return
        _state.update { it.copy(erro = null, carregando = true) }
        observarPerfil(forcarRede = false)
        viewModelScope.launch {
            if ((paginator.state.value.status as? StatusPagina.Erro)?.primeiraPagina == true) paginator.retry()
        }
    }
}
