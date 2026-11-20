package dev.monitorcidadao.core.network.fixture

import okhttp3.HttpUrl

/** O que a fixture responde para uma rota do contrato (api.md). */
sealed interface FixtureResponse {
    /** [alternativa]: arquivo servido quando [file] não existe (variante `vazio` da seção Dinheiro). */
    data class Json(val file: String, val alternativa: String? = null) : FixtureResponse
    data object NoContent : FixtureResponse
    data object NotFound : FixtureResponse
}

/**
 * Variante da rota `GET /v1/pessoas/{id}/dinheiro` (chave de Debug `fixtures_dinheiro`, D-31), mesmos valores do iOS.
 */
enum class VarianteDinheiro(val chave: String) {
    /** Serve `dinheiro_{id}_vazio.json` (se não existir, o arquivo normal). */
    Vazio("vazio"),

    /** A primeira chamada da rota no processo responde 503; as seguintes, o arquivo normal. */
    Falha1("falha_1"),
    ;

    companion object {
        fun de(chave: String?): VarianteDinheiro? = entries.firstOrNull { it.chave == chave?.trim()?.lowercase() }
    }
}

/** Mapeia método + caminho do api.md para o arquivo de fixture. Função pura. */
object FixtureRouter {
    private val pessoa = Regex("^/v1/pessoas/([^/]+)$")
    private val dinheiro = Regex("^/v1/pessoas/([^/]+)/dinheiro$")
    private val posts = Regex("^/v1/pessoas/([^/]+)/posts$")
    private val seguir = Regex("^/v1/seguindo/([^/]+)$")
    private val cursor = Regex("^p(\\d+)$")

    fun route(method: String, url: HttpUrl, varianteDinheiro: VarianteDinheiro? = null): FixtureResponse {
        val path = url.encodedPath.trimEnd('/').ifEmpty { "/" }
        return when {
            method == "GET" && dinheiro.matches(path) -> {
                val id = dinheiro.find(path)!!.groupValues[1]
                if (varianteDinheiro == VarianteDinheiro.Vazio) {
                    FixtureResponse.Json("dinheiro_${id}_vazio.json", alternativa = "dinheiro_$id.json")
                } else {
                    FixtureResponse.Json("dinheiro_$id.json")
                }
            }
            method == "GET" && path == "/v1/seguindo" -> FixtureResponse.Json("seguindo.json")
            method == "GET" && pessoa.matches(path) ->
                FixtureResponse.Json("pessoa_${pessoa.find(path)!!.groupValues[1]}.json")
            method == "GET" && posts.matches(path) -> {
                val id = posts.find(path)!!.groupValues[1]
                val cursorPedido = url.queryParameter("cursor")
                // Cursor fora do formato pN responde 404, como no iOS (D-32); sem cursor = página 1.
                val page = if (cursorPedido == null) "1" else cursor.find(cursorPedido)?.groupValues?.get(1)
                if (page == null) FixtureResponse.NotFound else FixtureResponse.Json("posts_${id}_p$page.json")
            }
            (method == "POST" || method == "DELETE") && seguir.matches(path) -> FixtureResponse.NoContent
            else -> FixtureResponse.NotFound
        }
    }

    /** A rota da seção Dinheiro (para a variante `falha_1`). */
    fun isDinheiro(method: String, url: HttpUrl): Boolean =
        method == "GET" && dinheiro.matches(url.encodedPath.trimEnd('/'))
}
