package dev.monitorcidadao.app

import dev.monitorcidadao.core.storage.AppPreferences
import dev.monitorcidadao.core.storage.PreferencesStore
import dev.monitorcidadao.domain.UF
import dev.monitorcidadao.domain.repository.PreferenciaDeUF

/**
 * "Seu estado" do Explorar guardado nas preferências do aparelho (`explorar_uf`, a sigla). Fica no app porque o Data
 * não conhece o Storage (arquitetura §2). Sigla salva que não é UF (versão futura, valor mexido) = não escolhido.
 */
class PreferenciaDeUfNasPreferencias(private val preferences: PreferencesStore) : PreferenciaDeUF {
    override suspend fun ufSalva(): UF? = UF.from(preferences.get(AppPreferences.explorarUf))

    override suspend fun salvar(uf: UF) = preferences.set(AppPreferences.explorarUf, uf.sigla)
}
