package dev.monitorcidadao.core.routing

import dev.monitorcidadao.domain.Casa
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 03-explorar.md § Navegação e deep link. */
class ExplorarDeepLinkTest {
    @Test
    fun `explorar so seleciona a aba`() {
        assertEquals(DeepLink(Tab.Explorar, emptyList()), DeepLinkParser.parse("monitorcidadao://explorar"))
        assertEquals(DeepLink(Tab.Explorar, emptyList()), DeepLinkParser.parse("monitorcidadao://explorar/"))
    }

    @Test
    fun `bancada empilha a lista completa na aba Explorar`() {
        assertEquals(
            DeepLink(Tab.Explorar, listOf(Route.Bancada("PB", Casa.Camara))),
            DeepLinkParser.parse("monitorcidadao://explorar/bancada/PB/camara"),
        )
        assertEquals(
            DeepLink(Tab.Explorar, listOf(Route.Bancada("PE", Casa.Senado))),
            DeepLinkParser.parse("monitorcidadao://explorar/bancada/PE/senado"),
        )
    }

    @Test
    fun `UF ou casa invalida so seleciona a aba`() {
        val soAba = DeepLink(Tab.Explorar, emptyList())
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://explorar/bancada/XX/camara"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://explorar/bancada/pb/camara")) // UF em maiúsculas
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://explorar/bancada/PB/assembleia"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://explorar/bancada/PB"))
        assertEquals(soAba, DeepLinkParser.parse("monitorcidadao://explorar/qualquer"))
    }

    @Test
    fun `rotas novas no Router seguem o dedupe do topo (D-10)`() {
        val router = Router(Route.Explorar)
        router.push(Route.Bancada("PB", Casa.Camara))
        router.push(Route.Bancada("PB", Casa.Camara))
        router.push(Route.EmBreve("Saúde"))
        router.push(Route.EmBreve("Saúde"))
        assertEquals(
            listOf(Route.Explorar, Route.Bancada("PB", Casa.Camara), Route.EmBreve("Saúde")),
            router.backStack.toList(),
        )
    }
}
