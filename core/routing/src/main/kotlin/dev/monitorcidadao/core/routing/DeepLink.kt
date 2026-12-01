package dev.monitorcidadao.core.routing

import dev.monitorcidadao.domain.Casa
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.PessoaId
import dev.monitorcidadao.domain.PostId
import dev.monitorcidadao.domain.UF
import java.net.URI

/**
 * Deep link resolvido: em qual aba abrir e o que empilhar acima da raiz dela. [esfera]: esfera do Entenda pedida
 * pelo link (`entenda/{esfera}`); o app a grava na sessão.
 */
data class DeepLink(val tab: Tab, val stack: List<Route>, val esfera: Esfera? = null)

/**
 * Mesmos links do iOS:
 * - `monitorcidadao://perfil/{id}` → aba Início com `[Route.Perfil(id)]`;
 * - `monitorcidadao://perfil/{id}/dinheiro` → aba Início com `[Route.Perfil(id, PerfilSecao.Dinheiro)]`;
 *   seção desconhecida (`/perfil/{id}/xyz`) abre o Perfil em Posts;
 * - `monitorcidadao://post/{id}` → aba Início com `[Route.Post(id)]`;
 * - `monitorcidadao://explorar` → seleciona a aba Explorar (na raiz dela);
 * - `monitorcidadao://explorar/bancada/{uf}/{casa}` → aba Explorar com `[Route.Bancada(uf, casa)]`. UF em
 *   maiúsculas e casa `camara` | `senado`; qualquer outra coisa depois de `explorar` só seleciona a aba
 *   (03-explorar.md § Navegação e deep link);
 * - `monitorcidadao://entenda` → seleciona a aba Entenda;
 * - `monitorcidadao://entenda/{federal|estadual|municipal}` → aba Entenda com a esfera escolhida;
 * - `monitorcidadao://entenda/leitura/{id}` → aba Entenda com `[Route.Leitura(id)]`. Id só com letras, dígitos, `-` e
 *   `_`; qualquer outra coisa depois de `entenda` só seleciona a aba (04-entenda.md § Navegação e deep link);
 * - `monitorcidadao://participe` → seleciona a aba Participe (06-participe.md);
 * - `monitorcidadao://voce` → seleciona a aba Você (05-voce.md). Nas duas, o que vier depois é ignorado (só a aba).
 */
object DeepLinkParser {
    const val SCHEME = "monitorcidadao"

    fun parse(uri: String): DeepLink? {
        val parsed = runCatching { URI(uri) }.getOrNull() ?: return null
        if (!parsed.scheme.equals(SCHEME, ignoreCase = true)) return null
        val segments = listOfNotNull(parsed.host) +
            parsed.path.orEmpty().split('/').filter { it.isNotBlank() }
        if (segments.firstOrNull() == "explorar") return explorar(segments.drop(1))
        if (segments.firstOrNull() == "entenda") return entenda(segments.drop(1))
        if (segments.firstOrNull() == "participe") return DeepLink(Tab.Participe, emptyList())
        if (segments.firstOrNull() == "voce") return DeepLink(Tab.Voce, emptyList())
        if (segments.size !in 2..3) return null
        val id = segments[1]
        return when {
            segments[0] == "perfil" -> {
                val secao = segments.getOrNull(2)?.let(PerfilSecao::de) ?: PerfilSecao.Posts
                DeepLink(Tab.Inicio, listOf(Route.Perfil(PessoaId(id), secao)))
            }
            segments[0] == "post" && segments.size == 2 -> DeepLink(Tab.Inicio, listOf(Route.Post(PostId(id))))
            else -> null
        }
    }

    private fun explorar(resto: List<String>): DeepLink {
        val bancada = resto.takeIf { it.size == 3 && it[0] == "bancada" }?.let { (_, sigla, casa) ->
            val uf = UF.from(sigla) ?: return@let null
            val c = Casa.entries.firstOrNull { it.valorApi == casa } ?: return@let null
            Route.Bancada(uf.sigla, c)
        }
        return DeepLink(Tab.Explorar, listOfNotNull(bancada))
    }

    private val idSeguro = Regex("^[A-Za-z0-9_-]+$")

    private fun entenda(resto: List<String>): DeepLink = when {
        resto.size == 1 -> DeepLink(Tab.Entenda, emptyList(), esfera = Esfera.de(resto[0]))
        resto.size == 2 && resto[0] == "leitura" && idSeguro.matches(resto[1]) ->
            DeepLink(Tab.Entenda, listOf(Route.Leitura(resto[1])))
        else -> DeepLink(Tab.Entenda, emptyList())
    }
}
