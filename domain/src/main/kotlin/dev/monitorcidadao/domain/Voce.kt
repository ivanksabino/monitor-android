package dev.monitorcidadao.domain

/**
 * Tema do app escolhido na aba Você (05-voce.md, D-37). [chave] é o valor guardado (`Preferences.tema`) e o parâmetro
 * do evento `voce_tema`. [Auto] segue o aparelho; os outros vencem o aparelho.
 */
enum class Tema(val chave: String) {
    Auto("auto"),
    Claro("claro"),
    Escuro("escuro"),
    ;

    /** `true` = escuro. [aparelhoEscuro] só decide no [Auto]. */
    fun escuro(aparelhoEscuro: Boolean): Boolean = when (this) {
        Auto -> aparelhoEscuro
        Claro -> false
        Escuro -> true
    }

    companion object {
        /** Valor desconhecido ou ausente volta ao [Auto]. */
        fun de(chave: String?): Tema = entries.firstOrNull { it.chave == chave } ?: Auto
    }
}

/**
 * Avisos que a pessoa escolhe na aba Você. No MVP só a escolha fica salva (push chega no backend B5). [chave] é o
 * parâmetro `tipo` do evento `voce_notificacao` e o sufixo da preferência (`notif_votos`); [padrao] é o valor de fábrica.
 */
enum class Notificacao(val chave: String, val padrao: Boolean) {
    Votos("votos", true),
    Gastos("gastos", true),
    Resumo("resumo", false),
}

/** Escolhas deste aparelho mostradas na aba Você. Os padrões são os de fábrica (o que volta depois de apagar). */
data class PreferenciasDoAparelho(
    val notificacoes: Map<Notificacao, Boolean> = Notificacao.entries.associateWith { it.padrao },
    /** Ligado: o Perfil abre em "Em números" (se a flag `perfil_em_numeros` estiver ligada). */
    val modoDados: Boolean = false,
    val tema: Tema = Tema.Auto,
) {
    fun notificacao(tipo: Notificacao): Boolean = notificacoes[tipo] ?: tipo.padrao
}
