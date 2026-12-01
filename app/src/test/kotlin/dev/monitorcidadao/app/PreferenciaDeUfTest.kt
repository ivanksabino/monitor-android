package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.domain.UF
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferenciaDeUfTest {
    @Test
    fun `sem escolha devolve nulo, e salva a sigla na chave explorar_uf`() = runTest {
        val prefs = MemoriaPreferences()
        val uf = PreferenciaDeUfNasPreferencias(prefs)
        assertNull(uf.ufSalva())

        uf.salvar(UF.PE)

        assertEquals(UF.PE, uf.ufSalva())
        assertEquals("explorar_uf", AppPreferences.explorarUf.name)
        assertEquals("PE", prefs.valores.value["explorar_uf"])
    }

    @Test
    fun `sigla salva invalida conta como nao escolhida`() = runTest {
        val prefs = MemoriaPreferences().apply { valores.value = mapOf("explorar_uf" to "XX") }
        assertNull(PreferenciaDeUfNasPreferencias(prefs).ufSalva())
    }
}
