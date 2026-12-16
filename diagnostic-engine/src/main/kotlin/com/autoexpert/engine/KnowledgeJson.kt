package com.autoexpert.engine

import kotlinx.serialization.json.Json

object KnowledgeJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
        prettyPrint = false
    }

    fun decodePack(text: String): KnowledgePack = json.decodeFromString(KnowledgePack.serializer(), text)
    fun encodePack(pack: KnowledgePack): String = json.encodeToString(KnowledgePack.serializer(), pack)
}
