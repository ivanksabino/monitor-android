package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 05-voce.md / D-37: preferências da aba Você nas chaves do contrato e o "Apagar dados deste aparelho". */
@OptIn(ExperimentalCoroutinesApi::class)
class VocePreferenciasTest {
    @Test
    fun `le e grava nas chaves notif_, modo_dados e tema, com os padroes de fabrica`() = runTest(UnconfinedTestDispatcher()) {
        val store = MemoriaPreferences()
        val repo = PreferenciasNasPreferencias(store, backgroundScope)
        assertEquals(PreferenciasDoAparelho(), repo.preferencias.value)

        repo.salvarNotificacao(Notificacao.Gastos, false)
        repo.salvarNotificacao(Notificacao.Resumo, true)
        repo.salvarModoDados(true)
        repo.salvarTema(Tema.Escuro)

        assertEquals(
            mapOf("notif_gastos" to false, "notif_resumo" to true, "modo_dados" to true, "tema" to "escuro"),
            store.valores.value,
        )
        val p = repo.preferencias.first { it.tema == Tema.Escuro }
        assertTrue(p.notificacao(Notificacao.Votos))
        assertFalse(p.notificacao(Notificacao.Gastos))
        assertTrue(p.notificacao(Notificacao.Resumo))
        assertTrue(p.modoDados)
    }

    @Test
    fun `tema salvo com valor desconhecido volta ao automatico`() = runTest(UnconfinedTestDispatcher()) {
        val store = MemoriaPreferences().apply { valores.value = mapOf("tema" to "sepia", "modo_dados" to true) }
        val repo = PreferenciasNasPreferencias(store, backgroundScope)
        assertEquals(PreferenciasDoAparelho(modoDados = true, tema = Tema.Auto), repo.preferencias.value)
    }

    @Test
    fun `apagar limpa cache, preferencias e imagens, guarda as chaves de Debug e o tema volta ao automatico`() = runTest(UnconfinedTestDispatcher()) {
        val store = MemoriaPreferences().apply {
            valores.value = mapOf(
                "explorar_uf" to "PE", "tema" to "escuro", "notif_votos" to false, "modo_dados" to true,
                "fixtures_dinheiro" to "vazio", "ff_alertas" to false,
            )
        }
        val repo = PreferenciasNasPreferencias(store, backgroundScope)
        val passos = mutableListOf<String>()
        val dados = DadosDoAparelhoNoApp(apagarCache = { passos += "cache" }, preferences = store, apagarImagens = { passos += "imagens" })

        dados.apagar()

        assertEquals(listOf("cache", "imagens"), passos)
        assertEquals(mapOf("fixtures_dinheiro" to "vazio", "ff_alertas" to false), store.valores.value)
        assertEquals(PreferenciasDoAparelho(), repo.preferencias.value)
        assertEquals("", store.get(AppPreferences.explorarUf))
    }
}
