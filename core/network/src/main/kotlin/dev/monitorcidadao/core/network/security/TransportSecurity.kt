package dev.monitorcidadao.core.network.security

/**
 * Pinning por hash SHA-256 (base64) da chave pública (SPKI), **por host** (mesmo formato do iOS, D-11).
 * Só os hosts do mapa são pinados; qualquer outro host segue a validação padrão do sistema.
 */
sealed interface PinningPolicy {
    data object None : PinningPolicy
    data class Spki(val pinsPorHost: Map<String, Set<String>>) : PinningPolicy {
        init {
            require(pinsPorHost.isNotEmpty()) { "Pinning SPKI exige ao menos um host" }
            require(pinsPorHost.values.all { it.isNotEmpty() }) { "Pinning SPKI exige ao menos um hash por host" }
        }

        /** Hashes pinados para o host (sem diferenciar maiúsculas), ou `null` se o host não é pinado. */
        fun pins(host: String): Set<String>? = pinsPorHost.entries.firstOrNull { it.key.equals(host, ignoreCase = true) }?.value
    }
}

/** Identidade de cliente para mTLS. */
sealed interface ClientIdentity {
    data object None : ClientIdentity

    /** PKCS12 importado no Android Keystore sob [keystoreAlias] (ver [AndroidKeystoreIdentity]). */
    data class Pkcs12(val keystoreAlias: String) : ClientIdentity
}

/**
 * Segurança de transporte. **O MVP usa [Default] (tudo desligado).** Ligar é trocar este valor na
 * raiz de composição — e só com certificado sob nosso controle (não pinar Universal SSL da Cloudflare).
 */
data class TransportSecurity(
    val pinning: PinningPolicy = PinningPolicy.None,
    val clientIdentity: ClientIdentity = ClientIdentity.None,
) {
    val isEnabled: Boolean get() = pinning != PinningPolicy.None || clientIdentity != ClientIdentity.None

    companion object {
        val Default = TransportSecurity()
    }
}
