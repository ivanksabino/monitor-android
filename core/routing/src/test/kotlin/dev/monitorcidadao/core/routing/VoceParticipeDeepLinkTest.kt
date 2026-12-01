package dev.monitorcidadao.core.routing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 05-voce.md e 06-participe.md § Navegação e deep link: só selecionam a aba. */
class VoceParticipeDeepLinkTest {
    @Test
    fun `voce seleciona a aba Voce na raiz`() {
        val voce = DeepLink(Tab.Voce, emptyList())
        assertEquals(voce, DeepLinkParser.parse("monitorcidadao://voce"))
        assertEquals(voce, DeepLinkParser.parse("monitorcidadao://voce/"))
        assertEquals(voce, DeepLinkParser.parse("monitorcidadao://voce/tema"))
    }

    @Test
    fun `participe seleciona a aba Participe na raiz`() {
        val participe = DeepLink(Tab.Participe, emptyList())
        assertEquals(participe, DeepLinkParser.parse("monitorcidadao://participe"))
        assertEquals(participe, DeepLinkParser.parse("monitorcidadao://participe/consulta/1"))
    }
}
