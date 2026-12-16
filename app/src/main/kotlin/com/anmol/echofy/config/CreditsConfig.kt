package com.anmol.echofy.config

import android.content.Context
import org.json.JSONObject

data class SocialLink(
    val handle: String,
    val url: String,
)

data class BrandCredits(
    val name: String,
    val tagline: String,
)

data class PersonCredits(
    val name: String,
    val role: String,
    val github: SocialLink? = null,
    val instagram: SocialLink? = null,
)

data class CreditsData(
    val brand: BrandCredits,
    val developer: PersonCredits,
    val contributors: List<PersonCredits>,
    val contactEmail: String?,
)

/**
 * Single typed accessor for `assets/config/credits.json`.
 * Never hardcode developer/contributor names or URLs in UI components.
 */
object CreditsConfig {
    fun load(context: Context): CreditsData {
        val raw = context.assets.open("config/credits.json").bufferedReader().use { it.readText() }
        return parseJson(raw)
    }

    fun parseJson(raw: String): CreditsData {
        val root = JSONObject(raw)
        val brandObj = root.getJSONObject("brand")
        val devObj = root.getJSONObject("developer")
        val contributorsArr = root.getJSONArray("contributors")
        val contactObj = root.optJSONObject("contact")

        val email = contactObj?.optString("email")?.takeIf { it.isNotBlank() && it != "null" }

        val contributors = (0 until contributorsArr.length()).map { idx ->
            val c = contributorsArr.getJSONObject(idx)
            PersonCredits(
                name = c.getString("name"),
                role = c.getString("role"),
                github = c.optJSONObject("github")?.let { SocialLink(it.getString("handle"), it.getString("url")) },
                instagram = c.optJSONObject("instagram")?.let { SocialLink(it.getString("handle"), it.getString("url")) },
            )
        }

        return CreditsData(
            brand = BrandCredits(
                name = brandObj.getString("name"),
                tagline = brandObj.getString("tagline"),
            ),
            developer = PersonCredits(
                name = devObj.getString("name"),
                role = devObj.getString("role"),
                github = devObj.optJSONObject("github")?.let { SocialLink(it.getString("handle"), it.getString("url")) },
                instagram = devObj.optJSONObject("instagram")?.let { SocialLink(it.getString("handle"), it.getString("url")) },
            ),
            contributors = contributors,
            contactEmail = email,
        )
    }
}
