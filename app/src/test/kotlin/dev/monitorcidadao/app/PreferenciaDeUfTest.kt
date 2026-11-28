package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.core.storage.PreferenceKey
import dev.monitorcidadao.core.storage.PreferencesStore
import dev.monitorcidadao.domain.UF
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferenciaDeUfTest {
    /** Preferências em memória (o DataStore real tem teste próprio no :core:storage). */
    private class MemoriaPreferences : PreferencesStore {
        val valores = MutableStateFlow<Map<String, Any?>>(emptyMap())

        @Suppress("UNCHECKED_CAST")
        override fun <T> observe(key: PreferenceKey<T>): Flow<T> = valores.map { (it[key.name] as T?) ?: key.default }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: PreferenceKey<T>): T = (valores.value[key.name] as T?) ?: key.default
        override suspend fun <T> set(key: PreferenceKey<T>, value: T) {
            valores.value = valores.value + (key.name to value)
        }
        override suspend fun remove(key: PreferenceKey<*>) {
            valores.value = valores.value - key.name
        }
    }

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
