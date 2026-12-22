package dev.monitorcidadao.app

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * API real no Debug (chave `api_base`, D-40). Com [base], a chamada vai para essa URL (mantendo caminho e query) e as
 * fixtures ficam de fora; sem ela, tudo segue para as [fixtures], como sempre. HTTP sem TLS fora dos hosts locais é
 * barrado pelo `network_security_config_debug`.
 */
internal class ApiBaseInterceptor(private val fixtures: Interceptor) : Interceptor {
    @Volatile var base: HttpUrl? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        val base = base ?: return fixtures.intercept(chain)
        val pedido = chain.request()
        val url = base.newBuilder()
            .addEncodedPathSegments(pedido.url.encodedPath.trimStart('/'))
            .encodedQuery(pedido.url.encodedQuery)
            .build()
        return chain.proceed(pedido.newBuilder().url(url).build())
    }
}
