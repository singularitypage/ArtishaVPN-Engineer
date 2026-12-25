package com.artisha.engineer.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun bytesHuman(n: Long): String {
    if (n <= 0) return "0 Б"
    val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ")
    var v = n.toDouble(); var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (i == 0) "$n ${units[i]}" else String.format(Locale.US, "%.1f", v).replace('.', ',') + " " + units[i]
}
fun dateShort(epoch: Long): String = if (epoch <= 0) "—" else SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(epoch * 1000))
fun dateTime(epoch: Long): String = if (epoch <= 0) "—" else SimpleDateFormat("dd.MM.yy, HH:mm", Locale("ru")).format(Date(epoch * 1000))
fun timeAgo(epoch: Long): String {
    if (epoch <= 0) return "—"; val d = (System.currentTimeMillis() / 1000 - epoch).coerceAtLeast(0)
    return when { d < 60 -> "только что"; d < 3600 -> (d / 60).toString() + " мин назад"; d < 86400 -> (d / 3600).toString() + " ч назад"; else -> dateShort(epoch) }
}
fun daysLeft(expiry: Long): Long = if (expiry <= 0) 0 else ((expiry - System.currentTimeMillis() / 1000 + 86399) / 86400).coerceAtLeast(0)
fun uptimeHuman(sec: Long?): String {
    if (sec == null || sec <= 0) return "—"; val d = sec / 86400; val h = (sec % 86400) / 3600; val m = (sec % 3600) / 60
    return if (d > 0) "$d д $h ч" else if (h > 0) "$h ч $m мин" else "$m мин"
}
fun speedHuman(bps: Long): String = bytesHuman(bps) + "/с"
fun actionTitle(action: String): String = when (action) {
    "login_first" -> "Первый вход"; "logout" -> "Выход"; "access_granted" -> "Код активирован"
    "access_code_issued" -> "Выдан код доступа"; "access_code_revoked" -> "Код доступа отозван"
    "profile_registered" -> "Анкета заполнена"; "avatar_updated" -> "Аватар обновлён"; "avatar_removed" -> "Аватар удалён"
    "user_approved" -> "Пользователь одобрен"; "access_request_rejected" -> "Заявка отклонена"; "access_redeemed" -> "Доступ активирован по коду"; "user_suspended" -> "Пользователь приостановлен"; "user_deleted" -> "Пользователь удалён"
    "manual_account_created" -> "Создан вручную"; "admin_granted" -> "Назначен администратор"; "admin_demoted" -> "Снят администратор"
    "invite_created" -> "Приглашение создано"; "invite_revoked" -> "Приглашение отозвано"
    "key_issued" -> "Ключ выпущен"; "key_revoked" -> "Ключ отозван"; "key_rotated_by_admin" -> "Ключ перевыпущен админом"
    "user_limits_changed" -> "Лимиты изменены"; "user_plan_changed" -> "Тариф изменён"; "maintenance_enabled" -> "Баннер включён"; "maintenance_disabled" -> "Баннер выключен"
    "sui_stopped" -> "S-UI остановлен"; "sui_started" -> "S-UI запущен"; "core_restarted" -> "Ядро перезапущено"
    else -> action
}

/**
 * Shows only the endpoint/prefix of an admin subscription link. The token is never rendered in
 * the test dialog (and this helper is not for logs); the full value is only copied to clipboard.
 */
fun maskSubscriptionUrl(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    val schemeEnd = trimmed.indexOf("://")
    val prefixEnd = if (schemeEnd >= 0) schemeEnd + 3 else 0
    val withoutQuery = trimmed.substringBefore('?').substringBefore('#')
    val pathStart = withoutQuery.indexOf('/', prefixEnd)
    if (pathStart < 0) return withoutQuery + "/…"
    val lastSlash = withoutQuery.lastIndexOf('/')
    return if (lastSlash >= pathStart) withoutQuery.substring(0, lastSlash) + "/…" else withoutQuery + "/…"
}

/** Copies a VPN secret and marks it sensitive on Android 13+ so the clipboard preview hides it. */
fun copySensitiveText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText(label, text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    clipboard.setPrimaryClip(clip)
}

fun roleLabel(role: String): String = if (role == "admin") "Администратор" else "Пользователь"
fun accessStateLabel(state: String): String = when (state) {
    "active" -> "Активен"; "profile_required" -> "Нужна анкета"; "awaiting_code" -> "Ждёт код"; "suspended" -> "Приостановлен"; "rejected" -> "Заявка отклонена"; else -> state
}
fun stateColor(state: String): androidx.compose.ui.graphics.Color = when (state) {
    "active" -> Ab.green; "awaiting_code", "profile_required" -> Ab.amber; "suspended", "rejected" -> Ab.red; else -> Ab.muted
}
