package com.aether.app.llm

/** Built-in OpenAI-compatible preset; credentials are stored separately per installation. */
object KaminetProvider {
    const val ID = "kaminet"
    const val BASE_URL = "https://ai.kaminet.xyz/v1"
    const val DEFAULT_MODEL = "grok-4.7"
    val config = ProviderConfig(ID, "Интарк", ProviderType.OPENAI_COMPAT, BASE_URL, DEFAULT_MODEL)
}
