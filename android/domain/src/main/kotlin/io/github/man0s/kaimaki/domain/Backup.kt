package io.github.man0s.kaimaki.domain

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

/** A journal as a file. The app stores it the way it saves a backup, and the way the web app does. */
@Serializable
data class Backup(
    val app: String,
    val version: Int,
    val beans: List<Bean>,
    val shots: List<Shot>,
    /** Missing in older backups */
    val settings: Settings? = null
)

fun Journal.toBackup() = Backup("kaimaki", 1, beans, shots, settings)

fun Backup.toJournal() = Journal(
    beans.sortedByDescending { it.createdAt },
    shots.sortedByDescending { it.at },
    settings ?: Settings()
)

/** @property foreign True for a file that is something else, false for a backup with a mistake in it */
class BackupError(val foreign: Boolean) : Exception(if (foreign) "foreign" else "damaged")

@OptIn(ExperimentalSerializationApi::class)
private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = true
    encodeDefaults = false
}

fun writeBackup(backup: Backup): String = json.encodeToString(backup)

/** Reads a backup file, or throws without touching anything when it is not one. */
fun parseBackup(text: String): Backup {
    val root = try {
        json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
    if ((root?.get("app") as? JsonPrimitive)?.content != "kaimaki" || (root["version"] as? JsonPrimitive)?.content != "1" ||
        root["beans"] !is JsonArray || root["shots"] !is JsonArray
    ) {
        throw BackupError(foreign = true)
    }
    val backup = try {
        json.decodeFromJsonElement<Backup>(root)
    } catch (_: IllegalArgumentException) {
        throw BackupError(foreign = false)
    }
    if (!backup.makesSense()) throw BackupError(foreign = false)
    return backup
}

internal fun Recipe.makesSense() = dose > 0 && out > 0

private fun Backup.makesSense() =
    beans.all { it.next.makesSense() && it.best?.recipe?.makesSense() != false && it.trying?.to?.makesSense() != false } &&
        shots.all { it.recipe.makesSense() } &&
        settings?.run {
            dose > 0 && grinders.any { it.id == grinderId } && grinders.all { it.grindStep > 0 } &&
                usual?.cups.let { it == null || it in 1..4 }
        } !=
        false
