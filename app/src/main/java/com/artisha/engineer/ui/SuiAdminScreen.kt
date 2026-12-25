package com.artisha.engineer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.artisha.engineer.AppState
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.SuiClient
import com.artisha.engineer.data.SuiSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

@Composable
private fun SuiChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val fill = if (selected) Brush.linearGradient(listOf(Adm.primaryStart, Adm.primaryEnd)) else Brush.linearGradient(listOf(Adm.chipBg, Adm.chipBg))
    Box(Modifier.heightIn(min = 36.dp).clip(shape).background(fill).border(1.dp, if (selected) Color.Transparent else Adm.line, shape).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Adm.onPrimary else Adm.chipText, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
fun AdminSuiSection(state: AppState, scope: CoroutineScope) {
    ProvideAdminSkin { AdminSuiSectionContent(state, scope) }
}

@Composable
private fun AdminSuiSectionContent(state: AppState, scope: CoroutineScope) {
    val data = state.adminSui
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var sort by rememberSaveable { mutableStateOf("traffic") }
    var busy by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<SuiClient?>(null) }
    var policyTarget by remember { mutableStateOf<SuiClient?>(null) }
    var configTarget by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { state.loadAdminSui() }

    fun syncNow() {
        if (busy) return
        busy = true
        scope.launch {
            try { val res = state.api.adminPost("/api/admin/sui/sync"); state.loadAdminSui(); state.loadAdmin(); state.toast("S-UI синхронизирована: изменено записей " + res.optInt("changed") + " из " + res.optInt("total")) }
            catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка синхронизации") }
            finally { busy = false }
        }
    }
    fun toggle(c: SuiClient) {
        if (busy) return
        busy = true
        scope.launch {
            try { state.api.adminPost("/api/admin/sui/clients/" + c.id + "/enable", JSONObject().put("enabled", !c.enable)); state.loadAdminSui(); state.loadAdmin(); state.toast(if (c.enable) "Клиент S-UI выключен" else "Клиент S-UI включён") }
            catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка") }
            finally { busy = false }
        }
    }
    if (resetTarget != null) {
        val target = resetTarget!!
        ConfirmDialog("Сбросить трафик?", "Счётчики up/down клиента «" + target.name + "» станут нулевыми. Лимит и срок не изменятся.", "Сбросить", danger = true, onDismiss = { resetTarget = null }, onConfirm = {
            resetTarget = null; busy = true
            scope.launch { try { state.api.adminPost("/api/admin/sui/clients/" + target.id + "/reset-traffic"); state.loadAdminSui(); state.loadAdmin(); state.toast("Трафик клиента S-UI сброшен") } catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка") } finally { busy = false } }
        })
    }
    policyTarget?.let { target -> SuiPolicyDialog(state, target, onClose = { policyTarget = null }) }
    configTarget?.let { id -> SuiConfigsDialog(state, id) { configTarget = null } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminSectionHeader(
            kicker = "S-UI · СИНХРОНИЗАЦИЯ КЛИЕНТОВ",
            code = "L2",
            title = "Клиенты S-UI в реальном времени",
            description = "Живой снимок S-UI: online-статус, трафик up/down, последняя активность, лимиты IP и автосброс. Кнопка «Синхронизировать» переносит тариф и срок из S-UI в базу сайта и приложения.",
        )
        if (data == null) {
            state.adminSuiError?.let { ErrorBox(it) { scope.launch { state.loadAdminSui() } } }
            if (state.adminSuiError == null) LoadingBox()
            SecondaryButton("Загрузить снимок", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.loadAdminSui() } })
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MetricTile("Клиентов", data.total.toString(), "в S-UI", Ab.accent, Modifier.weight(1f)); MetricTile("Online", data.online.toString(), "сейчас", Ab.green, Modifier.weight(1f)); MetricTile("Связано", data.linked.toString(), "с сайтом", Ab.violet, Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MetricTile("Включено", data.enabled.toString(), null, Ab.green, Modifier.weight(1f)); MetricTile("Выключено", data.disabled.toString(), null, Ab.amber, Modifier.weight(1f)); MetricTile("Истекли", data.expired.toString(), null, Ab.red, Modifier.weight(1f)) }
        GlassCard(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(if (data.sync.ok) Ab.green else Ab.amber); Spacer(Modifier.width(7.dp)); Column(Modifier.weight(1f)) {
                Text(if (data.sync.at == 0L) "Синхронизация ещё не выполнялась" else if (data.sync.ok) "Синхронизировано: " + dateTime(data.sync.at) else "Ошибка синхронизации: " + dateTime(data.sync.at), style = MaterialTheme.typography.titleSmall)
                Text(if (data.sync.at == 0L) "Тариф и срок из S-UI переносятся в базу сайта и приложения." else "Изменено записей: " + data.sync.changed + " · клиентов: " + data.total + (if (data.sync.error.isNotBlank()) " · " + data.sync.error else ""), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            } }
            Spacer(Modifier.height(10.dp)); Text("Трафик всех клиентов: " + bytesHuman(data.usedBytes) + " из " + bytesHuman(data.volumeBytes), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp)); PrimaryButton(if (busy) "Синхронизируем…" else "Синхронизировать с сайтом", icon = Icons.Rounded.Sync, loading = busy, onClick = ::syncNow)
        }
        state.adminSuiError?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
        AppField(query, { query = it }, "Поиск по имени, группе, email…")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "Все", "online" to "Online", "enabled" to "Включены", "disabled" to "Выключены", "expired" to "Истекли", "unlinked" to "Без аккаунта").forEach { (k, label) -> SuiChip(label, filter == k) { filter = k } }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("traffic" to "Трафик ↓", "name" to "Имя", "last" to "Активность", "id" to "ID").forEach { (k, label) -> SuiChip(label, sort == k) { sort = k } }
        }
        val norm = query.trim().lowercase()
        var rows = data.clients.filter { c ->
            val textOK = norm.isEmpty() || listOf(c.name, c.group, c.desc, c.linkedEmail ?: "", c.linkedName ?: "").any { it.lowercase().contains(norm) }
            val filterOK = when (filter) { "online" -> c.online; "enabled" -> c.enable; "disabled" -> !c.enable; "expired" -> c.expiry > 0 && c.expiry * 1000 < System.currentTimeMillis(); "unlinked" -> c.linkedUserId == null; else -> true }
            textOK && filterOK
        }
        rows = when (sort) { "name" -> rows.sortedBy { it.name.lowercase() }; "last" -> rows.sortedByDescending { it.lastOnline }; "id" -> rows.sortedBy { it.id }; else -> rows.sortedByDescending { it.used } }
        if (rows.isEmpty()) EmptyMessage("Нет клиентов под текущий фильтр")
        val inbByID = data.inbounds.associateBy { it.id }
        rows.forEach { c -> SuiClientCard(c, busy, protocols = c.inbounds.mapNotNull { inbByID[it]?.type?.uppercase() }.distinct().sorted().joinToString(" / "), onToggle = { toggle(c) }, onReset = { resetTarget = c }, onPolicy = { policyTarget = c }, onConfigs = { configTarget = c.id }) }
        if (rows.isNotEmpty()) Text("Показано " + rows.size + " из " + data.total + " · обновление снимка по кнопке «Синхронизировать»", color = Ab.dim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SuiClientCard(c: SuiClient, busy: Boolean, protocols: String = "", onToggle: () -> Unit, onReset: () -> Unit, onPolicy: () -> Unit, onConfigs: () -> Unit) {
    val expired = c.expiry > 0 && c.expiry * 1000 < System.currentTimeMillis()
    GlassCard(padding = 13.dp, line = if (c.online) Ab.green.copy(alpha = 0.32f) else Ab.line) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(if (c.online) Ab.green else Ab.dim, 7.dp); Spacer(Modifier.width(6.dp))
            Text(if (c.online) "ONLINE" else "offline", color = if (c.online) Ab.green else Ab.dim, style = MaterialTheme.typography.labelSmall)
            Text(c.name, style = MaterialTheme.typography.titleMedium, color = Ab.ink, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("#" + c.id, color = Ab.dim, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(5.dp))
        Text((c.linkedEmail ?: "не привязан к аккаунту сайта"), color = if (c.linkedEmail != null) Ab.accent else Ab.muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Pill(if (c.enable) "ВКЛЮЧЁН" else "ВЫКЛЮЧЕН", if (c.enable) Ab.green else Ab.amber)
            if (expired) Pill("ИСТЁК", Ab.red)
            Pill("ЛИМИТ IP: " + if (c.limitIp > 0) c.limitIp.toString() else "∞", Ab.violet)
        }
        Spacer(Modifier.height(8.dp))
        Text("Трафик " + bytesHuman(c.used) + " / " + (if (c.volume > 0) bytesHuman(c.volume) else "∞") + "  ·  срок " + (if (c.expiry > 0) dateShort(c.expiry) else "∞"), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        Text("Активность " + (if (c.lastOnline > 0) timeAgo(c.lastOnline) else "—") + "  ·  IP сейчас " + c.lastIpCount + "  ·  автосброс " + (if (c.autoReset) c.resetDays.toString() + " дн." else "выкл"), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        if (c.group.isNotBlank() || c.desc.isNotBlank()) { Spacer(Modifier.height(2.dp)); Text(listOf(c.group, c.desc).filter { it.isNotBlank() }.joinToString(" · "), color = Ab.dim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.height(5.dp)); Text(if (c.inbounds.isEmpty()) "Конфиги не назначены" else "Конфиги: " + c.inbounds.size + " · " + protocols, color = if (c.inbounds.isEmpty()) Ab.amber else Ab.accent, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Конфиги и протоколы (" + c.inbounds.size + ")", icon = Icons.Rounded.SettingsEthernet, modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = onConfigs)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SecondaryButton(if (c.enable) "Выкл" else "Вкл", icon = Icons.Rounded.PowerSettingsNew, modifier = Modifier.weight(1f), enabled = !busy, color = if (c.enable) Ab.amber else Ab.green, onClick = onToggle)
            SecondaryButton("Сброс", icon = Icons.Rounded.RestartAlt, modifier = Modifier.weight(1f), enabled = !busy, color = Ab.red, onClick = onReset)
            SecondaryButton("IP / сброс", icon = Icons.Rounded.Tune, modifier = Modifier.weight(1.25f), enabled = !busy, onClick = onPolicy)
        }
    }
}

@Composable
private fun SuiPolicyDialog(state: AppState, client: SuiClient, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var limitIp by remember(client.id) { mutableStateOf(client.limitIp.toString()) }
    var days by remember(client.id) { mutableStateOf(if (client.autoReset) client.resetDays.toString() else "0") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose) {
        GlassCard(Modifier.fillMaxWidth(), color = Color(0xFF0C1E32), line = Ab.lineBright) {
            Text("Политика клиента S-UI", style = MaterialTheme.typography.titleLarge)
            Text(client.name, color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(12.dp))
            AppField(limitIp, { limitIp = it.filter { ch -> ch.isDigit() } }, "Лимит IP (0 = без лимита)", placeholder = "0"); Spacer(Modifier.height(8.dp))
            AppField(days, { days = it.filter { ch -> ch.isDigit() } }, "Автосброс трафика, дней (0 = выключен)", placeholder = "0")
            Spacer(Modifier.height(6.dp)); Text("Текущий режим IP: " + client.ipLimitMode.ifBlank { "—" } + ". Счётчики трафика сбрасываются автоматически каждые N дней.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            err?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Отмена", modifier = Modifier.weight(1f), onClick = onClose)
                SecondaryButton(if (busy) "Сохраняем…" else "Сохранить", modifier = Modifier.weight(1f), color = Ab.accent, enabled = !busy, onClick = {
                    val lim = limitIp.toLongOrNull(); val d = days.toLongOrNull()
                    if (lim == null || lim !in 0..1000 || d == null || d !in 0..3650) { err = "Проверь значения: IP 0…1000, дни 0…3650"; return@SecondaryButton }
                    busy = true
                    scope.launch { try { state.api.adminPost("/api/admin/sui/clients/" + client.id + "/policy", JSONObject().put("limit_ip", lim).put("auto_reset", d > 0).put("reset_days", d)); state.loadAdminSui(); state.toast("Политика клиента сохранена"); onClose() } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message ?: "Ошибка" } finally { busy = false } }
                })
            }
        }
    }
}


@Composable
private fun SuiConfigsDialog(state: AppState, clientId: Long, onClose: () -> Unit) {
    val snap = state.adminSui
    val client = snap?.clients?.firstOrNull { it.id == clientId } ?: return
    val inbounds = snap.inbounds
    val scope = rememberCoroutineScope()
    var selected by remember(clientId) { mutableStateOf(client.inbounds.toSet()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val types = inbounds.map { it.type }.distinct().sorted()
    Dialog(onDismissRequest = { if (!busy) onClose() }) {
        GlassCard(Modifier.fillMaxWidth(), color = Color(0xFF0C1E32), line = Ab.lineBright) {
            Column(Modifier.heightIn(max = 720.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Eyebrow("S-UI · КОНФИГИ КЛИЕНТА", Ab.accent); Text(client.name, style = MaterialTheme.typography.titleLarge); Text("#" + client.id + " · " + client.linkedEmail.orEmpty().ifBlank { "без привязки к сайту" }, color = Ab.muted, style = MaterialTheme.typography.bodySmall) }; TinyIconButton(Icons.Rounded.Close, onClose) }
                Spacer(Modifier.height(8.dp)); Text("Отметь конфиги, которые должны быть у клиента. Можно удалить все текущие и создать новые с выбранным протоколом.", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                if (inbounds.isEmpty()) { Spacer(Modifier.height(10.dp)); EmptyMessage("В S-UI нет inbounds-конфигов") } else {
                    Spacer(Modifier.height(8.dp)); Text("Быстрый выбор протокола:", color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(5.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        types.forEach { type -> SuiChip(type.uppercase(), selected.isNotEmpty() && selected.all { id -> inbounds.firstOrNull { it.id == id }?.type == type }) { selected = inbounds.filter { it.type == type }.map { it.id }.toSet() } }
                        SuiChip("Все", selected.size == inbounds.size) { selected = inbounds.map { it.id }.toSet() }
                    }
                    Spacer(Modifier.height(8.dp))
                    inbounds.forEach { inb ->
                        val checked = selected.contains(inb.id)
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (checked) Ab.accent.copy(alpha = 0.12f) else Ab.bg.copy(alpha = 0.45f)).clickable(enabled = !busy) { selected = if (checked) selected - inb.id else selected + inb.id }.padding(horizontal = 6.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { on -> if (!busy) selected = if (on) selected + inb.id else selected - inb.id }, enabled = !busy)
                            Column(Modifier.weight(1f).padding(start = 3.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Pill(inb.type.uppercase(), Ab.violet); Spacer(Modifier.width(6.dp)); Text(inb.tag, color = Ab.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Text(":" + inb.listenPort + " · TLS #" + inb.tlsId + " · клиентов " + inb.usersCount, color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                err?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(12.dp)); PrimaryButton(if (busy) "Применяем…" else "Применить выбор (" + selected.size + ")", icon = Icons.Rounded.CheckCircle, modifier = Modifier.fillMaxWidth(), enabled = !busy, loading = busy, onClick = { scope.launch { busy = true; err = null; val ok = state.updateSuiClientConfigs(client.id, selected.sorted().toList()); if (ok) onClose() else err = "Не удалось сохранить выбранные конфиги"; busy = false } })
                Spacer(Modifier.height(7.dp)); SecondaryButton(if (confirmClear) "Нажми ещё раз — удалить все" else "Удалить все текущие конфиги", icon = Icons.Rounded.DeleteForever, modifier = Modifier.fillMaxWidth(), enabled = !busy && client.inbounds.isNotEmpty(), color = Ab.red, onClick = { if (!confirmClear) { confirmClear = true } else { confirmClear = false; scope.launch { busy = true; err = null; val ok = state.updateSuiClientConfigs(client.id, emptyList()); if (ok) onClose() else err = "Не удалось удалить конфиги"; busy = false } } })
                Spacer(Modifier.height(6.dp)); Text("Пустой выбор удалит все конфиги. Изменения сразу отправляются в S-UI и применяются к клиенту.", color = Ab.dim, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp)); Text("Закрыть", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onClose() }.padding(10.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
