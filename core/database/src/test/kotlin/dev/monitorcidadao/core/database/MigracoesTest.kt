package dev.monitorcidadao.core.database

import dev.monitorcidadao.core.database.entity.NumerosColunas
import dev.monitorcidadao.core.database.entity.ResumoColunas
import dev.monitorcidadao.core.database.entity.MandatoColunas
import dev.monitorcidadao.core.database.entity.PessoaEntity
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import app.cash.turbine.test
import dev.monitorcidadao.core.database.entity.BancadaEntity
import dev.monitorcidadao.core.database.entity.ConteudoEntity
import dev.monitorcidadao.core.database.entity.DinheiroEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * Migrations contra o esquema exportado: o banco da versão anterior é criado com o SQL do JSON de
 * `core/database/schemas/` e aberto pelo Room atual com [Migrations.todas]. O Room valida o esquema
 * migrado contra o esperado (tabela, colunas, tipos, chaves) e falha se não bater.
 */
@RunWith(RobolectricTestRunner::class)
class MigracoesTest {
    private val context = RuntimeEnvironment.getApplication()
    private val nome = "migracao-teste.db"
    private var room: MonitorDatabase? = null

    @Before
    fun setUp() {
        context.deleteDatabase(nome)
    }

    @After
    fun tearDown() {
        room?.close()
        context.deleteDatabase(nome)
    }

