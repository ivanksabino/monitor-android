package dev.monitorcidadao.app

import dev.monitorcidadao.core.featureflags.FeatureFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Mesmas chaves dos argumentos de launch do iOS (D-21), por `--es` (string) ou `--ez`/`--ei` (tipado). */
class ExtrasDeDebugTest {
    @Test
    fun `le as chaves do iOS como string`() {
        val extras = ExtrasDeDebug.de(
            mapOf(
                "fixtures_falha" to "true",
                "fixtures_latencia_ms" to "0",
                "fixtures" to "NO",
                "ff_alertas" to "false",
                "ff_perfil_em_numeros" to "1",
            ),
        )
        assertEquals(
            ExtrasDeDebug(
                fixtures = false,
                fixturesFalha = true,
                fixturesLatenciaMs = 0,
                flags = mapOf(FeatureFlag.Alertas to false, FeatureFlag.PerfilEmNumeros to true),
            ),
            extras,
        )
    }

    @Test
    fun `le valores tipados e ignora o que nao reconhece`() {
        val extras = ExtrasDeDebug.de(
            mapOf(
                "fixtures_falha" to true,
                "fixtures_latencia_ms" to 250,
                "ff_explicacao_do_post" to false,
                "ff_nao_existe" to false,
                "ff_alertas" to "talvez",
                "outra_coisa" to "x",
            ),
        )
        assertEquals(
            ExtrasDeDebug(fixturesFalha = true, fixturesLatenciaMs = 250, flags = mapOf(FeatureFlag.ExplicacaoDoPost to false)),
            extras,
        )
    }

    /** D-31: `--es fixtures_dinheiro vazio|parcial|falha_1` e `--ez ff_mostraDinheiro false`, como no iOS. */
    @Test
    fun `le a variante da secao Dinheiro e a flag mostraDinheiro`() {
        assertEquals(
            ExtrasDeDebug(fixturesDinheiro = "vazio", flags = mapOf(FeatureFlag.MostraDinheiro to false)),
            ExtrasDeDebug.de(mapOf("fixtures_dinheiro" to "vazio", "ff_mostraDinheiro" to false)),
        )
        assertEquals(ExtrasDeDebug(fixturesDinheiro = "parcial"), ExtrasDeDebug.de(mapOf("fixtures_dinheiro" to "parcial")))
        assertEquals(ExtrasDeDebug(fixturesDinheiro = "falha_1"), ExtrasDeDebug.de(mapOf("fixtures_dinheiro" to " FALHA_1 ")))
        assertTrue(ExtrasDeDebug.de(mapOf("fixtures_dinheiro" to "outra")).vazio)
    }

    /** D-40: `--es api_base http://10.0.2.2:8080`. */
    @Test
    fun `le a URL da API real e ignora vazio ou outro tipo`() {
        assertEquals(ExtrasDeDebug(apiBase = "http://10.0.2.2:8080"), ExtrasDeDebug.de(mapOf("api_base" to " http://10.0.2.2:8080 ")))
        assertTrue(ExtrasDeDebug.de(mapOf("api_base" to " ")).vazio)
        assertTrue(ExtrasDeDebug.de(mapOf("api_base" to 8080)).vazio)
    }

    @Test
    fun `sem extras nada muda`() {
        assertTrue(ExtrasDeDebug.de(emptyMap()).vazio)
        assertTrue(ExtrasDeDebug.de(null as android.os.Bundle?).vazio)
    }
}
