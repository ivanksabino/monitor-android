package dev.monitorcidadao.core.featureflags

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocalFeatureFlagsTest {
    @Test
    fun `usa padrao, aceita sobrescrita e volta ao padrao`() = runTest {
        val flags = LocalFeatureFlags()
        flags.observe(FeatureFlag.Alertas).test {
            assertTrue(awaitItem())
            flags.set(FeatureFlag.Alertas, false)
            assertFalse(awaitItem())
            assertFalse(flags.isEnabled(FeatureFlag.Alertas))
            flags.set(FeatureFlag.PerfilEmNumeros, false) // outra flag não emite aqui
            flags.reset(FeatureFlag.Alertas)
            assertTrue(awaitItem())
        }
    }

    /** Mesmas chaves e padrões do iOS (D-02). */
    @Test
    fun `catalogo igual ao do iOS`() {
        assertEquals(
            listOf("explicacao_do_post" to true, "alertas" to true, "perfil_em_numeros" to true, "mostraDinheiro" to true),
            FeatureFlag.entries.map { it.key to it.default },
        )
        assertEquals(FeatureFlag.Alertas, FeatureFlag.fromKey("alertas"))
        assertNull(FeatureFlag.fromKey("nao_existe"))
        // D-31: chave literal do contrato (camelCase), como no iOS.
        assertEquals(FeatureFlag.MostraDinheiro, FeatureFlag.fromKey("mostraDinheiro"))
    }
}
