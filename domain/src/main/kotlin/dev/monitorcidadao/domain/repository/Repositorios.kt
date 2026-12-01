package dev.monitorcidadao.domain.repository

import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.Bancada
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.DinheiroDaPessoa
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.Paginator
import dev.monitorcidadao.domain.Pessoa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PessoaComPresenca
import dev.monitorcidadao.domain.PessoaResumo
import dev.monitorcidadao.domain.Post
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.domain.UF
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// Interfaces que o Domain exige; as implementações concretas ficam no Data.
// Falhas chegam como [AppException] (erro de rede nunca sai do Data).

/** Como uma leitura da rede trata o cache HTTP (mesmo nome e casos do iOS, D-12). */
enum class PoliticaRede {
    /** Segue o cache HTTP do servidor (e entra num GET idêntico já em voo). */
    Padrao,

    /** Sempre vai à rede (puxar para atualizar). */
    IgnorarCache,
}

/** Perfil: cache local + rede. Mesmos nomes de método do `PessoaRepository` do iOS (D-12). */
interface PessoaRepository {
    /** O que está salvo no aparelho (`null` = nunca carregado). */
    suspend fun pessoaSalva(id: PessoaId): Pessoa?

    /**
     * Busca o perfil na rede, grava no cache (quem observa recebe o novo valor) e devolve a versão nova.
     * [politica] = [PoliticaRede.IgnorarCache] no puxar para atualizar (não pega carona em chamada já em voo).
     * @throws AppException
     */
    suspend fun revalidarPessoa(id: PessoaId, politica: PoliticaRede = PoliticaRede.Padrao): Pessoa

    /** Cache local do perfil; emite o valor atual e de novo a cada gravação. `null` = nunca baixado. */
    fun observarPessoa(id: PessoaId): Flow<Pessoa?>
}

/**
 * Seção Dinheiro do Perfil (`GET /v1/pessoas/{id}/dinheiro`): cache local (tabela `dinheiro`) + rede, em
 * stale-while-revalidate, com os mesmos nomes de método do [PessoaRepository] e do iOS (D-12). Sem paginação.
 */
interface DinheiroRepository {
    /** O que está salvo no aparelho (`null` = nunca carregado). */
    suspend fun dinheiroSalvo(id: PessoaId): DinheiroDaPessoa?

    /**
     * Busca na rede, grava no cache (quem observa recebe o novo valor) e devolve a versão nova.
     * @throws AppException
     */
    suspend fun revalidarDinheiro(id: PessoaId, politica: PoliticaRede = PoliticaRede.Padrao): DinheiroDaPessoa

    /** Cache local; emite o valor atual e de novo a cada gravação. `null` = nunca baixado. */
    fun observarDinheiro(id: PessoaId): Flow<DinheiroDaPessoa?>
}

interface PostsRepository {
    /** Linha do tempo da pessoa, paginada, com cache (stale-while-revalidate). Um por tela. */
    fun postsDaPessoa(id: PessoaId): Paginator<Post>

    /** Post já salvo no cache local (ex.: aberto a partir da lista). `null` = não está no aparelho. */
    suspend fun post(id: PostId): Post?
}

/** Pedido de seguir/deixar de seguir guardado na fila de reenvio. */
data class EnvioSeguir(val pessoa: PessoaId, val seguir: Boolean)

/**
 * Seguidos ficam só no aparelho (LGPD): o banco local é a fonte da verdade. A rede só recebe
 * o aviso (POST/DELETE), com fila de reenvio para quando estiver sem conexão.
 */
interface SeguindoRepository {
    fun observarSeguidos(): Flow<List<PessoaResumo>>

    fun observarSeguindo(id: PessoaId): Flow<Boolean>

    /**
     * A pessoa como está gravada no aparelho, seguida ou não (`null` = nunca gravada). Dá o nome para
     * anunciar a reversão de um envio da fila feito na abertura do app (D-01).
     */
    suspend fun seguido(id: PessoaId): PessoaResumo?

    /** Grava a pessoa como seguida ou não (só local). */
    suspend fun marcar(pessoa: PessoaResumo, seguir: Boolean)

    /** Troca só o estado de quem já está no banco (usado para reverter). */
    suspend fun definirSeguindo(id: PessoaId, seguir: Boolean)

