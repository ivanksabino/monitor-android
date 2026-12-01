package dev.monitorcidadao.app

import android.content.Context
import android.util.Log
import dev.monitorcidadao.core.analytics.Analytics
import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.analytics.LogAnalyticsSink
import dev.monitorcidadao.core.database.MonitorDatabase
import dev.monitorcidadao.core.featureflags.LocalFeatureFlags
import dev.monitorcidadao.core.imageloader.RemoteImageLoader
import dev.monitorcidadao.core.network.HTTPClient
import dev.monitorcidadao.core.storage.PreferencesStore
import dev.monitorcidadao.core.storage.SecretStore
import dev.monitorcidadao.core.storage.StorageFactory
import dev.monitorcidadao.data.repository.DefaultBancadaRepository
import dev.monitorcidadao.data.repository.DefaultBuscaRepository
import dev.monitorcidadao.data.repository.DefaultDinheiroRepository
import dev.monitorcidadao.data.repository.DefaultEntendaRepository
import dev.monitorcidadao.data.repository.DefaultPessoaRepository
import dev.monitorcidadao.data.repository.DefaultPostsRepository
import dev.monitorcidadao.data.repository.DefaultSeguindoRepository
import dev.monitorcidadao.domain.repository.BancadaRepository
import dev.monitorcidadao.domain.repository.BuscaRepository
import dev.monitorcidadao.domain.EsferaDaSessao
import dev.monitorcidadao.domain.repository.DadosDoAparelho
import dev.monitorcidadao.domain.repository.DinheiroRepository
import dev.monitorcidadao.domain.repository.PreferenciasRepository
import dev.monitorcidadao.feature.ajustes.VersaoDoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import dev.monitorcidadao.domain.repository.EntendaRepository
import dev.monitorcidadao.domain.repository.PessoaRepository
import dev.monitorcidadao.domain.repository.PostsRepository
import dev.monitorcidadao.domain.repository.SeguindoRepository
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import dev.monitorcidadao.domain.usecase.ObterPerfil
import dev.monitorcidadao.domain.usecase.SeguirPessoa

/**
 * Raiz de composição manual: com o [AppFactory], o ÚNICO lugar que conhece implementações concretas.
 * Rede com `TransportSecurity.Default` (pinning e mTLS desligados); fixtures só no build Debug.
 */
class AppContainer(context: Context) : AppDependencies {
    private val appContext = context.applicationContext

    override val featureFlags: LocalFeatureFlags = LocalFeatureFlags()

    override val analytics: AnalyticsSink = Analytics(
        buildList {
            if (BuildConfig.DEBUG) add(LogAnalyticsSink { Log.d("Analytics", it) })
        },
    )

    val preferences: PreferencesStore by lazy { StorageFactory.preferences(appContext) }
    val secrets: SecretStore by lazy { StorageFactory.secrets(appContext) }

    private val buildNetwork = BuildNetwork(appContext, featureFlags)

    val httpClient: HTTPClient by lazy {
        HTTPClient.create(appHttpClientConfig(BuildConfig.VERSION_NAME, buildNetwork.logger, buildNetwork.interceptors))
    }

    val database: MonitorDatabase by lazy { MonitorDatabase.create(appContext) }

    // Data: as features só enxergam as interfaces do Domain.
    val pessoaRepository: PessoaRepository by lazy { DefaultPessoaRepository(httpClient, database.pessoaDao()) }
    override val postsRepository: PostsRepository by lazy { DefaultPostsRepository(httpClient, database.feedDao()) }
    override val dinheiroRepository: DinheiroRepository by lazy { DefaultDinheiroRepository(httpClient, database.dinheiroDao()) }
    override val bancadaRepository: BancadaRepository by lazy { DefaultBancadaRepository(httpClient, database.bancadaDao()) }
    override val buscaRepository: BuscaRepository by lazy { DefaultBuscaRepository(httpClient) }
    override val preferenciaDeUf: PreferenciaDeUF by lazy { PreferenciaDeUfNasPreferencias(preferences) }
    override val entendaRepository: EntendaRepository by lazy { DefaultEntendaRepository(httpClient, database.conteudoDao()) }

    /** Trabalho que vive o processo inteiro (leitura das preferências da aba Você). */
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val preferencias: PreferenciasRepository by lazy { PreferenciasNasPreferencias(preferences, escopo) }

    override val dadosDoAparelho: DadosDoAparelho by lazy {
        DadosDoAparelhoNoApp(
            apagarCache = { database.limpezaDao().apagarCache() },
            preferences = preferences,
            apagarImagens = { withContext(Dispatchers.IO) { RemoteImageLoader.limparCache(appContext) } },
        )
    }

    override val versaoDoApp = VersaoDoApp(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong())

    /** Só na memória: a esfera escolhida no Entenda dura a sessão e nunca vai para o disco (04-entenda.md). */
    override val esferaDaSessao: EsferaDaSessao = EsferaDaSessao()
    override val seguindoRepository: SeguindoRepository by lazy {
        DefaultSeguindoRepository(httpClient, database.seguidoDao(), database.filaEnvioDao())
    }

    // Use cases (só onde há regra).
    override val obterPerfil: ObterPerfil by lazy { ObterPerfil(pessoaRepository) }

    /** Um só para o app inteiro: os locks dele (local e por pessoa) valem para os toques em Seguir de qualquer tela. */
    override val seguirPessoa: SeguirPessoa by lazy { SeguirPessoa(seguindoRepository) }

    /** Reenvio da fila de Seguir na abertura do app (D-01). */
    val reenvioDeSeguir: ReenvioDeSeguir by lazy { ReenvioDeSeguir(seguirPessoa, seguindoRepository) }

    /** Extras de automação da `MainActivity` (D-21). Só chamado no build Debug. */
    internal fun aplicarExtrasDeDebug(extras: ExtrasDeDebug) {
        extras.flags.forEach { (flag, valor) -> featureFlags.set(flag, valor) }
        buildNetwork.aplicar(extras)
    }

    init {
        // Imagens: cliente sem os interceptors da API (sem token, sem fixtures) e com Dispatcher próprio.
        RemoteImageLoader.install(appContext) { httpClient.imageCallFactory() }
        // Lê as preferências já na abertura: o tema da raiz e o modo dados do Perfil acham o valor salvo.
        preferencias
    }
}
