package dev.monitorcidadao.core.network.fixture

import okhttp3.HttpUrl
import java.text.Normalizer

/** O que a fixture responde para uma rota do contrato (api.md). */
sealed interface FixtureResponse {
    /**
     * [alternativa]: arquivo servido quando [file] não existe (variantes `vazio` e `parcial` da seção Dinheiro, `busca__vazio.json`).
     * [corpoSeAusente]: JSON servido quando nenhum dos dois existe (bancada de UF sem arquivo, api.md § Explorar).
     */
    data class Json(val file: String, val alternativa: String? = null, val corpoSeAusente: String? = null) : FixtureResponse
    data object NoContent : FixtureResponse
    data object NotFound : FixtureResponse

    /** Erro do contrato (`{ "erro": { "codigo", "mensagem" } }`), ex.: `400 parametro_invalido`. */
    data class Erro(val status: Int, val codigo: String, val mensagem: String) : FixtureResponse
}

/**
 * Variante da rota `GET /v1/pessoas/{id}/dinheiro` (chave de Debug `fixtures_dinheiro`, D-31), mesmos valores do iOS.
 */
enum class VarianteDinheiro(val chave: String) {
    /** Serve `dinheiro_{id}_vazio.json` (se não existir, o arquivo normal). */
    Vazio("vazio"),

    /** Serve `dinheiro_{id}_parcial.json` (se não existir, o arquivo normal): sem `emendas` e com CPF (D-41, D-42). */
    Parcial("parcial"),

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
    private val ufs = setOf(
        "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA",
        "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO",
    )
    private val casas = setOf("camara", "senado")
    private val termoSeguro = Regex("^[a-z0-9_-]+$")
    private val leitura = Regex("^/v1/entenda/leituras/([A-Za-z0-9_-]+)$")

    /** Arquivo da busca sem resultado (api.md § Explorar). */
    const val BUSCA_VAZIA = "busca__vazio.json"

    fun route(method: String, url: HttpUrl, varianteDinheiro: VarianteDinheiro? = null): FixtureResponse {
        val path = url.encodedPath.trimEnd('/').ifEmpty { "/" }
        return when {
            method == "GET" && dinheiro.matches(path) -> {
                val id = dinheiro.find(path)!!.groupValues[1]
                when (varianteDinheiro) {
                    VarianteDinheiro.Vazio, VarianteDinheiro.Parcial ->
                        FixtureResponse.Json("dinheiro_${id}_${varianteDinheiro.chave}.json", alternativa = "dinheiro_$id.json")
                    VarianteDinheiro.Falha1, null -> FixtureResponse.Json("dinheiro_$id.json")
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
            method == "GET" && path == "/v1/bancada" -> bancada(url)
            method == "GET" && path == "/v1/busca" -> busca(url.queryParameter("q"))
            // Entenda (api.md § Entenda): id fora de letras, dígitos, `-` e `_` não casa e cai no 404.
            method == "GET" && path == "/v1/entenda" -> FixtureResponse.Json("entenda.json")
            method == "GET" && leitura.matches(path) -> FixtureResponse.Json("leitura_${leitura.find(path)!!.groupValues[1]}.json")
            else -> FixtureResponse.NotFound
        }
    }

    /**
     * `bancada_{UF}_{casa}_{pN}.json` (sem cursor = `p1`). UF ou casa inválida → `400`; UF sem arquivo → bancada
     * vazia (`total: 0`) na primeira página; cursor fora de `pN` ou página que não existe → `404`.
     */
    private fun bancada(url: HttpUrl): FixtureResponse {
        val uf = url.queryParameter("uf")
        val casa = url.queryParameter("casa")
        if (uf !in ufs || casa !in casas) {
            return FixtureResponse.Erro(400, "parametro_invalido", "UF ou casa inválida.")
        }
        val cursorPedido = url.queryParameter("cursor")
        val page = if (cursorPedido == null) "1" else cursor.find(cursorPedido)?.groupValues?.get(1)
            ?: return FixtureResponse.NotFound
        return FixtureResponse.Json(
            file = "bancada_${uf}_${casa}_p$page.json",
            corpoSeAusente = if (page == "1") bancadaVazia(uf!!, casa!!) else null,
        )
    }

    private fun bancadaVazia(uf: String, casa: String) =
        """{"uf":"$uf","casa":"$casa","total":0,"itens":[],"proximo_cursor":null}"""

    /** `q` com menos de 2 caracteres → `400`; senão `busca_{termo normalizado}.json` ou [BUSCA_VAZIA]. */
    private fun busca(q: String?): FixtureResponse {
        if (q == null || q.trim().length < 2) {
            return FixtureResponse.Erro(400, "parametro_invalido", "O termo precisa de pelo menos 2 caracteres.")
        }
        val termo = normalizarTermo(q)
        // Termo que não cabe num nome de arquivo (barra, ponto…) não tem fixture: busca vazia.
        if (!termoSeguro.matches(termo)) return FixtureResponse.Json(BUSCA_VAZIA)
        return FixtureResponse.Json("busca_$termo.json", alternativa = BUSCA_VAZIA)
    }

    /** Minúsculas, sem acento, espaços → `_` ("Lúcia  Farias" → `lucia_farias`). Mesma regra do iOS (api.md). */
    fun normalizarTermo(q: String): String =
        Normalizer.normalize(q.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\s+"), "_")

    /** A rota da seção Dinheiro (para a variante `falha_1`). */
    fun isDinheiro(method: String, url: HttpUrl): Boolean =
        method == "GET" && dinheiro.matches(url.encodedPath.trimEnd('/'))
}