    /**
     * Põe na fila. [estadoNoServidor] é o que o servidor tem agora (o estado local antes do toque).
     * Um pedido novo para a mesma pessoa substitui o anterior e herda o `estadoNoServidor` dele.
     */
    suspend fun enfileirar(envio: EnvioSeguir, estadoNoServidor: Boolean)

    /** O pedido guardado para a pessoa, se houver. */
    suspend fun pendente(id: PessoaId): EnvioSeguir?

    suspend fun pendentes(): List<EnvioSeguir>

    /**
     * O servidor recebeu [envio]: sai da fila se ainda for o pedido guardado. Se um mais novo o
     * substituiu, ele continua na fila sabendo que o servidor agora está em `envio.seguir`.
     */
    suspend fun confirmarEnvio(envio: EnvioSeguir)

    /**
     * Falha definitiva de [envio]: sai da fila se ainda for o pedido guardado e devolve o estado
     * que o servidor tem (para onde reverter). `null` = um pedido mais novo o substituiu.
     */
    suspend fun descartarEnvio(envio: EnvioSeguir): Boolean?

    /**
     * POST/DELETE `/v1/seguindo/{id}`. As duas operações são idempotentes: "já seguia" (409 no
     * POST) e "já não seguia" (404 no DELETE) contam como sucesso. @throws AppException
     */
    suspend fun enviar(envio: EnvioSeguir)

    /**
     * Enquanto a lista de `GET /v1/seguindo` não tiver entrado no banco, busca e mescla (quem já
     * está no aparelho não é sobrescrito). Depois da primeira vez que dá certo, não mexe.
     * @throws AppException
     */
    suspend fun importarSeNecessario()
}

/**
 * Bancada federal de uma UF (`GET /v1/bancada`): a primeira página fica no aparelho (tabela `bancada`) e é servida
 * antes da rede (stale-while-revalidate), com os mesmos nomes de método do [PessoaRepository] (D-12).
 */
interface BancadaRepository {
    /** Primeira página salva no aparelho (`null` = nunca carregada). */
    suspend fun bancadaSalva(uf: UF, casa: Casa): Bancada?

    /**
     * Busca a primeira página na rede, grava no cache e devolve a versão nova.
     * @throws AppException
     */
    suspend fun revalidarBancada(uf: UF, casa: Casa, politica: PoliticaRede = PoliticaRede.Padrao): Bancada

    /** Lista completa (tela "Bancada"), paginada por cursor como os posts. Um por tela. */
    fun bancadaCompleta(uf: UF, casa: Casa): Paginator<PessoaComPresenca>
}

/**
 * Busca por nome, partido ou UF (`GET /v1/busca`), sem cache e sem paginação no MVP (até 20 itens).
 * O termo é dado sensível (opinião política): nunca vai para analytics nem para log.
 */
interface BuscaRepository {
    /** @throws AppException */
    suspend fun buscar(termo: String): List<PessoaComPresenca>
}

/** Estado escolhido no Explorar ("Seu estado"), guardado só no aparelho (`explorar_uf`). */
interface PreferenciaDeUF {
    /** `null` = a pessoa ainda não escolheu (a tela usa [UF.PADRAO]). */
    suspend fun ufSalva(): UF?

    suspend fun salvar(uf: UF)
}

/**
 * Escolhas deste aparelho da aba Você (notificações, modo dados, tema), guardadas só no aparelho. [preferencias] tem
 * sempre um valor (os padrões até a primeira leitura): quem precisa dele na hora (Perfil, tema da raiz) lê `.value`.
 */
interface PreferenciasRepository {
    val preferencias: StateFlow<PreferenciasDoAparelho>

    suspend fun salvarNotificacao(tipo: Notificacao, ligada: Boolean)

    suspend fun salvarModoDados(ligado: Boolean)

    suspend fun salvarTema(tema: Tema)
}

/**
 * "Apagar dados deste aparelho" (05-voce.md, D-37): cache (perfis, posts, dinheiro, bancada, conteúdo), imagens e
 * preferências, menos as chaves de Debug. Quem você segue e a fila de envio ficam.
 */
fun interface DadosDoAparelho {
    suspend fun apagar()
}
