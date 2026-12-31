package io.github.man0s.kaimaki.domain

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

const val PAGE = "https://man0s.github.io/kaimaki/"

/**
 * A recipe that travels in a link. It never touches a server: the part after # stays on the device.
 * @property grinder Name of the grinder, if it has one. The number means nothing without it.
 */
data class Shared(val name: String, val roast: Roast, val recipe: Recipe, val time: Double?, val grinder: String)

/** 36 instead of 36.0, which keeps the link and its QR code small */
private fun number(value: Double?) = when {
    value == null -> JsonNull
    value % 1.0 == 0.0 -> JsonPrimitive(value.toLong())
    else -> JsonPrimitive(value)
}

fun toLink(shared: Shared, page: String = PAGE): String {
    val (dose, out, grind, temp) = shared.recipe
    val text = buildJsonArray {
        add(1)
        add(shared.name)
        add(shared.roast.name.lowercase())
        for (value in listOf(dose, out, grind, temp, shared.time)) add(number(value))
        add(shared.grinder)
    }.toString()
    return "$page#r=${Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())}"
}

/** Reads the part of a link after #. Null when it is not a recipe, or not a sensible one. */
fun fromFragment(fragment: String?): Shared? {
    if (fragment == null || !fragment.startsWith("r=") || fragment.length > 1500) return null
    return try {
        val list = Json.parseToJsonElement(String(Base64.getUrlDecoder().decode(fragment.drop(2)))).jsonArray.map { it.jsonPrimitive }
        fun num(i: Int) = list[i].takeUnless { it.isString }?.doubleOrNull
        val recipe = Recipe(num(3)!!, num(4)!!, num(5), num(6))
        val name = list[1].content.trim()
        if (num(0) != 1.0 || !list[1].isString || name.isEmpty() || recipe.dose !in 5.0..30.0 || recipe.out !in 5.0..120.0) return null
        Shared(
            name.take(60),
            Roast.entries.first { it.name.lowercase() == list[2].content },
            recipe,
            num(7)?.takeIf {
                it > 0 && it <= 180
            }?.let(::jsRound),
            list.getOrNull(8)?.takeIf { it.isString }?.contentOrNull.orEmpty().take(30)
        )
    } catch (_: RuntimeException) {
        null
    }
}
