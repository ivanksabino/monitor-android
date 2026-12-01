package dev.monitorcidadao.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.monitorcidadao.core.database.dao.BancadaDao
import dev.monitorcidadao.core.database.dao.ConteudoDao
import dev.monitorcidadao.core.database.dao.DinheiroDao
import dev.monitorcidadao.core.database.dao.FeedDao
import dev.monitorcidadao.core.database.dao.FilaEnvioDao
import dev.monitorcidadao.core.database.dao.LimpezaDao
import dev.monitorcidadao.core.database.dao.PessoaDao
import dev.monitorcidadao.core.database.dao.SeguidoDao
import dev.monitorcidadao.core.database.entity.BancadaEntity
import dev.monitorcidadao.core.database.entity.ConteudoEntity
import dev.monitorcidadao.core.database.entity.ControleEntity
import dev.monitorcidadao.core.database.entity.DinheiroEntity
import dev.monitorcidadao.core.database.entity.FeedPaginaEntity
import dev.monitorcidadao.core.database.entity.FilaEnvioEntity
import dev.monitorcidadao.core.database.entity.PessoaEntity
import dev.monitorcidadao.core.database.entity.PostEntity
import dev.monitorcidadao.core.database.entity.SeguidoEntity

object DatabaseConfig {
    const val NAME = "monitor_cidadao.db"
}

/**
 * Cache em SQLite (Room): `pessoa`, `post`, `feed_pagina`, `seguido`, `fila_envio`, `controle`, `dinheiro`, `bancada`,
 * `conteudo`.
 * Esquema exportado em `core/database/schemas/` (um JSON por versão).
 */
@Database(
    entities = [
        PessoaEntity::class, PostEntity::class, FeedPaginaEntity::class, SeguidoEntity::class, FilaEnvioEntity::class,
        ControleEntity::class, DinheiroEntity::class, BancadaEntity::class, ConteudoEntity::class,
    ],
    version = MonitorDatabase.VERSAO,
    exportSchema = true,
)
@TypeConverters(Conversores::class)
abstract class MonitorDatabase : RoomDatabase() {
    abstract fun pessoaDao(): PessoaDao
    abstract fun feedDao(): FeedDao
    abstract fun seguidoDao(): SeguidoDao
    abstract fun filaEnvioDao(): FilaEnvioDao
    abstract fun dinheiroDao(): DinheiroDao
    abstract fun bancadaDao(): BancadaDao
    abstract fun conteudoDao(): ConteudoDao
    abstract fun limpezaDao(): LimpezaDao

    companion object {
        const val VERSAO = 4

        fun create(context: Context): MonitorDatabase =
            Room.databaseBuilder(context.applicationContext, MonitorDatabase::class.java, DatabaseConfig.NAME)
                .addMigrations(*Migrations.todas)
                .build()

        /** Banco em memória (testes). */
        fun inMemory(context: Context): MonitorDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, MonitorDatabase::class.java).build()
    }
}

/**
 * Migrations numeradas: cada mudança de esquema sobe [MonitorDatabase.VERSAO] e entra aqui como
 * `MIGRATION_<de>_<para>` (SQL explícito, testado contra o JSON exportado da versão anterior).
 * Sem `fallbackToDestructiveMigration`: `seguido` e `fila_envio` são dados do usuário, não cache.
 * Versão 1 = esquema inicial; 2 = tabela `dinheiro` (seção Dinheiro do Perfil); 3 = tabela `bancada` (Explorar);
 * 4 = tabela `conteudo` (Entenda).
 * Migration publicada não se edita: mudança nova = versão nova.
 */
object Migrations {
    /** Tabela `dinheiro` (02-dinheiro.md): cache da seção, um documento JSON por pessoa. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `dinheiro` (`pessoa_id` TEXT NOT NULL, `ano` INTEGER NOT NULL, " +
                    "`json` TEXT NOT NULL, `atualizado_em` TEXT NOT NULL, PRIMARY KEY(`pessoa_id`))",
            )
        }
    }

    /** Tabela `bancada` (03-explorar.md): primeira página da bancada de cada UF e casa. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `bancada` (`uf` TEXT NOT NULL, `casa` TEXT NOT NULL, `total` INTEGER NOT NULL, " +
                    "`json` TEXT NOT NULL, `proximo_cursor` TEXT, `atualizado_em` TEXT, `salvo_em` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`uf`, `casa`))",
            )
        }
    }

    /** Tabela `conteudo` (04-entenda.md): conteúdo editorial por rota, com a data em que foi salvo (validade de 7 dias). */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `conteudo` (`rota` TEXT NOT NULL, `json` TEXT NOT NULL, `salvo_em` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`rota`))",
            )
        }
    }

    val todas: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
