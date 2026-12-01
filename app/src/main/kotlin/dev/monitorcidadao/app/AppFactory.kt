package dev.monitorcidadao.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.monitorcidadao.core.analytics.AnalyticsEvent
import dev.monitorcidadao.core.analytics.Tela
import dev.monitorcidadao.core.designsystem.Monitor
import dev.monitorcidadao.core.designsystem.MonitorSpacing
import dev.monitorcidadao.core.designsystem.MonitorType
import dev.monitorcidadao.core.designsystem.component.HeadingLevel
import dev.monitorcidadao.core.designsystem.component.PlaceholderScreen
import dev.monitorcidadao.core.designsystem.component.PrimaryButton
import dev.monitorcidadao.core.designsystem.component.SectionHeader
import dev.monitorcidadao.core.routing.PerfilSecao
import dev.monitorcidadao.core.routing.Route
import dev.monitorcidadao.core.routing.Router
import dev.monitorcidadao.core.routing.SeletorDeAba
import dev.monitorcidadao.core.routing.Sheet
import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.feature.ajustes.VoceFactory
import dev.monitorcidadao.feature.ajustes.VoceRoute
import dev.monitorcidadao.feature.ajustes.VoceViewModel
import dev.monitorcidadao.feature.entenda.EntendaFactory
import dev.monitorcidadao.feature.entenda.EntendaRoute
import dev.monitorcidadao.feature.entenda.EntendaViewModel
import dev.monitorcidadao.feature.entenda.leitura.LeituraRoute
import dev.monitorcidadao.feature.entenda.leitura.LeituraViewModel
import dev.monitorcidadao.feature.explorar.ExplorarFactory
import dev.monitorcidadao.feature.explorar.ExplorarRoute
import dev.monitorcidadao.feature.explorar.ExplorarViewModel
import dev.monitorcidadao.feature.explorar.bancada.BancadaRoute
import dev.monitorcidadao.feature.explorar.bancada.BancadaViewModel
import dev.monitorcidadao.feature.explorar.embreve.EmBreveScreen
import dev.monitorcidadao.feature.feed.FeedFactory
import dev.monitorcidadao.feature.feed.FeedRoute
import dev.monitorcidadao.feature.feed.FeedViewModel
import dev.monitorcidadao.feature.participe.ParticipeFactory
import dev.monitorcidadao.feature.participe.ParticipeRoute
import dev.monitorcidadao.feature.participe.ParticipeViewModel
import dev.monitorcidadao.feature.perfil.AlertasSheet
import dev.monitorcidadao.feature.perfil.CompartilharPerfilSheet
import dev.monitorcidadao.feature.perfil.PerfilFactory
import dev.monitorcidadao.feature.perfil.PerfilRoute
import dev.monitorcidadao.feature.perfil.PerfilViewModel
import dev.monitorcidadao.feature.perfil.dinheiro.DinheiroViewModel
import dev.monitorcidadao.feature.perfil.post.PostRoute
import dev.monitorcidadao.feature.perfil.post.PostViewModel

/** testTags da casca do app. */
object AppTags {
    const val SHEET_TITULO = "sheet_titulo"
    const val SHEET_FECHAR = "sheet_fechar"

    const val ROTA_EM_CONSTRUCAO = "rota_em_construcao"
}

/**
 * Implementa as factories de todas as features (arquitetura §4): é o único lugar, junto com o
 * [AppContainer], que conhece implementações concretas, e o único `when` de [Route] → tela.
 * Cada ViewModel nasce no `ViewModelStore` da entrada da pilha (decorator do Navigation 3).
 * [abas] troca de aba a partir de uma tela (card do Entenda no Explorar, link do card do Legislativo no Entenda, "pessoas
 * que você segue" na aba Você); no
 * app é a [AppNavigation].
 */
