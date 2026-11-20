package dev.monitorcidadao.core.featureflags

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Flags conhecidas, com chave estável e valor padrão. Mesmas chaves do iOS (`FeatureFlag`, D-02);
 * em Debug, a chave também vira o extra `ff_<chave>` da automação (D-21).
 */
enum class FeatureFlag(val key: String, val default: Boolean) {
    /** Link "Ver explicação" nos posts. */
    ExplicacaoDoPost("explicacao_do_post", true),

    /** Botão Alertas no Perfil. */
    Alertas("alertas", true),

    /** Segmento "Em números" no Perfil. */
    PerfilEmNumeros("perfil_em_numeros", true),

    /**
     * Seção Dinheiro do Perfil (telas/02-dinheiro.md). Desligada = chip Dinheiro em "Em breve".
     * Chave literal do contrato, igual à do iOS (D-31): extra `--ez ff_mostraDinheiro false`.
     */
    MostraDinheiro("mostraDinheiro", true),
    ;

    companion object {
        fun fromKey(key: String): FeatureFlag? = entries.firstOrNull { it.key == key }
    }
}

interface FeatureFlags {
    fun isEnabled(flag: FeatureFlag): Boolean
    fun observe(flag: FeatureFlag): Flow<Boolean>
}

/** Provedor local (padrões + sobrescritas em memória). Um provedor remoto entra atrás da mesma interface. */
class LocalFeatureFlags(overrides: Map<FeatureFlag, Boolean> = emptyMap()) : FeatureFlags {
    private val values = MutableStateFlow(overrides)

    override fun isEnabled(flag: FeatureFlag): Boolean = values.value[flag] ?: flag.default

    override fun observe(flag: FeatureFlag): Flow<Boolean> =
        values.map { it[flag] ?: flag.default }.distinctUntilChanged()

    fun set(flag: FeatureFlag, enabled: Boolean) = values.update { it + (flag to enabled) }

    fun reset(flag: FeatureFlag) = values.update { it - flag }
}
