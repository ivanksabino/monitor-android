package dev.monitorcidadao.app

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Os deep links do contrato chegam à MainActivity pelo intent filter do manifest (não só pelo parser). */
@RunWith(RobolectricTestRunner::class)
class DeepLinkManifestTest {
    private fun abreNoApp(uri: String): Boolean {
        val app = RuntimeEnvironment.getApplication()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app.packageName)
        return app.packageManager.queryIntentActivities(intent, 0).any { it.activityInfo.name == MainActivity::class.java.name }
    }

    @Test
    fun `links do Perfil, do Post, do Explorar, do Entenda, do Participe e da Voce abrem a MainActivity`() {
        listOf(
            "monitorcidadao://perfil/cam-1001",
            "monitorcidadao://perfil/cam-1001/dinheiro",
            "monitorcidadao://post/post-9001",
            "monitorcidadao://explorar",
            "monitorcidadao://explorar/bancada/PB/camara",
            "monitorcidadao://entenda",
            "monitorcidadao://entenda/estadual",
            "monitorcidadao://entenda/leitura/quem-resolve",
            "monitorcidadao://participe",
            "monitorcidadao://voce",
        ).forEach { assertTrue(it, abreNoApp(it)) }
    }

    @Test
    fun `host desconhecido nao abre o app`() {
        assertEquals(false, abreNoApp("monitorcidadao://desconhecido/1"))
    }
}
