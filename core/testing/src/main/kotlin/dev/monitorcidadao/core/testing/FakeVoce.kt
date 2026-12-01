package dev.monitorcidadao.core.testing

import dev.monitorcidadao.domain.Notificacao
import dev.monitorcidadao.domain.PreferenciasDoAparelho
import dev.monitorcidadao.domain.Tema
import dev.monitorcidadao.domain.repository.DadosDoAparelho
import dev.monitorcidadao.domain.repository.PreferenciasRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Preferências da aba Você em memória. [falharAoSalvar] simula disco com erro. */
class FakePreferenciasRepository(inicial: PreferenciasDoAparelho = PreferenciasDoAparelho()) : PreferenciasRepository {
    private val _preferencias = MutableStateFlow(inicial)
    override val preferencias: StateFlow<PreferenciasDoAparelho> = _preferencias.asStateFlow()
    var falharAoSalvar = false

    override suspend fun salvarNotificacao(tipo: Notificacao, ligada: Boolean) {
        check(!falharAoSalvar) { "disco" }
        _preferencias.update { it.copy(notificacoes = it.notificacoes + (tipo to ligada)) }
    }

    override suspend fun salvarModoDados(ligado: Boolean) {
        check(!falharAoSalvar) { "disco" }
        _preferencias.update { it.copy(modoDados = ligado) }
    }

    override suspend fun salvarTema(tema: Tema) {
        check(!falharAoSalvar) { "disco" }
        _preferencias.update { it.copy(tema = tema) }
    }

    /** O que o "Apagar dados" faz com as preferências: volta aos padrões. */
    fun voltarAoPadrao() {
        _preferencias.value = PreferenciasDoAparelho()
    }
}

/** Conta as chamadas e roda [aoApagar] (ex.: voltar as preferências ao padrão). */
class FakeDadosDoAparelho(var aoApagar: suspend () -> Unit = {}) : DadosDoAparelho {
    var vezes = 0

    override suspend fun apagar() {
        vezes++
        aoApagar()
    }
}
