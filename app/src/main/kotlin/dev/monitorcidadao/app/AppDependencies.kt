package dev.monitorcidadao.app

import dev.monitorcidadao.core.analytics.AnalyticsSink
import dev.monitorcidadao.core.featureflags.FeatureFlags
import dev.monitorcidadao.domain.EsferaDaSessao
import dev.monitorcidadao.domain.repository.BancadaRepository
import dev.monitorcidadao.domain.repository.DadosDoAparelho
import dev.monitorcidadao.domain.repository.PreferenciasRepository
import dev.monitorcidadao.feature.ajustes.VersaoDoApp
import dev.monitorcidadao.domain.repository.BuscaRepository
import dev.monitorcidadao.domain.repository.DinheiroRepository
import dev.monitorcidadao.domain.repository.EntendaRepository
import dev.monitorcidadao.domain.repository.PostsRepository
import dev.monitorcidadao.domain.repository.SeguindoRepository
import dev.monitorcidadao.domain.repository.PreferenciaDeUF
import dev.monitorcidadao.domain.usecase.ObterPerfil
import dev.monitorcidadao.domain.usecase.SeguirPessoa

/**
 * O que o [AppFactory] precisa para montar as telas. O [AppContainer] é a implementação real;
 * testes e previews passam dependências falsas.
 */
interface AppDependencies {
    val analytics: AnalyticsSink
    val featureFlags: FeatureFlags
    val obterPerfil: ObterPerfil
    val seguirPessoa: SeguirPessoa
    val seguindoRepository: SeguindoRepository
    val postsRepository: PostsRepository
    val dinheiroRepository: DinheiroRepository
    val bancadaRepository: BancadaRepository
    val buscaRepository: BuscaRepository
    val preferenciaDeUf: PreferenciaDeUF
    val entendaRepository: EntendaRepository

    /** Esfera do Entenda guardada na sessão (o processo); o deep link `entenda/{esfera}` também escreve aqui. */
    val esferaDaSessao: EsferaDaSessao

    /** Escolhas da aba Você (avisos, modo dados, tema). O tema da raiz e o Perfil leem daqui. */
    val preferencias: PreferenciasRepository

    /** "Apagar dados deste aparelho" da aba Você. */
    val dadosDoAparelho: DadosDoAparelho

    /** Versão e build reais do app (rodapé da aba Você). */
    val versaoDoApp: VersaoDoApp
}
