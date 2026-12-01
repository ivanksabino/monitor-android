package dev.monitorcidadao.core.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Chave tipada: nome, valor padrão e conversão de/para o tipo guardado no DataStore. */
class PreferenceKey<T> private constructor(
    internal val raw: Preferences.Key<Any>,
    val default: T,
    private val decode: (Any) -> T?,
    private val encode: (T) -> Any,
) {
    val name: String get() = raw.name

    internal fun read(prefs: Preferences): T = prefs[raw]?.let(decode) ?: default
    internal fun write(value: T): Any = encode(value)

    companion object {
        @Suppress("UNCHECKED_CAST")
        private fun <S : Any> Preferences.Key<S>.erased() = this as Preferences.Key<Any>

        fun boolean(name: String, default: Boolean) =
            PreferenceKey(booleanPreferencesKey(name).erased(), default, { it as? Boolean }, { it })

        fun int(name: String, default: Int) =
            PreferenceKey(intPreferencesKey(name).erased(), default, { it as? Int }, { it })

        fun string(name: String, default: String) =
            PreferenceKey(stringPreferencesKey(name).erased(), default, { it as? String }, { it })

        /** Enum guardado pelo nome; valor desconhecido (enum renomeado) volta ao padrão. */
        inline fun <reified E : Enum<E>> enum(name: String, default: E): PreferenceKey<E> =
            enumKey(name, default, enumValues<E>().associateBy { it.name })

        @PublishedApi
        internal fun <E : Enum<E>> enumKey(name: String, default: E, byName: Map<String, E>) =
            PreferenceKey(stringPreferencesKey(name).erased(), default, { byName[it as? String] }, { it.name })
    }
}

/** Preferências do app (não sensíveis). Segredo vai para o [SecretStore]. */
interface PreferencesStore {
    fun <T> observe(key: PreferenceKey<T>): Flow<T>
    suspend fun <T> get(key: PreferenceKey<T>): T
    suspend fun <T> set(key: PreferenceKey<T>, value: T)
    suspend fun remove(key: PreferenceKey<*>)

    /** Apaga todas as preferências, menos as de nome em que [manter] devolve `true` (ex.: chaves de Debug). */
    suspend fun limpar(manter: (String) -> Boolean = { false })
}

class DataStorePreferencesStore(private val dataStore: DataStore<Preferences>) : PreferencesStore {
    override fun <T> observe(key: PreferenceKey<T>): Flow<T> =
        dataStore.data.map(key::read).distinctUntilChanged()

    override suspend fun <T> get(key: PreferenceKey<T>): T = observe(key).first()

    override suspend fun <T> set(key: PreferenceKey<T>, value: T) {
        dataStore.edit { it[key.raw] = key.write(value) }
    }

    override suspend fun remove(key: PreferenceKey<*>) {
        dataStore.edit { it.remove(key.raw) }
    }

    override suspend fun limpar(manter: (String) -> Boolean) {
        dataStore.edit { prefs -> prefs.asMap().keys.filterNot { manter(it.name) }.forEach { prefs.remove(it) } }
    }
}

/** Catálogo das preferências do app. Nomes iguais aos do iOS (`UserDefaults`), 05-voce.md. */
object AppPreferences {
    /** Tema da aba Você: `auto` | `claro` | `escuro` (o app converte para o `Tema` do Domain). */
    val tema = PreferenceKey.string("tema", "auto")
    val ultimaAba = PreferenceKey.string("ultima_aba", "inicio")

    /** "Seu estado" do Explorar: sigla da UF (`PB`); vazio = ainda não escolhido (03-explorar.md). */
    val explorarUf = PreferenceKey.string("explorar_uf", "")

    // Aba Você (05-voce.md): só a escolha fica salva; os padrões são os de fábrica.
    val notifVotos = PreferenceKey.boolean("notif_votos", true)
    val notifGastos = PreferenceKey.boolean("notif_gastos", true)
    val notifResumo = PreferenceKey.boolean("notif_resumo", false)
    val modoDados = PreferenceKey.boolean("modo_dados", false)

    /**
     * Chaves de Debug (D-21: `fixtures*`, `ff_<flag>`) que o "Apagar dados deste aparelho" não apaga (D-37). Hoje
     * esses controles chegam por intent extra e ficam na memória; a regra protege se um dia forem gravados.
     */
    fun ehDeDebug(nome: String): Boolean = nome.startsWith("fixtures") || nome.startsWith("ff_")
}
