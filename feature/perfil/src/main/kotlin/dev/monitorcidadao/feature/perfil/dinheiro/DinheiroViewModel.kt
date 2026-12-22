package dev.monitorcidadao.feature.perfil.dinheiro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.domain.AnoMes
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.MesCota
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.repository.DinheiroRepository
import dev.monitorcidadao.domain.repository.PoliticaRede
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Seção Dinheiro do Perfil (telas/02-dinheiro.md): ViewModel **filho** do `PerfilViewModel`, criado por
 * `PerfilFactory.makeDinheiro(id)` na primeira seleção do chip (ou pelo deep link) e mantido enquanto o Perfil
 * estiver na pilha (o pai encerra o [viewModelScope] deste quando é descartado). Mesmo fluxo em mão única do
 * Perfil e mesmos nomes do iOS (`State`, `StatusDinheiro`, `Action`).
 *
 * Carga: cache primeiro ([DinheiroRepository.dinheiroSalvo]), revalida na rede. Erro de revalidação com conteúdo
 * na tela **nunca** vira estado de erro: liga o aviso "Mostrando dados salvos de …".
 * Anúncios e foco são efeitos ([Efeito]): a View traduz para texto localizado (como no Perfil).
 */
class DinheiroViewModel(
    val pessoaId: PessoaId,
    private val repository: DinheiroRepository,
    private val analytics: AnalyticsSink,
) : ViewModel() {

    /** Situação da seção (mesmos nomes do iOS). */
    sealed interface StatusDinheiro {
        /** Primeira carga sem nada salvo: esqueleto "Carregando dinheiro". */
        data object Carregando : StatusDinheiro
        data object Conteudo : StatusDinheiro

        /** Nenhum bloco com dado: vazios, ausentes ou a mistura dos dois (D-41). */
        data object Vazio : StatusDinheiro

        /** Falha sem nada salvo: mensagem + "Tentar de novo". Continua aqui enquanto tenta de novo. */
        data class Erro(val erro: AppError) : StatusDinheiro
    }

    data class State(
        val status: StatusDinheiro = StatusDinheiro.Carregando,
        val dinheiro: DinheiroDaPessoa? = null,
        /** O conteúdo na tela veio do aparelho (a rede ainda não respondeu ou falhou). */
        val doCache: Boolean = false,
        /** Falha da revalidação com conteúdo na tela (não vira estado de erro). */
        val erroRevalidacao: AppError? = null,
        /** Mês do gráfico da cota; padrão = o último da lista. */
        val mesSelecionado: AnoMes? = null,
        /**
         * "Mostrando dados salvos de <data>": conteúdo do cache e a revalidação falhou. A View não mostra este
         * aviso quando o do Perfil já está visível (um aviso por tela).
         */
        val mostraAvisoCache: Boolean = false,
        /** Puxar para atualizar (ou "Tentar de novo") em andamento. */
        val atualizando: Boolean = false,
    ) {
        /** O mês selecionado com os dados dele (painel de detalhe). */
        val mesDetalhe: MesCota? get() = mesSelecionado?.let { dinheiro?.cota?.mes(it) }
    }

    sealed interface Action {
        /** A seção apareceu. Carrega só na primeira vez. */
        data object Apareceu : Action

        /** Toque num mês do gráfico (idempotente). */
        data class TocouMes(val mes: AnoMes) : Action

        /** "Tentar de novo" do erro sem cache. */
        data object TocouTentarDeNovo : Action

        /** Pull-to-refresh com a seção Dinheiro selecionada (o Perfil repassa). */
        data object PuxouParaAtualizar : Action

        /** "Ver as N notas na Câmara/no Senado". */
        data object TocouVerNotas : Action
    }

    /** Efeitos únicos: a View executa (navegador) ou traduz para texto e anuncia/foca (a11y §1 e §10). */
    sealed interface Efeito {
        /** Abrir no navegador do sistema (`Intent.ACTION_VIEW`). */
        data class AbrirNoNavegador(val url: String) : Efeito

        /** Carregando → erro, ou "Tentar de novo" que falhou: anuncia "Não foi possível carregar…". */
        data object FalhouAoCarregar : Efeito

        /** Troca de mês: o foco fica na barra (que já fala mês e valor); anuncia só o resto do detalhe. */
        data class TrocouMes(val mes: MesCota) : Efeito

        /** O erro sem cache se resolveu e o botão sumiu: com leitor ativo, foco no h2 oculto "Dinheiro" (§1). */
        data object SaiuDoErro : Efeito
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _efeitos = Channel<Efeito>(Channel.BUFFERED)
    val efeitos: Flow<Efeito> = _efeitos.receiveAsFlow()

    /** A carga do `Apareceu` terminou (com sucesso ou erro). */
    private var cargaConcluida = false
    private var iniciada = false

    /** Sobe a cada carga: só a resposta da carga mais recente muda a tela. */
    private var geracaoCarga = 0

    fun send(action: Action) {
        when (action) {
            Action.Apareceu -> if (!iniciada) {
                iniciada = true
                viewModelScope.launch {
                    carregar(PoliticaRede.Padrao)
                    cargaConcluida = true
                }
            }
            is Action.TocouMes -> selecionar(action.mes)
            Action.TocouTentarDeNovo -> viewModelScope.launch { carregar(PoliticaRede.Padrao) }
            Action.PuxouParaAtualizar -> viewModelScope.launch { atualizar() }
            Action.TocouVerNotas -> {
                val url = _state.value.dinheiro?.cota?.notasUrl ?: return
                analytics.track(AnalyticsEvent.AbriuLinkExterno(pessoaId.valor, DESTINO_NOTAS_COTA))
                _efeitos.trySend(Efeito.AbrirNoNavegador(url))
            }
        }
    }

    /** Pull-to-refresh: o Perfil espera esta revalidação junto com a da pessoa (não os posts). */
    suspend fun atualizar() {
        if (!iniciada) iniciada = true
        carregar(PoliticaRede.IgnorarCache)
    }

    private suspend fun carregar(politica: PoliticaRede) {
        val minhaGeracao = ++geracaoCarga
        _state.update { it.copy(atualizando = true) }
        try {
            if (_state.value.dinheiro == null) {
                val salvo = try {
                    repository.dinheiroSalvo(pessoaId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null // cache ilegível: segue para a rede
                }
                if (salvo != null && minhaGeracao == geracaoCarga) aplicar(salvo, doCache = true)
            }
            val novo = try {
                repository.revalidarDinheiro(pessoaId, politica)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (minhaGeracao == geracaoCarga) falhou((e as? AppException)?.erro ?: AppError.Desconhecido)
                return
            }
            if (minhaGeracao == geracaoCarga) aplicar(novo, doCache = false)
        } finally {
            if (minhaGeracao == geracaoCarga) _state.update { it.copy(atualizando = false) }
        }
    }

    private fun falhou(erro: AppError) {
        analytics.track(AnalyticsEvent.ErroDeRede(Tela.Perfil, codigo(erro)))
        if (_state.value.dinheiro != null) {
            // Com conteúdo na tela, a falha só acende o aviso (nunca vira estado de erro, sem anúncio).
            _state.update { it.copy(erroRevalidacao = erro, mostraAvisoCache = it.doCache) }
        } else {
            // Carregando → erro, ou erro → erro de novo: o leitor ouve o motivo (o foco está no chip ou no botão).
            _state.update { it.copy(status = StatusDinheiro.Erro(erro)) }
            _efeitos.trySend(Efeito.FalhouAoCarregar)
        }
    }

    private fun aplicar(dinheiro: DinheiroDaPessoa, doCache: Boolean) {
        val vinhaDoErro = _state.value.status is StatusDinheiro.Erro
        _state.update { atual ->
            val erroRevalidacao = if (doCache) atual.erroRevalidacao else null
            val meses = dinheiro.cota?.meses.orEmpty().map { it.mes }
            atual.copy(
                dinheiro = dinheiro,
                doCache = doCache,
                erroRevalidacao = erroRevalidacao,
                mostraAvisoCache = doCache && erroRevalidacao != null,
                status = if (dinheiro.vazio) StatusDinheiro.Vazio else StatusDinheiro.Conteudo,
                // Mantém o mês escolhido se ele ainda existe; senão, o último.
                mesSelecionado = atual.mesSelecionado?.takeIf { it in meses } ?: meses.lastOrNull(),
            )
        }
        if (vinhaDoErro) _efeitos.trySend(Efeito.SaiuDoErro)
    }

    /**
     * Troca idempotente (contrato de abas): tocar no mês já selecionado não faz nada. O foco fica na barra,
     * que já fala mês + valor + selecionado; o anúncio leva só o resto do detalhe.
     */
    private fun selecionar(mes: AnoMes) {
        val atual = _state.value
        val escolhido = atual.dinheiro?.cota?.mes(mes) ?: return
        if (atual.mesSelecionado == mes) return
        _state.update { it.copy(mesSelecionado = mes) }
        analytics.track(AnalyticsEvent.SelecionouMesCota(pessoaId.valor, mes.texto))
        _efeitos.trySend(Efeito.TrocouMes(escolhido))
    }

    companion object {
        /** Valor do parâmetro `destino` do `abriu_link_externo` para a lista de notas da cota. */
        const val DESTINO_NOTAS_COTA = "notas_cota"

        /** Código do `erro_de_rede` (sem dado pessoal), o mesmo do iOS. */
        fun codigo(erro: AppError): String = when (erro) {
            AppError.SemConexao -> "sem_conexao"
            AppError.NaoEncontrado -> "nao_encontrado"
            is AppError.MuitasRequisicoes -> "muitas_requisicoes"
            AppError.ServidorIndisponivel -> "servidor_indisponivel"
            AppError.NaoAutorizado -> "nao_autorizado"
            AppError.DadosInvalidos -> "dados_invalidos"
            AppError.Desconhecido -> "desconhecido"
        }
    }
}