    /** Cria o banco exatamente como o Room criava na [versao] (SQL do JSON exportado). */
    private fun criarNaVersao(versao: Int, dados: SQLiteDatabase.() -> Unit) {
        val esquema = File("schemas/${MonitorDatabase::class.java.name}/$versao.json")
        assertTrue("esquema exportado ${esquema.absolutePath}", esquema.exists())
        val db = Json.parseToJsonElement(esquema.readText()).jsonObject.getValue("database").jsonObject
        val arquivo = context.getDatabasePath(nome).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(arquivo, null).use { sqlite ->
            db.getValue("entities").jsonArray.forEach { e ->
                val entidade = e.jsonObject
                val tabela = entidade.getValue("tableName").jsonPrimitive.content
                sqlite.execSQL(entidade.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tabela))
                entidade["indices"]?.jsonArray?.forEach { i ->
                    sqlite.execSQL(i.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tabela))
                }
            }
            db.getValue("setupQueries").jsonArray.forEach { sqlite.execSQL(it.jsonPrimitive.content) }
            sqlite.version = versao
            sqlite.dados()
        }
    }

    /** A mesma linha lida hoje: tudo igual, menos as emendas, que esperam a revalidação (D-47). */
    private val antiga = PessoaEntity(
        id = "cam-1001", nome = "Ana Ribeiro", cargo = "deputada_federal", partido = "PEX", uf = "PB", iniciais = "AR",
        emExercicio = true,
        mandato = MandatoColunas(2027, 2031, 1),
        resumo = ResumoColunas(2027, 92, 0, 11_234_018, null),
        numeros = NumerosColunas(listOf(true, false, true), 1, 2, null, 2026, 4, 94, listOf("TSE")),
        atualizadoEm = "2027-03-12T18:40:00-03:00",
        salvoEm = 7,
    )

    /** Linha de `pessoa` das versões 1 a 5, com as colunas de emendas indicadas. */
    private fun SQLiteDatabase.inserirPessoaComIndicadas() {
        insertOrThrow(
            "pessoa",
            null,
            ContentValues().apply {
                put("id", "cam-1001")
                put("nome", "Ana Ribeiro")
                put("cargo", "deputada_federal")
                put("partido", "PEX")
                put("uf", "PB")
                put("iniciais", "AR")
                put("em_exercicio", 1)
                put("mandato_inicio", 2027)
                put("mandato_fim", 2031)
                put("mandato_numero", 1)
                put("resumo_ano", 2027)
                put("resumo_presenca_pct", 92)
                put("resumo_projetos_apresentados", 0)
                put("resumo_cota_centavos", 11_234_018L)
                put("resumo_emendas_indicadas_centavos", 840_000_000L)
                put("numeros_presenca_ultimas", "101")
                put("numeros_cota_centavos", 1L)
                put("numeros_emendas_pagas_centavos", 2L)
                put("numeros_emendas_indicadas_centavos", 3L)
                put("numeros_patrimonio_tse_ano", 2026)
                put("numeros_patrimonio_tse_centavos", 4L)
                put("numeros_votou_com_partido_pct", 94)
                put("numeros_fontes", "[\"TSE\"]")
                put("atualizado_em", "2027-03-12T18:40:00-03:00")
                put("salvo_em", 7L)
            },
        )
    }

    private fun abrirAtual(): MonitorDatabase =
        Room.databaseBuilder(context, MonitorDatabase::class.java, nome)
            .addMigrations(*Migrations.todas)
            .allowMainThreadQueries()
            .build()
            .also { room = it }

    @Test
    fun `1 para 2 cria a tabela dinheiro e mantem os dados do usuario`() = runTest {
        criarNaVersao(1) {
            insert(
                "seguido",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("nome", "Ana Ribeiro")
                    put("cargo", "deputada_federal")
                    put("partido", "PEX")
                    put("uf", "PB")
                    put("iniciais", "AR")
                    put("seguindo", 1)
                    put("atualizado_em", 1L)
                },
            )
        }

        val db = abrirAtual()

        // Dado do usuário (LGPD: seguidos só no aparelho) atravessa a migration.
        assertEquals("Ana Ribeiro", db.seguidoDao().seguido("cam-1001")?.nome)
        // A tabela nova existe vazia e funciona com o DAO.
        db.dinheiroDao().observar("cam-1001").test {
            assertNull(awaitItem())
            db.dinheiroDao().salvar(DinheiroEntity("cam-1001", 2027, "{}", "2027-11-19T06:00:00-03:00"))
            assertEquals(2027, awaitItem()?.ano)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `migrations cobrem todas as versoes ate a atual`() {
        val cobertas = Migrations.todas.map { it.startVersion to it.endVersion }
        assertEquals((1 until MonitorDatabase.VERSAO).map { it to it + 1 }, cobertas)
    }

    @Test
    fun `dinheiro salvo de novo substitui o da mesma pessoa`() = runTest {
        val db = MonitorDatabase.inMemory(context).also { room = it }
        db.dinheiroDao().salvar(DinheiroEntity("cam-1001", 2027, "{\"v\":1}", "2027-11-18T06:00:00-03:00"))
        db.dinheiroDao().salvar(DinheiroEntity("cam-1001", 2027, "{\"v\":2}", "2027-11-19T06:00:00-03:00"))
        db.dinheiroDao().salvar(DinheiroEntity("sen-2001", 2027, "{}", "2027-11-19T06:00:00-03:00"))

        val salvo = db.dinheiroDao().observar("cam-1001").first()
        assertEquals("{\"v\":2}", salvo?.json)
        assertEquals("2027-11-19T06:00:00-03:00", salvo?.atualizadoEm)
    }

    @Test
    fun `2 para 3 cria a tabela bancada e mantem seguidos`() = runTest {
        criarNaVersao(2) {
            insert(
                "seguido",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("nome", "Ana Ribeiro")
                    put("cargo", "deputada_federal")
                    put("partido", "PEX")
                    put("uf", "PB")
                    put("iniciais", "AR")
                    put("seguindo", 1)
                    put("atualizado_em", 1L)
                },
            )
            insert(
                "dinheiro",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("ano", 2027)
                    put("json", "{}")
                    put("atualizado_em", "2027-11-19T06:00:00-03:00")
                },
            )
        }

        val db = abrirAtual()

        assertEquals("Ana Ribeiro", db.seguidoDao().seguido("cam-1001")?.nome)
        // O dinheiro é cache e sai na 5 para 6 (D-47); a tabela continua lá.
        assertNull(db.dinheiroDao().observar("cam-1001").first())
        assertNull(db.bancadaDao().ler("PB", "camara"))
        db.bancadaDao().salvar(BancadaEntity("PB", "camara", 12, "[]", "p2", "2027-03-12T18:40:00-03:00", 1L))
        assertEquals(12, db.bancadaDao().ler("PB", "camara")?.total)
    }

    @Test
    fun `bancada salva de novo substitui a mesma UF e casa e nao mistura as casas`() = runTest {
        val db = MonitorDatabase.inMemory(context).also { room = it }
        db.bancadaDao().salvar(BancadaEntity("PB", "camara", 12, "[1]", "p2", null, 1L))
        db.bancadaDao().salvar(BancadaEntity("PB", "camara", 11, "[2]", null, null, 2L))
        db.bancadaDao().salvar(BancadaEntity("PB", "senado", 3, "[3]", null, null, 3L))

        assertEquals(BancadaEntity("PB", "camara", 11, "[2]", null, null, 2L), db.bancadaDao().ler("PB", "camara"))
        assertEquals(3, db.bancadaDao().ler("PB", "senado")?.total)
        assertNull(db.bancadaDao().ler("PE", "camara"))
    }

    @Test
    fun `3 para 4 cria a tabela conteudo e mantem seguidos e bancada`() = runTest {
        criarNaVersao(3) {
            insert(
                "seguido",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("nome", "Ana Ribeiro")
                    put("cargo", "deputada_federal")
                    put("partido", "PEX")
                    put("uf", "PB")
                    put("iniciais", "AR")
                    put("seguindo", 1)
                    put("atualizado_em", 1L)
                },
            )
            insert(
                "bancada",
                null,
                ContentValues().apply {
                    put("uf", "PB")
                    put("casa", "camara")
                    put("total", 12)
                    put("json", "[]")
                    put("salvo_em", 1L)
                },
            )
        }

        val db = abrirAtual()

        assertEquals("Ana Ribeiro", db.seguidoDao().seguido("cam-1001")?.nome)
        assertEquals(12, db.bancadaDao().ler("PB", "camara")?.total)
        assertNull(db.conteudoDao().ler("/v1/entenda"))
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda", "{}", 5L))
        assertEquals("{}", db.conteudoDao().ler("/v1/entenda")?.json)
    }

    @Test
    fun `conteudo por rota substitui a mesma rota e apaga so o vencido`() = runTest {
        val db = MonitorDatabase.inMemory(context).also { room = it }
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda", "{\"v\":1}", 10L))
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda", "{\"v\":2}", 20L))
        db.conteudoDao().salvar(ConteudoEntity("/v1/entenda/leituras/quem-resolve", "{}", 5L))

        assertEquals(ConteudoEntity("/v1/entenda", "{\"v\":2}", 20L), db.conteudoDao().ler("/v1/entenda"))
        db.conteudoDao().apagarAntigos(limite = 10L)
        assertNull(db.conteudoDao().ler("/v1/entenda/leituras/quem-resolve"))
        assertEquals(20L, db.conteudoDao().ler("/v1/entenda")?.salvoEm)
    }

    /** D-39: o perfil salvo antes da mudança abre igual (inclusive offline) e o novo aceita número nulo. */
    @Test
    fun `4 para 5 mantem o perfil salvo e passa a aceitar numero nulo`() = runTest {
        criarNaVersao(4) {
            inserirPessoaComIndicadas()
        }

        val dao = abrirAtual().pessoaDao()

        assertEquals(antiga, dao.observar("cam-1001").first())

        val semNumeros = antiga.copy(
            mandato = MandatoColunas(2027, 2031, null),
            resumo = ResumoColunas(null, null, null, null, null),
            numeros = NumerosColunas(emptyList(), null, null, null, null, null, null, emptyList()),
        )
        dao.salvar(semNumeros)
        assertEquals(semNumeros, dao.observar("cam-1001").first())
    }

    /** D-47: caches antigos saem ou ficam sem as emendas; o que é do usuário atravessa inteiro. */
    @Test
    fun `5 para 6 troca indicadas por empenhadas, limpa o dinheiro e mantem os dados do usuario`() = runTest {
        criarNaVersao(5) {
            inserirPessoaComIndicadas()
            insertOrThrow(
                "dinheiro",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("ano", 2027)
                    put("json", """{"emendas":{"indicadas_centavos":840000000,"por_municipio":[]}}""")
                    put("atualizado_em", "2027-11-19T06:00:00-03:00")
                },
            )
            insertOrThrow(
                "seguido",
                null,
                ContentValues().apply {
                    put("pessoa_id", "cam-1001")
                    put("nome", "Ana Ribeiro")
                    put("cargo", "deputada_federal")
                    put("partido", "PEX")
                    put("uf", "PB")
                    put("iniciais", "AR")
                    put("seguindo", 1)
                    put("atualizado_em", 1L)
                },
            )
            insertOrThrow(
                "fila_envio",
                null,
                ContentValues().apply {
                    put("pessoa_id", "sen-2001")
                    put("seguir", 1)
                    put("estado_no_servidor", 0)
                    put("criado_em", 2L)
                },
            )
            insertOrThrow("controle", null, ContentValues().apply { put("chave", "seguidos_importados"); put("valor", "1") })
        }

        val db = abrirAtual()

        assertEquals(antiga, db.pessoaDao().observar("cam-1001").first())
        assertNull(db.dinheiroDao().observar("cam-1001").first())
        val seguido = db.seguidoDao().seguido("cam-1001")
        assertEquals("Ana Ribeiro" to true, seguido?.nome to seguido?.seguindo)
        listOf(
            "SELECT pessoa_id || seguir || estado_no_servidor || criado_em FROM fila_envio" to "sen-2001102",
            "SELECT chave || valor FROM controle" to "seguidos_importados1",
        ).forEach { (sql, esperado) ->
            db.openHelper.readableDatabase.query(sql).use {
                assertTrue(sql, it.moveToFirst())
                assertEquals(esperado, it.getString(0))
                assertEquals(1, it.count)
            }
        }

        val nova = antiga.copy(
            resumo = antiga.resumo.copy(emendasEmpenhadasCentavos = 840_000_000),
            numeros = antiga.numeros.copy(emendasEmpenhadasCentavos = 840_000_000),
        )
        db.pessoaDao().salvar(nova)
        assertEquals(nova, db.pessoaDao().observar("cam-1001").first())
    }
}
