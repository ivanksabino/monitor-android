package dev.monitorcidadao.feature.participe

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.monitorcidadao.core.designsystem.MonitorTheme
import dev.monitorcidadao.core.designsystem.a11y.A11yAnnouncer
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Action
import dev.monitorcidadao.feature.participe.ParticipeViewModel.Destino
import dev.monitorcidadao.feature.participe.a11y.noDeAcessibilidade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 06-participe.md § Critério de pronto: h1 + 2 h2, links com o texto primeiro e "Abre fora do app" no fim, ícones fora. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h4000dp")
class ParticipeScreenA11yTest {
    @get:Rule
    val rule = createComposeRule()

    private val acoes = mutableListOf<Action>()

    private fun setContent(fontScale: Float = 1f, escuro: Boolean = false) = rule.setContent {
        MonitorTheme(darkTheme = escuro, reduceMotion = true, screenReaderEnabled = false, announcer = A11yAnnouncer.None) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                Box(Modifier.semantics { testTagsAsResourceId = true }) { ParticipeScreen({ acoes += it }) }
            }
        }
    }

    private fun SemanticsNode.falado(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text

    private fun no(tag: String, nome: String, classe: String? = null) {
        val no = rule.noDeAcessibilidade(tag)
        assertEquals("resource-id de $tag", tag, no.viewIdResourceName)
        assertEquals("nome de $tag", nome, no.contentDescription?.toString() ?: no.text?.toString())
        assertEquals("$tag sem filhos falsos", 0, no.childCount)
        classe?.let { assertEquals("papel de $tag", it, no.className?.toString()) }
    }

    @Test
    fun `h1 Participe e dois h2, o do card Em breve e Mais jeitos de agir`() {
        setContent()
        assertEquals(
            listOf("Participe", "Consultas sobre os projetos", "Mais jeitos de agir"),
            rule.onAllNodes(isHeading()).fetchSemanticsNodes().map { it.falado() },
        )
        no(ParticipeTags.TITULO, "Participe")
        no(ParticipeTags.EM_BREVE, "Consultas sobre os projetos")
    }

    @Test
    fun `card Em breve tem um elemento por paragrafo e o chip fica fora da arvore`() {
        setContent()
        val textos = rule.onAllNodes(SemanticsMatcher("texto") { it.falado() != null }).fetchSemanticsNodes().map { it.falado() }
        assertTrue(textos.contains("Sua opinião conta. A gente mostra para onde ela vai."))
        assertTrue(textos.any { it!!.startsWith("Aqui você vai poder dizer o que acha dos projetos") })
        assertTrue(textos.contains("Opinião, não pesquisa: sem valor estatístico. Não é plebiscito oficial."))
        assertTrue("chip decorativo", textos.none { it.equals("Em breve", ignoreCase = true) })
    }

    @Test
    fun `links com o texto visivel primeiro e Abre fora do app no fim (D-33), botao de 64 dp`() {
        setContent()
        no(
            ParticipeTags.link(Destino.CamaraEnquete),
            "Opinar na enquete oficial da Câmara. Cada projeto tem a sua, no site da Câmara. Abre fora do app",
            "android.widget.Button",
        )
        no(
            ParticipeTags.link(Destino.SenadoECidadania),
            "Propor uma ideia de lei. No e-Cidadania do Senado; com 20 mil apoios, vira sugestão. Abre fora do app",
            "android.widget.Button",
        )
        rule.onNodeWithTag(ParticipeTags.link(Destino.CamaraEnquete)).assertHeightIsAtLeast(64.dp).performClick()
        rule.onNodeWithTag(ParticipeTags.link(Destino.SenadoECidadania)).assertHeightIsAtLeast(64.dp).performClick()
        assertEquals(listOf(Action.TocouLink(Destino.CamaraEnquete), Action.TocouLink(Destino.SenadoECidadania)), acoes)
    }

    @Test
    fun `fonte 200 por cento e escuro sem sair da largura`() {
        setContent(fontScale = 2f, escuro = true)
        val largura = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        listOf(ParticipeTags.TITULO, ParticipeTags.EM_BREVE, ParticipeTags.link(Destino.CamaraEnquete), ParticipeTags.link(Destino.SenadoECidadania))
            .forEach { tag ->
                val b = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                assertTrue("$tag dentro da largura ($b, $largura)", b.left >= 0f && b.right <= largura + 0.5f)
            }
        // A linha cresce com o texto (sem corte): passa dos 64 dp mínimos.
        rule.onNodeWithTag(ParticipeTags.link(Destino.SenadoECidadania)).assertHeightIsAtLeast(80.dp)
    }
}
