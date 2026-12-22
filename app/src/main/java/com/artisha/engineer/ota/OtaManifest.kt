package com.artisha.engineer.ota

import org.json.JSONObject
import java.util.Locale

data class OtaApk(val url: String, val sha256: String, val sizeBytes: Long?)
data class OtaManifest(
    val versionName: String,
    val versionCode: Int,
    val publishedAt: String?,
    val notes: String?,
    val apk: OtaApk,
) {
    fun isNewerThan(currentVersionCode: Int): Boolean = versionCode > currentVersionCode
}

class OtaFormatException(message: String) : Exception(message)

object OtaManifestParser {
    const val SCHEMA_VERSION = 1
    private val shaRegex = Regex("^[0-9a-fA-F]{64}$")

    fun parse(json: String): OtaManifest {
        val root = try { JSONObject(json) } catch (_: Exception) { throw OtaFormatException("Сервер обновлений вернул некорректный JSON") }
        val schema = root.optInt("schema", SCHEMA_VERSION)
        if (schema != SCHEMA_VERSION) throw OtaFormatException("Неподдерживаемая версия формата обновлений")
        val versionName = root.optString("versionName").trim()
        if (versionName.isEmpty()) throw OtaFormatException("В манифесте не указана версия")
        val versionCode = root.optInt("versionCode", 0)
        if (versionCode <= 0) throw OtaFormatException("В манифесте не указан versionCode")
        val apks = root.optJSONObject("apks") ?: throw OtaFormatException("В манифесте нет списка APK")
        var apkObj = apks.optJSONObject("universal")
        if (apkObj == null && apks.length() == 1) apkObj = apks.optJSONObject(apks.keys().next())
        if (apkObj == null) throw OtaFormatException("В манифесте нет универсального APK")
        val url = apkObj.optString("url").trim()
        if (!url.startsWith("https://")) throw OtaFormatException("Ссылка на APK должна начинаться с https://")
        val sha = apkObj.optString("sha256").trim().lowercase(Locale.US)
        if (!shaRegex.matches(sha)) throw OtaFormatException("Некорректная SHA-256 для APK")
        val size = if (apkObj.has("sizeBytes") && !apkObj.isNull("sizeBytes")) apkObj.optLong("sizeBytes", 0L).takeIf { it > 0L } else null
        return OtaManifest(
            versionName = versionName, versionCode = versionCode,
            publishedAt = root.optString("publishedAt").trim().takeIf { it.isNotEmpty() },
            notes = root.optString("notes").trim().takeIf { it.isNotEmpty() }?.take(4000),
            apk = OtaApk(url, sha, size),
        )
    }
}
