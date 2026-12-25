package com.artisha.engineer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.AppNotification
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The large "new access request" prompt. It is shown from anywhere in the app (the state
 * poller decides), with one-tap approval without an access code, the classic code route,
 * and rejection. The decision is pushed to the applicant immediately.
 */
@Composable
fun AccessRequestDialog(state: AppState) {
    val n = state.accessRequestNotification ?: return
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var busy by remember(n.id) { mutableStateOf(false) }
    var error by remember(n.id) { mutableStateOf<String?>(null) }
    var issuedCode by remember(n.id) { mutableStateOf<String?>(null) }
    var issuedExpiry by remember(n.id) { mutableStateOf(0L) }
    val uid = n.dataUserId
    val stale = n.stale

    fun complete() { scope.launch { busy = true; try { state.completeAccessRequest(n) } finally { busy = false } } }

    Dialog(onDismissRequest = { if (!busy) scope.launch { state.deferAccessRequest() } }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
            GlassCard(Modifier.fillMaxWidth(), color = Color(0xFF0C1E32), line = Ab.accent.copy(alpha = 0.55f), padding = 18.dp) {
                Column(Modifier.heightIn(max = 720.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("// ДОСТУП · НОВАЯ ЗАЯВКА", Ab.accent); Spacer(Modifier.weight(1f)); Pill(if (stale) "ЗАКРЫТА" else "NEW", if (stale) Ab.dim else Ab.accent)
                    }
                    Spacer(Modifier.height(14.dp)); IconTile(Icons.Rounded.HowToReg, Ab.accent, 62.dp); Spacer(Modifier.height(8.dp))
                    Text(if (issuedCode != null) "Код доступа готов" else if (stale) "Заявка уже обработана" else "Новая заявка на доступ", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, color = Ab.ink)
                    Spacer(Modifier.height(5.dp)); Text(if (issuedCode != null) "Передай этот одноразовый код пользователю." else if (stale) "Запрос уже обработан другим администратором — повторное решение не требуется." else "Пользователь заполнил анкету и ждёт решения.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(13.dp))
                    GlassCard(padding = 13.dp, color = Ab.bg.copy(alpha = 0.55f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Ab.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Text(n.dataName.take(1).ifBlank { "A" }.uppercase(), color = Ab.accent, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text(n.dataName.ifBlank { "Пользователь" }, style = MaterialTheme.typography.titleMedium, color = Ab.ink, maxLines = 1); Text(n.dataEmail, style = MaterialTheme.typography.bodySmall, color = Ab.muted, maxLines = 1) }
                            if (uid != null) Text("#" + uid, color = Ab.dim, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(10.dp)); Text(n.body, color = Ab.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    if (stale && issuedCode == null) {
                        Spacer(Modifier.height(13.dp)); GlassCard(color = Ab.mixGreen.copy(alpha = 0.5f), line = Ab.line, padding = 13.dp) {
                            Text("Заявка уже неактуальна: другой администратор уже обработал её или доступ уже выдан. Повторно одобрять не нужно — данные аккаунта не изменятся.", color = Ab.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(15.dp)); PrimaryButton("Понятно", icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth(), enabled = !busy, loading = busy, onClick = { scope.launch { busy = true; try { state.deferAccessRequest() } finally { busy = false } } })
                    } else if (issuedCode != null) {
                        Spacer(Modifier.height(12.dp)); GlassCard(color = Ab.mixGreen, line = Ab.green.copy(alpha = 0.3f), padding = 14.dp) {
                            Eyebrow("КОД ДОСТУПА", Ab.green); Text(issuedCode ?: "", style = MaterialTheme.typography.displaySmall, color = Ab.green, letterSpacing = 3.sp)
                            Text("Действует до " + dateTime(issuedExpiry), color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(7.dp))
                            Text("Скопировать код", color = Ab.accent, modifier = Modifier.clickable { clipboard.setText(AnnotatedString(issuedCode ?: "")); state.toast("Код скопирован") }, style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(12.dp)); PrimaryButton(if (busy) "Сохраняем…" else "Готово", icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth(), enabled = !busy, loading = busy, onClick = { complete() })
                    } else {
                        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                        Spacer(Modifier.height(15.dp)); PrimaryButton("Одобрить без кода", icon = Icons.Rounded.CheckCircle, modifier = Modifier.fillMaxWidth(), enabled = uid != null && !busy, loading = busy, onClick = {
                            if (uid == null) { error = "В уведомлении нет ID заявки."; return@PrimaryButton }
                            scope.launch { busy = true; error = null; try { val res = state.api.adminPost("/api/admin/users/" + uid + "/approve-direct", JSONObject()); val keyError = res.optString("key_error"); state.toast(if (keyError.isBlank()) "Доступ одобрен без кода. Ключ готов." else "Доступ одобрен, но ключ: " + keyError); state.completeAccessRequest(n) } catch (e: ApiException) { error = e.message } catch (t: Throwable) { error = t.message ?: "Ошибка" } finally { busy = false } }
                        })
                        Spacer(Modifier.height(7.dp)); SecondaryButton("Одобрить и выдать код", icon = Icons.Rounded.Password, modifier = Modifier.fillMaxWidth(), enabled = uid != null && !busy, onClick = {
                            if (uid == null) { error = "В уведомлении нет ID заявки."; return@SecondaryButton }
                            scope.launch { busy = true; error = null; try { val res = state.api.adminPost("/api/admin/users/" + uid + "/access-code", JSONObject()); issuedCode = res.optString("code"); issuedExpiry = res.optLong("expires_at"); state.toast("Код выдан. Передай его пользователю.") } catch (e: ApiException) { error = e.message } catch (t: Throwable) { error = t.message ?: "Ошибка" } finally { busy = false } }
                        })
                        Spacer(Modifier.height(7.dp)); SecondaryButton("Отклонить заявку", icon = Icons.Rounded.Cancel, modifier = Modifier.fillMaxWidth(), color = Ab.red, enabled = uid != null && !busy, onClick = {
                            if (uid == null) { error = "В уведомлении нет ID заявки."; return@SecondaryButton }
                            scope.launch { busy = true; error = null; try { state.api.adminPost("/api/admin/users/" + uid + "/reject-request", JSONObject()); state.toast("Заявка отклонена. Пользователь получит уведомление."); state.completeAccessRequest(n) } catch (e: ApiException) { error = e.message } catch (t: Throwable) { error = t.message ?: "Ошибка" } finally { busy = false } }
                        })
                        Spacer(Modifier.height(8.dp)); Text("Позже", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { scope.launch { busy = true; try { state.deferAccessRequest() } finally { busy = false } } }.padding(11.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp)); Text("«Одобрить без кода» сразу активирует аккаунт и выпускает ключ доступа. Пользователь увидит решение автоматически.", color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    val items = state.notifications.asReversed()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { SectionLine("ЦЕНТР СОБЫТИЙ", "Уведомления"); Spacer(Modifier.weight(1f)); if (state.notificationUnread > 0) Pill("NEW " + state.notificationUnread, Ab.accent) }
        Text("Новые заявки приходят отдельным большим окном. Уведомления обновляются каждую секунду, а фоновая служба показывает системный push, даже когда приложение закрыто. Устаревшие события остаются в списке с пометкой НЕАКТУАЛЬНО и больше не открывают окно заявки.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Прочитать все", icon = Icons.Rounded.DoneAll, modifier = Modifier.weight(1f), onClick = { if (state.notificationUnread <= 0 && items.none { !it.read && !it.stale }) state.toast("Непрочитанных уведомлений нет.") else scope.launch { state.markAllNotificationsRead() } })
            SecondaryButton("Обновить", icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f), onClick = { scope.launch { state.pollNotifications(); state.toast("Обновлено") } })
        }
        if (items.isNotEmpty()) SecondaryButton("Удалить все", icon = Icons.Rounded.DeleteSweep, modifier = Modifier.fillMaxWidth(), onClick = { confirmClear = true })
        if (items.isEmpty()) { GlassCard { Text("Пока нет уведомлений", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(5.dp)); Text("Здесь появятся заявки на доступ, одобрения, лимиты и другие события аккаунта.", color = Ab.muted, style = MaterialTheme.typography.bodySmall) } }
        items.forEach { n -> NotificationCard(state, n) { scope.launch { if (n.stale) { state.toast("Уведомление неактуально — событие уже обработано.") } else if (n.kind == "access_request" && n.dataUserId != null) { state.reopenAccessRequest(n) } else { if (!n.read) state.markNotificationRead(n.id); if (n.kind.startsWith("support_") && n.dataTicketId != null && state.me?.user?.isAdmin == true) state.adminSupportOpenId = n.dataTicketId } } } }
        if (confirmClear) ConfirmDialog("Удалить все уведомления?", "Все уведомления будут удалены без возможности восстановления.", "Удалить", { confirmClear = false; scope.launch { state.clearAllNotifications() } }, { confirmClear = false }, danger = true)
        Spacer(Modifier.height(8.dp)); Text("Чтобы системные push-уведомления были видны, разреши уведомления для Artisha Continuum Engineer в настройках Android.", color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NotificationCard(state: AppState, n: AppNotification, onRead: () -> Unit) {
    val tint = when (n.kind) { "access_request", "support_new_message" -> Ab.accent; "access_approved", "access_restored" -> Ab.green; "access_rejected", "account_suspended" -> Ab.red; "support_new_ticket", "support_escalated" -> Ab.amber; else -> Ab.violet }
    GlassCard(modifier = Modifier.fillMaxWidth().clickable(enabled = !n.stale, onClick = onRead), padding = 13.dp, line = if (n.stale || n.read) Ab.line else tint.copy(alpha = 0.45f)) {
        Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(if (n.stale || n.read) Ab.dim else tint); Spacer(Modifier.width(7.dp)); Text(n.title, style = MaterialTheme.typography.titleMedium, color = if (n.stale) Ab.muted else Ab.ink, modifier = Modifier.weight(1f)); if (n.stale) Pill("НЕАКТУАЛЬНО", Ab.dim) else if (!n.read) Pill("NEW", tint); Spacer(Modifier.width(6.dp)); Text(timeAgo(n.createdAt), color = Ab.dim, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(4.dp)); Text(n.body, color = if (n.stale) Ab.dim else Ab.soft, style = MaterialTheme.typography.bodySmall)
    }
}
