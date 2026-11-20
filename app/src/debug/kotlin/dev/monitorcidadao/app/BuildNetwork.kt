package dev.monitorcidadao.app

import android.content.Context
import android.util.Log
import dev.monitorcidadao.core.featureflags.FeatureFlags
import dev.monitorcidadao.core.network.fixture.AssetFixtureSource
import dev.monitorcidadao.core.network.fixture.FixtureInterceptor
import dev.monitorcidadao.core.network.fixture.FixtureSettings
import dev.monitorcidadao.core.network.fixture.VarianteDinheiro
import dev.monitorcidadao.core.network.interceptor.HttpLogger
import okhttp3.Interceptor
import kotlin.time.Duration.Companion.milliseconds

/** Debug: log de rede + servidor de fixtures (assets gerados de contracts/fixtures) dentro da pilha real. */
internal class BuildNetwork(context: Context, flags: FeatureFlags) {
    val fixtureSettings = FixtureSettings()

    val logger: HttpLogger = HttpLogger { Log.d("HTTP", it) }

    val interceptors: List<Interceptor> = listOf(
        FixtureInterceptor(AssetFixtureSource(context.assets), fixtureSettings),
    )

    /** Controles de automação (D-21): valem para as próximas chamadas (os ajustes são lidos a cada uma). */
    fun aplicar(extras: ExtrasDeDebug) {
        extras.fixtures?.let { fixtureSettings.enabled = it }
        extras.fixturesFalha?.let { fixtureSettings.failureMode = it }
        extras.fixturesLatenciaMs?.let { ms -> fixtureSettings.latency = ms.milliseconds..ms.milliseconds }
        extras.fixturesDinheiro?.let { fixtureSettings.dinheiro = VarianteDinheiro.de(it) }
    }
}
