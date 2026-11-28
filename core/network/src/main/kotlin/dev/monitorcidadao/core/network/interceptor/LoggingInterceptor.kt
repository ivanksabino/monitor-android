package dev.monitorcidadao.core.network.interceptor

import dev.monitorcidadao.core.network.Priority
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

fun interface HttpLogger {
    fun log(message: String)
}

/**
 * Log enxuto: método, URL, prioridade, status e duração. Nunca registra token nem corpo, e o valor dos parâmetros
 * de [querySensivel] sai mascarado: o termo da busca (`q`) é dado sensível (opinião política, 03-explorar.md).
 */
class LoggingInterceptor(
    private val logger: HttpLogger,
    private val clock: () -> Long = System::nanoTime,
    private val querySensivel: Set<String> = QUERY_SENSIVEL_PADRAO,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val priority = request.tag(Priority::class.java)?.name ?: "-"
        val url = paraLog(request.url, querySensivel)
        logger.log("→ ${request.method} $url [$priority]")
        val start = clock()
        val response = try {
            chain.proceed(request)
        } catch (e: IOException) {
            logger.log("✕ ${request.method} $url ${e::class.simpleName}")
            throw e
        }
        val tookMs = (clock() - start) / 1_000_000
        logger.log("← ${response.code} ${request.method} $url (${tookMs} ms)")
        return response
    }

    companion object {
        /** `q` = termo da busca do Explorar. */
        val QUERY_SENSIVEL_PADRAO: Set<String> = setOf("q")

        private const val MASCARA = "***"

        /** [url] com o valor de cada parâmetro de [sensiveis] trocado por `***`. */
        fun paraLog(url: HttpUrl, sensiveis: Set<String> = QUERY_SENSIVEL_PADRAO): String {
            if (url.querySize == 0 || url.queryParameterNames.none { it in sensiveis }) return url.toString()
            // Remonta na mesma ordem, trocando só o valor dos sensíveis.
            val builder = url.newBuilder().query(null)
            (0 until url.querySize).forEach { i ->
                val nome = url.queryParameterName(i)
                builder.addQueryParameter(nome, if (nome in sensiveis) MASCARA else url.queryParameterValue(i))
            }
            return builder.build().toString()
        }
    }
}
