package dev.monitorcidadao.app

import android.os.Bundle
import dev.monitorcidadao.core.featureflags.FeatureFlag

/**
 * Controles de automação (D-21), as mesmas chaves dos argumentos de launch do iOS. Só o build Debug
 * aplica (a `MainActivity` confere `BuildConfig.DEBUG`):
 * - `fixtures_falha` (`--ez fixtures_falha true`): toda chamada das fixtures responde 503;
 * - `fixtures_latencia_ms` (`--es`/`--ei fixtures_latencia_ms 0`): latência fixa em vez de 400–900 ms;
 * - `fixtures` (`--ez fixtures false`): desliga as fixtures (vai à rede de verdade);
 * - `fixtures_dinheiro` (`--es fixtures_dinheiro vazio|parcial|falha_1`): variante da rota da seção Dinheiro (D-31);
 * - `api_base` (`--es api_base http://10.0.2.2:8080`): as rotas vão para essa URL em vez das fixtures (D-40);
 * - `ff_<flag>` (`--ez ff_alertas false`): sobrescreve a feature flag de chave `<flag>`.
 *
 * Booleano aceita `true/false`, `yes/no` e `1/0` (como string ou valor tipado).
 */
internal data class ExtrasDeDebug(
    val fixtures: Boolean? = null,
    val fixturesFalha: Boolean? = null,
    val fixturesLatenciaMs: Long? = null,
    /** `vazio` | `parcial` | `falha_1` (outro valor é ignorado). Texto, para o `:app` não depender das fixtures no Release. */
    val fixturesDinheiro: String? = null,
    /** URL da API real; quem valida é o `BuildNetwork` do Debug. */
    val apiBase: String? = null,
    val flags: Map<FeatureFlag, Boolean> = emptyMap(),
) {
    val vazio: Boolean get() = this == ExtrasDeDebug()

    companion object {
        const val FIXTURES = "fixtures"
        const val FIXTURES_FALHA = "fixtures_falha"
        const val FIXTURES_LATENCIA_MS = "fixtures_latencia_ms"
        const val FIXTURES_DINHEIRO = "fixtures_dinheiro"
        private val VALORES_DINHEIRO = setOf("vazio", "parcial", "falha_1")
        const val API_BASE = "api_base"
        const val PREFIXO_FLAG = "ff_"

        fun de(extras: Bundle?): ExtrasDeDebug {
            if (extras == null) return ExtrasDeDebug()
            @Suppress("DEPRECATION")
            return de(extras.keySet().associateWith { extras.get(it) })
        }

        fun de(valores: Map<String, Any?>): ExtrasDeDebug = ExtrasDeDebug(
            fixtures = booleano(valores[FIXTURES]),
            fixturesFalha = booleano(valores[FIXTURES_FALHA]),
            fixturesLatenciaMs = inteiro(valores[FIXTURES_LATENCIA_MS])?.coerceAtLeast(0),
            fixturesDinheiro = (valores[FIXTURES_DINHEIRO] as? String)?.trim()?.lowercase()?.takeIf { it in VALORES_DINHEIRO },
            apiBase = (valores[API_BASE] as? String)?.trim()?.takeIf { it.isNotEmpty() },
            flags = valores.mapNotNull { (chave, valor) ->
                if (!chave.startsWith(PREFIXO_FLAG)) return@mapNotNull null
                val flag = FeatureFlag.fromKey(chave.removePrefix(PREFIXO_FLAG)) ?: return@mapNotNull null
                booleano(valor)?.let { flag to it }
            }.toMap(),
        )

        private fun booleano(valor: Any?): Boolean? = when (valor) {
            is Boolean -> valor
            is Number -> valor.toLong() != 0L
            is String -> when (valor.trim().lowercase()) {
                "true", "yes", "1" -> true
                "false", "no", "0" -> false
                else -> null
            }
            else -> null
        }

        private fun inteiro(valor: Any?): Long? = when (valor) {
            is Number -> valor.toLong()
            is String -> valor.trim().toDoubleOrNull()?.toLong()
            else -> null
        }
    }
}
