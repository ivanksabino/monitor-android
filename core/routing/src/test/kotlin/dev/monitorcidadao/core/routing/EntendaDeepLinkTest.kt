package dev.monitorcidadao.core.routing

import dev.monitorcidadao.domain.Esfera
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 04-entenda.md § Navegação e deep link. */
class EntendaDeepLinkTest {
    private val soAba = DeepLink(Tab.Entenda, emptyList())

    @Test
    fun `entenda so seleciona a aba`() {
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/"))
    }

    @Test
    fun `entenda com esfera seleciona a aba e pede a esfera`() {
        Esfera.entries.forEach { e ->
            assertEquals(DeepLink(Tab.Entenda, emptyList(), e), DeepLinkParser.parse("monitorcidadao://entenda/${e.valorApi}"))
        }
    }

    @Test
    fun `leitura empilha a pagina na aba Entenda`() {
        assertEquals(
            DeepLink(Tab.Entenda, listOf(Route.Leitura("quem-resolve"))),
            DeepLinkParser.parse("monitorcidadao://entenda/leitura/quem-resolve"),
        )
    }

    @Test
    fun `esfera ou leitura invalida so seleciona a aba`() {
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/distrital"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/Federal"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/leitura"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/leitura/a.b"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/leitura/x/y"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://entenda/federal/x"))
    }

    @Test
    fun `leitura segue o dedupe do topo (D-10)`() {
        val router = Router(Route.Entenda)
        router.push(Route.Leitura("lei-de-acesso"))
        router.push(Route.Leitura("lei-de-acesso"))
        assertEquals(listOf(Route.Entenda, Route.Leitura("lei-de-acesso")), router.backStack.toList())
    }
}
