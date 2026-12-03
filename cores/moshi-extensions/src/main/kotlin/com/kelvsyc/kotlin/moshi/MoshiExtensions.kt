package com.kelvsyc.kotlin.moshi

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.Moshi
import okio.BufferedSource
import okio.buffer
import okio.source
import java.io.InputStream

private val jsonValueAdapter = JsonValueAdapter()

/**
 * Parses this string as a [JsonValue] tree.
 *
 * The string must hold exactly one JSON value; only whitespace may follow it.
 *
 * @throws com.squareup.moshi.JsonEncodingException if the JSON is malformed or content follows the value.
 * @throws com.squareup.moshi.JsonDataException if the document is not fully consumed.
 */
fun String.parseJson(): JsonValue = okio.Buffer().writeUtf8(this).parseJson()

/**
 * Parses JSON from this [BufferedSource] as a [JsonValue] tree.
 *
 * The source must hold exactly one JSON value; only whitespace may follow it. To read one value
 * from a larger stream, use [JsonValueAdapter.fromJson] with a [JsonReader] instead.
 *
 * @throws com.squareup.moshi.JsonEncodingException if the JSON is malformed or content follows the value.
 * @throws com.squareup.moshi.JsonDataException if the document is not fully consumed.
 */
fun BufferedSource.parseJson(): JsonValue {
    return JsonReader.of(this).use { reader ->
        val value = jsonValueAdapter.fromJson(reader)
        // Same end-of-document check as Moshi's JsonAdapter.fromJson(String/BufferedSource).
        if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
            throw JsonDataException("JSON document was not fully consumed.")
        }
        value
    }
}

/**
 * Parses JSON from this [InputStream] as a [JsonValue] tree.
 *
 * The stream must hold exactly one JSON value; only whitespace may follow it.
 *
 * @throws com.squareup.moshi.JsonEncodingException if the JSON is malformed or content follows the value.
 * @throws com.squareup.moshi.JsonDataException if the document is not fully consumed.
 */
fun InputStream.parseJson(): JsonValue {
    return source().buffer().parseJson()
}

/**
 * Registers the [JsonValueAdapter] with this [Moshi.Builder], enabling direct
 * serialization and deserialization of [JsonValue] instances.
 */
fun Moshi.Builder.addJsonValueAdapter(): Moshi.Builder = add(JsonValue::class.java, JsonValueAdapter())