class AppFactory(private val deps: AppDependencies, private val abas: SeletorDeAba) :
    FeedFactory, PerfilFactory, ExplorarFactory, EntendaFactory, ParticipeFactory, VoceFactory {

    @Composable
    fun make(route: Route, router: Router) {
        route.tela()?.let { tela -> RegistrarTelaVista(tela) }
        when (route) {
            Route.Inicio -> makeFeed(router)
            Route.Explorar -> makeExplorar(router)
            Route.Entenda -> makeEntenda(router)
            Route.Participe -> makeParticipe(router)
            Route.Voce -> makeVoce(router)
            is Route.Perfil -> makePerfil(route.id, router, route.secao)
            is Route.Post -> makePost(route.id, router)
            // UF validada no deep link; uma rota montada à mão com sigla inválida cai no "em construção".
            is Route.Bancada -> UF.from(route.uf)?.let { makeBancada(it, route.casa, router) } ?: EmConstrucao()
            is Route.EmBreve -> makeEmBreve(route.titulo, router)
            // Página de leitura do Entenda: também na pilha da aba Você ("Sobre", 05-voce.md).
            is Route.Leitura -> makeLeitura(route.id, router)
            // Destinos que ainda não têm feature.
            is Route.Tema, Route.Veiculos -> EmConstrucao()
        }
    }

    @Composable
    private fun EmConstrucao() = PlaceholderScreen(
        title = stringResource(R.string.rota_em_construcao_titulo),
        message = stringResource(R.string.rota_em_construcao),
        titleTag = AppTags.ROTA_EM_CONSTRUCAO,
    )

    /**
     * Uma `TelaVista` por entrada da pilha: a guarda fica no estado salvo da entrada (decorator do
     * Navigation 3), que sobrevive à rotação e à troca de aba e é descartado quando a entrada sai.
     */
    @Composable
    private fun RegistrarTelaVista(tela: Tela) {
        var registrada by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (!registrada) {
                registrada = true
                deps.analytics.track(AnalyticsEvent.TelaVista(tela))
            }
        }
    }

    @Composable
    override fun makeFeed(router: Router) {
        val viewModel = viewModel(key = "feed") { FeedViewModel(deps.seguindoRepository, router) }
        FeedRoute(viewModel)
    }

    @Composable
    override fun makePerfil(id: PessoaId, router: Router, secao: PerfilSecao) {
        val viewModel = viewModel(key = "perfil:${id.valor}") {
            PerfilViewModel(
                id = id,
                obterPerfil = deps.obterPerfil,
                seguir = deps.seguirPessoa,
                seguindo = deps.seguindoRepository,
                router = router,
                paginator = deps.postsRepository.postsDaPessoa(id),
                analytics = deps.analytics,
                featureFlags = deps.featureFlags,
                secaoInicial = secao,
                makeDinheiro = ::makeDinheiro,
                modoDados = deps.preferencias.preferencias.value.modoDados,
            )
        }
        PerfilRoute(viewModel, sheetAberta = router.sheet)
    }

    override fun makeDinheiro(id: PessoaId): DinheiroViewModel =
        DinheiroViewModel(id, deps.dinheiroRepository, deps.analytics)

    @Composable
    override fun makePost(id: PostId, router: Router) {
        val viewModel = viewModel(key = "post:${id.valor}") { PostViewModel(id, deps.postsRepository, router) }
        PostRoute(viewModel)
    }

    @Composable
    override fun makeExplorar(router: Router) {
        val viewModel = viewModel(key = "explorar") {
            ExplorarViewModel(
                bancadas = deps.bancadaRepository,
                busca = deps.buscaRepository,
                preferenciaDeUf = deps.preferenciaDeUf,
                router = router,
                abas = abas,
                analytics = deps.analytics,
            )
        }
        ExplorarRoute(viewModel)
    }

    @Composable
    override fun makeBancada(uf: UF, casa: Casa, router: Router) {
        val viewModel = viewModel(key = "bancada:${uf.sigla}:${casa.valorApi}") {
            BancadaViewModel(uf, casa, deps.bancadaRepository.bancadaCompleta(uf, casa), router, deps.analytics)
        }
        BancadaRoute(viewModel)
    }

    @Composable
    override fun makeEmBreve(titulo: String, router: Router) = EmBreveScreen(titulo, onVoltar = router::pop)

    @Composable
    override fun makeEntenda(router: Router) {
        val viewModel = viewModel(key = "entenda") {
            EntendaViewModel(
                repositorio = deps.entendaRepository,
                preferenciaDeUf = deps.preferenciaDeUf,
                sessao = deps.esferaDaSessao,
                router = router,
                abas = abas,
                analytics = deps.analytics,
            )
        }
        EntendaRoute(viewModel)
    }

    @Composable
    override fun makeLeitura(id: String, router: Router) {
        val viewModel = viewModel(key = "leitura:$id") { LeituraViewModel(id, deps.entendaRepository, router) }
        LeituraRoute(viewModel)
    }

    @Composable
    override fun makeParticipe(router: Router) {
        val viewModel = viewModel(key = "participe") { ParticipeViewModel(deps.analytics) }
        ParticipeRoute(viewModel)
    }

    @Composable
    override fun makeVoce(router: Router) {
        val viewModel = viewModel(key = "voce") {
            VoceViewModel(
                preferencias = deps.preferencias,
                dados = deps.dadosDoAparelho,
                seguindo = deps.seguindoRepository,
                router = router,
                abas = abas,
                analytics = deps.analytics,
                versao = deps.versaoDoApp,
            )
        }
        VoceRoute(viewModel)
    }

    @Composable
    override fun makeAlertas(id: PessoaId, router: Router, fechar: () -> Unit) = AlertasSheet(id, fechar)

    @Composable
    override fun makeCompartilharPerfil(id: PessoaId, router: Router, fechar: () -> Unit) =
        CompartilharPerfilSheet(id, fechar)

    /**
     * Conteúdo de uma [Sheet] da aba: o único `when` de Sheet → tela. As do Perfil vêm da [PerfilFactory];
     * as demais são placeholders. [fechar] anima a saída e avisa o Router.
     */
    @Composable
    fun makeSheet(sheet: Sheet, router: Router, fechar: () -> Unit) {
        when (sheet) {
            is Sheet.Alertas -> makeAlertas(sheet.pessoa, router, fechar)
            is Sheet.CompartilharPerfil -> makeCompartilharPerfil(sheet.pessoa, router, fechar)
            is Sheet.Compartilhar -> SheetEmBreve(R.string.sheet_compartilhar_titulo, R.string.sheet_compartilhar_texto, fechar)
            Sheet.Filtro -> SheetEmBreve(R.string.sheet_filtro_titulo, R.string.sheet_filtro_texto, fechar)
        }
    }

    @Composable
    private fun SheetEmBreve(titulo: Int, texto: Int, fechar: () -> Unit) {
        val tagTitulo = AppTags.SHEET_TITULO
        val tagFechar = AppTags.SHEET_FECHAR
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MonitorSpacing.lg)
                .padding(bottom = MonitorSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(MonitorSpacing.md),
        ) {
            SectionHeader(
                text = stringResource(titulo),
                level = HeadingLevel.H2,
                modifier = Modifier.testTag(tagTitulo),
            )
            Text(stringResource(texto), style = MonitorType.body, color = Monitor.colors.body)
            PrimaryButton(
                text = stringResource(R.string.sheet_fechar),
                onClick = fechar,
                modifier = Modifier.fillMaxWidth().testTag(tagFechar),
            )
        }
    }

    private fun Route.tela(): Tela? = when (this) {
        Route.Inicio -> Tela.Inicio
        Route.Explorar -> Tela.Explorar
        Route.Entenda -> Tela.Entenda
        Route.Participe -> Tela.Participe
        Route.Voce -> Tela.Voce
        is Route.Perfil -> Tela.Perfil
        is Route.Post -> Tela.Post
        is Route.Bancada -> Tela.Bancada
        is Route.Tema, Route.Veiculos, is Route.EmBreve, is Route.Leitura -> null
    }
}
