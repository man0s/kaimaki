package io.github.man0s.kaimaki.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Stores a value as JSON. */
class JsonStore<T>(override val defaultValue: T, private val write: (T) -> String, private val read: (String) -> T) : Serializer<T> {
    constructor(defaultValue: T, serializer: KSerializer<T>) : this(
        defaultValue,
        write = { Json.encodeToString(serializer, it) },
        read = { Json.decodeFromString(serializer, it) }
    )

    override suspend fun readFrom(input: InputStream): T = try {
        read(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Not what was expected", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) = output.write(write(t).encodeToByteArray())
}
