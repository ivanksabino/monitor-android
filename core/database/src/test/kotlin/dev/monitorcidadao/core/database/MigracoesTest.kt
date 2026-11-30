package dev.monitorcidadao.core.database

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
    fun `2 para 3 cria a tabela bancada e mantem seguidos e dinheiro`() = runTest {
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
        assertEquals(2027, db.dinheiroDao().observar("cam-1001").first()?.ano)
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
}
