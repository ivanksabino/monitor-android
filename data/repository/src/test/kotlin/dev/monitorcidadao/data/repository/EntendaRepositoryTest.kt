package dev.monitorcidadao.data.repository

import dev.monitorcidadao.core.database.MonitorDatabase
import dev.monitorcidadao.core.database.entity.ConteudoEntity
import dev.monitorcidadao.domain.AppError
import dev.monitorcidadao.domain.AppException
import dev.monitorcidadao.domain.BlocoLeitura
import dev.monitorcidadao.domain.DestinoEntenda
import dev.monitorcidadao.domain.Esfera
import dev.monitorcidadao.domain.Poder
import dev.monitorcidadao.domain.TipoBlocoEntenda
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** [DefaultEntendaRepository] com Room real (em memória) + MockWebServer com as fixtures do contrato. */
@RunWith(RobolectricTestRunner::class)
class EntendaRepositoryTest {
    private val server = MockWebServer()
    private val rotas = FixtureDispatcher()
    private lateinit var db: MonitorDatabase
    private var agora = 1_000_000_000L
    private lateinit var repo: DefaultEntendaRepository

    @Before
    fun setUp() {
        server.dispatcher = rotas
        server.start()
        db = MonitorDatabase.inMemory(RuntimeEnvironment.getApplication())
        repo = DefaultEntendaRepository(server.httpClient(), db.conteudoDao(), relogio = { agora })
    }

    @After
    fun tearDown() {
        db.close()
        server.close()
    }

    @Test
    fun `revalidar traz o Entenda da fixture e grava na tabela conteudo pela rota`() = runTest {
        assertNull(repo.entendaSalvo())

        val e = repo.revalidarEntenda()

        assertEquals(listOf(Esfera.Federal, Esfera.Estadual, Esfera.Municipal), e.esferas.map { it.esfera })
        val federal = e.esfera(Esfera.Federal)!!
        assertEquals("Brasil", federal.onde)
        assertEquals(listOf(Poder.Executivo, Poder.Legislativo, Poder.Judiciario), federal.poderes.map { it.poder })
        assertEquals(DestinoEntenda.Explorar, federal.poderes[1].link?.destino)
        assertEquals("Ver a bancada do seu estado", federal.poderes[1].link?.texto)
        assertNull(e.esfera(Esfera.Estadual)!!.onde)
        val judiciario = e.esfera(Esfera.Municipal)!!.poderes[2]
        assertFalse(judiciario.existe)
        assertEquals(listOf(TipoBlocoEntenda.Faz, TipoBlocoEntenda.VocePode), judiciario.blocos.map { it.tipo })
        assertEquals(3, e.leituras.size)
        assertEquals(e, repo.entendaSalvo())
        assertNotNull(db.conteudoDao().ler("/v1/entenda"))
        assertEquals(listOf("GET /v1/entenda"), rotas.pedidos)
    }

    @Test
    fun `cache vale por 7 dias e depois conta como ausente`() = runTest {
        repo.revalidarEntenda()
        agora += DefaultEntendaRepository.VALIDADE_MS
        assertNotNull("no limite ainda vale", repo.entendaSalvo())
        agora += 1
        assertNull("vencido", repo.entendaSalvo())
    }

    @Test
    fun `falha da rede vira AppException e nao apaga o cache`() = runTest {
        repo.revalidarEntenda()
        rotas.falharCom = 503
        val erro = runCatching { repo.revalidarEntenda() }.exceptionOrNull() as AppException
        assertEquals(AppError.ServidorIndisponivel, erro.erro)
        assertNotNull(repo.entendaSalvo())
    }

    @Test
    fun `cache ilegivel e como se nao houvesse`() = runTest {
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda", "{nao e json", agora))
        assertNull(repo.entendaSalvo())
    }

    @Test
    fun `tipo de bloco, poder e esfera desconhecidos sao ignorados sem derrubar o documento`() = runTest {
        val json = """
            {"esferas":[
              {"esfera":"federal","onde":"Brasil","nota":"n","poderes":[
                {"poder":"executivo","nome":"Presidência","quem":"q","existe":true,"blocos":[
                  {"tipo":"faz","texto":"Executa."},{"tipo":"curiosidade","texto":"Novo tipo."},{"tipo":"voce_pode","texto":"Pedir."}],
                 "link":{"destino":"perfil","texto":"Ver"}},
                {"poder":"moderador","nome":"?","blocos":[]}],
               "mito":{"pergunta":"P?","resposta":"R."}},
              {"esfera":"distrital","nota":"x","poderes":[]}],
             "leituras":[{"id":"quem-resolve","titulo":"Quem resolve?"},{"id":"","titulo":"sem id"}],
             "campo_novo":1}
        """.trimIndent()
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda", json, agora))

        val e = repo.entendaSalvo()!!

        assertEquals(listOf(Esfera.Federal), e.esferas.map { it.esfera })
        val executivo = e.esferas.single().poderes.single()
        assertEquals(listOf(TipoBlocoEntenda.Faz, TipoBlocoEntenda.VocePode), executivo.blocos.map { it.tipo })
        assertNull("destino desconhecido = sem link", executivo.link)
        assertEquals(listOf("quem-resolve"), e.leituras.map { it.id })
    }

    @Test
    fun `leitura vem com titulo, blocos e fontes e fica no cache pela rota`() = runTest {
        val l = repo.revalidarLeitura("quem-resolve")
        assertEquals("Quem resolve? Do buraco na rua ao INSS", l.titulo)
        assertEquals(BlocoLeitura.Titulo("Buraco na rua, lixo, iluminação"), l.blocos.first())
        assertEquals(2, l.fontes.size)
        assertEquals(l, repo.leituraSalva("quem-resolve"))
        assertNotNull(db.conteudoDao().ler("/v1/entenda/leituras/quem-resolve"))
        assertNull(repo.leituraSalva("lei-de-acesso"))
    }

    @Test
    fun `leitura que nao existe vira NaoEncontrado`() = runTest {
        val erro = runCatching { repo.revalidarLeitura("nao-existe") }.exceptionOrNull() as AppException
        assertEquals(AppError.NaoEncontrado, erro.erro)
    }

    @Test
    fun `bloco de leitura desconhecido e fonte sem url sao ignorados`() = runTest {
        db.conteudoDao().salvar(
            ConteudoEntity(
                "/v1/entenda/leituras/x",
                """{"titulo":"T","blocos":[{"tipo":"titulo","texto":"A"},{"tipo":"video","texto":"B"},{"tipo":"paragrafo","texto":"C"}],
                   "fontes":[{"texto":"Ok","url":"https://exemplo.invalid"},{"texto":"Sem","url":"javascript:alert(1)"}]}""",
                agora,
            ),
        )
        val l = repo.leituraSalva("x")!!
        assertEquals(listOf(BlocoLeitura.Titulo("A"), BlocoLeitura.Paragrafo("C")), l.blocos)
        assertEquals(listOf("Ok"), l.fontes.map { it.texto })
    }
}
