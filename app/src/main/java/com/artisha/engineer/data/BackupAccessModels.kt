package com.artisha.engineer.data

import org.json.JSONArray
import org.json.JSONObject

/** Default title the backend applies when the developer leaves the title empty. */
const val BACKUP_ACCESS_DEFAULT_TITLE = "Резервный доступ"

/** Exact user-facing explanation required by the product. */
const val BACKUP_ACCESS_DESCRIPTION = "Он предназначен, если твоя основная подписка не работает."

const val BACKUP_ACCESS_TITLE_MAX = 160
const val BACKUP_ACCESS_URL_MAX_BYTES = 8192
const val BACKUP_ACCESS_RECIPIENTS_MAX = 1000

/**
 * One fallback link returned by `GET /api/backup-access` to a user it is assigned to.
 * [url] is secret material: render it only in the backup-access UI and copy it through
 * `copySensitiveText`. [toString] deliberately omits it so an accidental log line or crash
 * report cannot leak the link.
 */
data class BackupAccessLink(
    val id: Long,
    val title: String,
    val url: String,
    val updatedAt: Long = 0L,
) {
    val displayTitle: String get() = title.ifBlank { BACKUP_ACCESS_DEFAULT_TITLE }

    override fun toString(): String = "BackupAccessLink(id=$id, title=$title, url=<hidden>, updatedAt=$updatedAt)"

    companion object {
        fun fromJson(o: JSONObject): BackupAccessLink = BackupAccessLink(
            id = o.optLong("id"),
            title = o.s("title").trim(),
            url = o.s("url").trim(),
            updatedAt = o.optLong("updated_at"),
        )

        /** Parses the `{ok:true, items:[...]}` envelope; a missing array means "no assigned links". */
        fun listFromJson(o: JSONObject): List<BackupAccessLink> =
            o.optJSONArray("items")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) } } ?: emptyList()
    }
}

/** Admin view from `/api/admin/backup-access`; adds recipient ids and timestamps to the link. */
data class AdminBackupAccessLink(
    val id: Long,
    val title: String,
    val url: String,
    val userIds: List<Long> = emptyList(),
    val userCount: Int = userIds.size,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val displayTitle: String get() = title.ifBlank { BACKUP_ACCESS_DEFAULT_TITLE }

    /** Recipients listed by id; falls back to the server count if an older reply omits the ids. */
    val recipientCount: Int get() = if (userIds.isNotEmpty()) userIds.size else userCount

    override fun toString(): String = "AdminBackupAccessLink(id=$id, title=$title, url=<hidden>, userIds=$userIds, userCount=$userCount, createdAt=$createdAt, updatedAt=$updatedAt)"

    companion object {
        fun fromJson(o: JSONObject): AdminBackupAccessLink {
            val ids = mutableListOf<Long>()
            o.optJSONArray("user_ids")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val id = arr.optLong(i, 0L)
                    if (id > 0L) ids.add(id)
                }
            }
            return AdminBackupAccessLink(
                id = o.optLong("id"),
                title = o.s("title").trim(),
                url = o.s("url").trim(),
                userIds = ids,
                userCount = o.optInt("user_count", ids.size),
                createdAt = o.optLong("created_at"),
                updatedAt = o.optLong("updated_at"),
            )
        }

        fun listFromJson(o: JSONObject): List<AdminBackupAccessLink> =
            o.optJSONArray("items")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) } } ?: emptyList()

        /** Parses the `{ok:true, item:{...}}` envelope returned by create and update. */
        fun fromEnvelope(o: JSONObject): AdminBackupAccessLink {
            val item = o.optJSONObject("item")
                ?: throw ApiException(502, "bad_response", "Сервер не вернул резервный доступ")
            return fromJson(item)
        }
    }
}

/**
 * JSON body shared by create and update. `user_ids` is always a JSON array of numbers, even
 * when empty, so clearing every recipient is explicit.
 */
fun backupAccessPayload(title: String, url: String, userIds: List<Long>): JSONObject = JSONObject()
    .put("title", title.trim())
    .put("url", url.trim())
    .put("user_ids", JSONArray(userIds.distinct().sorted()))

/**
 * Client-side mirror of the backend validation for POST/PUT `/api/admin/backup-access`.
 * Returns a user-facing message, or null when the draft can be sent. An empty title is valid
 * (the server substitutes [BACKUP_ACCESS_DEFAULT_TITLE]) and so is an empty recipient list.
 */
fun validateBackupAccessDraft(title: String, url: String): String? {
    val cleanTitle = title.trim()
    if (cleanTitle.codePointCount(0, cleanTitle.length) > BACKUP_ACCESS_TITLE_MAX) return "Название резервного доступа должно быть не длиннее 160 символов."
    if (cleanTitle.any { it < ' ' || it == '\u007f' }) return "Название резервного доступа не должно содержать управляющие символы."
    val link = url.trim()
    if (link.isEmpty()) return "Укажи ссылку резервного доступа."
    if (link.toByteArray(Charsets.UTF_8).size > BACKUP_ACCESS_URL_MAX_BYTES) return "Ссылка резервного доступа должна быть не длиннее 8192 байт."
    if (link.any { it.isWhitespace() || it < ' ' || it == '\u007f' }) return "Ссылка не должна содержать пробелы и управляющие символы."
    return null
}

/** Resolves recipient ids against the admin roster; ids missing from the roster stay visible. */
fun AdminBackupAccessLink.recipientNames(users: List<AdminUser>): List<String> {
    val byId = users.associateBy { it.id }
    return userIds.map { id -> byId[id]?.base?.displayName ?: ("Пользователь #" + id) }
}
