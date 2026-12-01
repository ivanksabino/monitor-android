package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.core.storage.PreferenceKey
import dev.monitorcidadao.core.storage.PreferencesStore
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.domain.repository.PreferenciasRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Escolhas da aba Você nas preferências do aparelho (`notif_*`, `modo_dados`, `tema`). Fica no app porque o Data não
 * conhece o Storage (arquitetura §2). [preferencias] começa a ler na criação ([escopo] do app) para o tema da raiz e
 * o Perfil já acharem o valor salvo; até a primeira leitura (e se o arquivo estiver ilegível), valem os padrões.
 */
class PreferenciasNasPreferencias(
    private val store: PreferencesStore,
    escopo: CoroutineScope,
) : PreferenciasRepository {

    override val preferencias: StateFlow<PreferenciasDoAparelho> = combine(
        store.observe(AppPreferences.notifVotos),
        store.observe(AppPreferences.notifGastos),
        store.observe(AppPreferences.notifResumo),
        store.observe(AppPreferences.modoDados),
        store.observe(AppPreferences.tema),
    ) { votos, gastos, resumo, modoDados, tema ->
        PreferenciasDoAparelho(
            notificacoes = mapOf(Notificacao.Votos to votos, Notificacao.Gastos to gastos, Notificacao.Resumo to resumo),
            modoDados = modoDados,
            tema = Tema.de(tema),
        )
    }
        .catch { emit(PreferenciasDoAparelho()) }
        .stateIn(escopo, SharingStarted.Eagerly, PreferenciasDoAparelho())

    override suspend fun salvarNotificacao(tipo: Notificacao, ligada: Boolean) = store.set(chave(tipo), ligada)

    override suspend fun salvarModoDados(ligado: Boolean) = store.set(AppPreferences.modoDados, ligado)

    override suspend fun salvarTema(tema: Tema) = store.set(AppPreferences.tema, tema.chave)

    private fun chave(tipo: Notificacao): PreferenceKey<Boolean> = when (tipo) {
        Notificacao.Votos -> AppPreferences.notifVotos
        Notificacao.Gastos -> AppPreferences.notifGastos
        Notificacao.Resumo -> AppPreferences.notifResumo
    }
}
