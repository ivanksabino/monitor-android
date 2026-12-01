package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.core.storage.PreferencesStore
import dev.monitorcidadao.domain.repository.DadosDoAparelho

/**
 * "Apagar dados deste aparelho" (05-voce.md, D-37): cache do banco ([apagarCache]: perfis, posts, dinheiro, bancada,
 * conteúdo), preferências (UF do Explorar, avisos, modo dados, tema → automático; as chaves de Debug ficam) e imagens
 * em cache ([apagarImagens]). Quem você segue, a fila de envio e a marca de importação não mudam.
 */
class DadosDoAparelhoNoApp(
    private val apagarCache: suspend () -> Unit,
    private val preferences: PreferencesStore,
    private val apagarImagens: suspend () -> Unit,
) : DadosDoAparelho {
    override suspend fun apagar() {
        apagarCache()
        preferences.limpar(manter = AppPreferences::ehDeDebug)
        apagarImagens()
    }
}
