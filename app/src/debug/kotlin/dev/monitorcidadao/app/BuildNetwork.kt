package dev.monitorcidadao.app

import android.content.Context
import android.util.Log
import dev.monitorcidadao.core.featureflags.FeatureFlags
import dev.monitorcidadao.core.network.fixture.AssetFixtureSource
import dev.monitorcidadao.core.network.fixture.FixtureInterceptor
import dev.monitorcidadao.core.network.fixture.FixtureSettings
import dev.monitorcidadao.core.network.fixture.VarianteDinheiro
import dev.monitorcidadao.core.network.interceptor.HttpLogger
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import kotlin.time.Duration.Companion.milliseconds

/**
 * Debug: log de rede + servidor de fixtures (assets gerados de contracts/fixtures) dentro da pilha real, ou a API
 * da chave `api_base` no lugar das fixtures (D-40).
 */
internal class BuildNetwork(context: Context, flags: FeatureFlags) {
    val fixtureSettings = FixtureSettings()

    val logger: HttpLogger = HttpLogger { Log.d("HTTP", it) }

    private val apiBase = ApiBaseInterceptor(FixtureInterceptor(AssetFixtureSource(context.assets), fixtureSettings))

    val interceptors: List<Interceptor> = listOf(apiBase)

    /** Controles de automação (D-21): valem para as próximas chamadas (os ajustes são lidos a cada uma). */
    fun aplicar(extras: ExtrasDeDebug) {
        extras.fixtures?.let { fixtureSettings.enabled = it }
        extras.fixturesFalha?.let { fixtureSettings.failureMode = it }
        extras.fixturesLatenciaMs?.let { ms -> fixtureSettings.latency = ms.milliseconds..ms.milliseconds }
        extras.fixturesDinheiro?.let { fixtureSettings.dinheiro = VarianteDinheiro.de(it) }
        extras.apiBase?.let { texto ->
            val url = texto.toHttpUrlOrNull()
            if (url == null) Log.w("HTTP", "api_base ignorada, URL inválida: $texto") else apiBase.base = url
        }
    }
}
