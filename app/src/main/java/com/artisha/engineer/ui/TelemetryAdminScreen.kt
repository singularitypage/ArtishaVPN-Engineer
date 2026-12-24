package com.artisha.engineer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.data.TelemetryClient
import com.artisha.engineer.data.TelemetryUsageBucket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun AdminTelemetrySection(state: AppState, scope: CoroutineScope) {
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<TelemetryClient?>(null) }
    val list = state.adminTelemetry
    val detail = state.adminTelemetryDetail
    val vpnMaint = state.adminVpnMaintenance
    var vpnMaintEnabled by remember { mutableStateOf(false) }
    var vpnMaintMessage by remember { mutableStateOf("") }
    var vpnMaintBusy by remember { mutableStateOf(false) }
    LaunchedEffect(vpnMaint?.updatedAt) { vpnMaint?.let { vpnMaintEnabled = it.enabled; vpnMaintMessage = it.message } }

    LaunchedEffect(Unit) {
        state.loadAdminTelemetry()
        state.loadAdminVpnMaintenance()
        while (isActive) {
            delay(3000)
            state.loadAdminTelemetry(quiet = true)
            state.loadAdminVpnMaintenance()
            val id = openedId
            if (id != null) state.loadAdminTelemetryDetail(id, quiet = true)
        }
    }
    LaunchedEffect(openedId) {
        val id = openedId
        if (id != null) state.loadAdminTelemetryDetail(id)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLine("TELEMETRY · 3 ДНЯ", "Клиенты и логи") {
            TinyIconButton(Icons.Rounded.Refresh, {
                scope.launch {
                    state.loadAdminTelemetry()
                    openedId?.let { state.loadAdminTelemetryDetail(it) }
                    state.toast("Телеметрия обновлена")
                }
            }, tint = Ab.accent, contentDescription = "Обновить телеметрию")
        }
        Text(
            "Кто запустил Artisha Connect прямо сейчас: IP-адрес, устройство, ОС, версия, статус VPN и какой конфиг используется — свой или сторонний. Логи хранятся 3 дня, старые записи удаляются автоматически.",
            color = Ab.muted, style = MaterialTheme.typography.bodySmall,
        )
        state.adminTelemetryError?.let { ErrorBox(it) { scope.launch { state.loadAdminTelemetry() } } }
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            Text("Технические работы VPN", style = MaterialTheme.typography.titleMedium, color = Ab.ink)
            Text("Красная плашка в приложениях Artisha Connect. Если связь с сайтом пропадёт, приложение покажет её само. Это не меняет важный баннер главной.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Показывать техработы VPN", style = MaterialTheme.typography.bodyMedium, color = Ab.ink, modifier = Modifier.weight(1f))
                Switch(vpnMaintEnabled, { vpnMaintEnabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Ab.accent, uncheckedTrackColor = Ab.line))
            }
            Spacer(Modifier.height(7.dp))
            AppField(vpnMaintMessage, { vpnMaintMessage = it.take(280) }, "Текст для приложения", singleLine = false)
            Spacer(Modifier.height(8.dp))
            PrimaryButton(if (vpnMaintBusy) "Сохраняем…" else "Сохранить техработы VPN", loading = vpnMaintBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                scope.launch {
                    vpnMaintBusy = true
                    try { state.api.adminSetVpnMaintenance(vpnMaintEnabled, vpnMaintMessage); state.loadAdminVpnMaintenance(); state.toast("Технические работы VPN сохранены") }
                    catch (t: Throwable) { state.toast(t.message ?: "Ошибка") }
                    finally { vpnMaintBusy = false }
                }
            })
        }

        val t = list
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TelemetryStat("ВСЕГО", (t?.total ?: 0).toString(), Ab.accent, Modifier.weight(1f))
            TelemetryStat("ОНЛАЙН", (t?.online ?: 0).toString(), Ab.green, Modifier.weight(1f))
            TelemetryStat("С VPN", (t?.connected ?: 0).toString(), Ab.violet, Modifier.weight(1f))
        }
        if (state.adminTelemetryLoading && t == null) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ab.accent) }
        } else if (t != null && t.clients.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) { Text("Клиентов пока нет. Запустите Artisha Connect 2.4.0+ или обновлённый ПК-клиент — он появится здесь автоматически.", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
        }
        t?.clients?.forEach { c ->
            TelemetryClientCard(c, onOpen = { openedId = c.id }, onDelete = { confirmDelete = c })
        }
        InfoBanner("Обновление каждые 3 секунды. Авто-очистка: записи старше 3 дней удаляются при каждом heartbeat и открытии списка. Лог-файл мобильного клиента отправляется только по кнопке «Отправить лог разработчику».")
    }

    val del = confirmDelete
    if (del != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = Ab.surface,
            title = { Text("Удалить клиента и лог?", color = Ab.ink) },
            text = { Text((del.hostname.ifBlank { "Клиент" }) + " · " + del.ip + "\n\nЗапись и сохранённый лог будут удалены с сервера. Если приложение всё ещё онлайн, оно появится снова при следующем heartbeat.", color = Ab.soft) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    scope.launch {
                        if (state.deleteAdminTelemetry(del.id) && openedId == del.id) openedId = null
                    }
                }) { Text("Удалить", color = Ab.red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Отмена", color = Ab.soft) } },
        )
    }

    val id = openedId
    if (id != null) {
        val shown = detail?.takeIf { it.id == id }
        TelemetryLogDialog(
            client = shown,
            onClose = { openedId = null },
            onDelete = { if (shown != null) confirmDelete = shown else openedId = null },
            onBan = { shown?.let { c -> scope.launch { state.banAdminTelemetry(c.id, "Нарушение правил использования сервиса") } } },
            onUnban = { shown?.let { c -> scope.launch { state.unbanAdminTelemetry(c.id) } } },
        )
    }
}

@Composable
private fun TelemetryStat(label: String, value: String, color: Color, modifier: Modifier) {
    GlassCard(modifier, padding = 12.dp) {
        Eyebrow(label, color)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TelemetryClientCard(c: TelemetryClient, onOpen: () -> Unit, onDelete: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (c.isMobile) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer, null, tint = if (c.online) Ab.green else Ab.dim, modifier = Modifier.width(26.dp))
            Column(Modifier.weight(1f)) {
                Text(c.hostname.ifBlank { if (c.isMobile) "Android-устройство" else "Компьютер" }, color = Ab.ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (c.isMobile) "МОБИЛА" else "ПК") + "  ·  " + c.os, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Pill(if (c.online) "ОНЛАЙН" else "ОФЛАЙН", if (c.online) Ab.green else Ab.dim, solid = c.online)
        }
        Spacer(Modifier.height(8.dp))
        Text("IP " + c.ip + "  ·  Artisha " + c.version + "  ·  " + c.phase + "  ·  " + c.mode, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        if (c.isMobile) Text("Android " + c.androidVersion.ifBlank { "—" } + " (SDK " + c.androidSdk + ")  ·  сборка " + c.buildNumber.ifBlank { "—" } + "  ·  " + c.deviceModel.ifBlank { c.os }, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        if (c.banned) Text("⛔ УСТРОЙСТВО ЗАБЛОКИРОВАНО  ·  " + c.banReason, color = Ab.red, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Text("Конфиг: " + c.profile.ifBlank { "не выбран" } + "  ·  " + c.configProtocol + "  ·  " + c.configServer, color = Ab.ink, style = MaterialTheme.typography.bodySmall)
        Text(c.originLabel + "  ·  подписка: " + c.configSubscription.ifBlank { "—" }, color = if (c.configOrigin == "own") Ab.green else Ab.amber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text("Последний сигнал " + agoLabel(c.ago) + "  ·  лог " + c.logBytes + " Б" + (if (c.logsAt > 0) "  ·  отправлен " + agoLabel(Math.max(0, System.currentTimeMillis() / 1000 - c.logsAt)) else "  ·  ещё не отправлялся"), color = Ab.dim, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Открыть лог", onOpen, Modifier.weight(1f), icon = Icons.Rounded.Description)
            SecondaryButton("Удалить", onDelete, Modifier.weight(1f), icon = Icons.Rounded.DeleteOutline, color = Ab.red)
        }
    }
}

private fun agoLabel(seconds: Long): String {
    val s = maxOf(0L, seconds)
    return when {
        s < 5 -> "только что"
        s < 60 -> s.toString() + " с назад"
        s < 3600 -> (s / 60).toString() + " мин назад"
        s < 86400 -> (s / 3600).toString() + " ч назад"
        else -> (s / 86400).toString() + " дн назад"
    }
}

@Composable
private fun TelemetryLogDialog(client: TelemetryClient?, onClose: () -> Unit, onDelete: () -> Unit, onBan: () -> Unit, onUnban: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(10.dp).heightIn(max = 760.dp),
            shape = RoundedCornerShape(22.dp), color = Ab.bg,
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Лог клиента", color = Ab.ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TinyIconButton(Icons.Rounded.Close, onClose, tint = Ab.soft, contentDescription = "Закрыть лог")
                }
                if (client == null) {
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ab.accent) }
                } else {
                    Text(client.hostname + "  ·  " + client.ip + "  ·  " + client.os + "  ·  Artisha " + client.version, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    Text(client.originLabel + "  ·  " + client.profile + "  ·  " + client.configServer + "  ·  " + client.configProtocol, color = Ab.amber, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    if (client.banned) Text("⛔ Доступ к устройству ограничен: " + client.banReason, color = Ab.red, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("HW " + client.hardwareId.ifBlank { "ещё не прислан" } + "  ·  Android " + client.androidVersion.ifBlank { "—" } + " (SDK " + client.androidSdk + ")  ·  сборка " + client.buildNumber.ifBlank { "—" }, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    Text("Модель: " + client.deviceModel.ifBlank { "—" } + "  ·  VPN-детект: " + client.alertCount + " событий" + (if (client.lastAlertAt > 0) "  ·  последнее " + dateTime(client.lastAlertAt) else ""), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    UsageHistoryChart(client.history)
                    val samples = client.history.sumOf { it.samples }; val connSamples = client.history.sumOf { it.connected }
                    Text("Присутствие ≈ " + (samples * 15 / 60) + " мин  ·  с VPN ≈ " + (connSamples * 15 / 60) + " мин  ·  история хранится 3 дня", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    val recentEvents = client.events.takeLast(8).reversed()
                    if (recentEvents.isNotEmpty()) Text(recentEvents.joinToString("\n") { dateTime(it.at) + "  ·  " + it.text }, color = Ab.soft, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Spacer(Modifier.height(8.dp))
                    val lines = remember(client.id, client.logs) { client.logs.replace("\r\n", "\n").split("\n") }
                    if (client.logs.isBlank()) {
                        Text("Клиент ещё не отправлял лог. В мобильном приложении попросите пользователя нажать «Журнал → Отправить лог разработчику».", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Surface(Modifier.fillMaxWidth().weight(1f, fill = false), color = Ab.bg2, shape = RoundedCornerShape(12.dp)) {
                            LazyColumn(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                items(lines) { line -> Text(line, color = if (line.contains("[ERROR]")) Ab.red else Ab.soft, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp) }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Закрыть", onClose, Modifier.weight(1f))
                        SecondaryButton("Удалить клиента и лог", onDelete, Modifier.weight(1f), color = Ab.red)
                    }
                    Spacer(Modifier.height(7.dp))
                    if (!client.banned) SecondaryButton("Заблокировать устройство", onBan, Modifier.fillMaxWidth(), icon = Icons.Rounded.Block, color = Ab.red)
                    else SecondaryButton("Разблокировать устройство", onUnban, Modifier.fillMaxWidth(), icon = Icons.Rounded.LockOpen, color = Ab.green)
                }
            }
        }
    }
}

@Composable
private fun UsageHistoryChart(history: List<TelemetryUsageBucket>) {
    val nowHour = System.currentTimeMillis() / 3600000L
    val all = FloatArray(72); val conn = FloatArray(72)
    history.forEach { h ->
        val i = (h.at / 3600000L - (nowHour - 71)).toInt()
        if (i in 0..71) { all[i] += h.samples.toFloat(); conn[i] += h.connected.toFloat() }
    }
    val maxValue = maxOf(1f, all.maxOrNull() ?: 0f)
    Column {
        Canvas(Modifier.fillMaxWidth().height(104.dp)) {
            val bw = size.width / 72f
            for (i in 0..71) {
                if (all[i] <= 0f) continue
                val bh = all[i] / maxValue * size.height
                drawRect(Ab.accent.copy(alpha = 0.7f), Offset(i * bw, size.height - bh), Size(maxOf(1f, bw - 1f), bh))
                if (conn[i] > 0f) { val ch = conn[i] / maxValue * size.height; drawRect(Ab.green, Offset(i * bw, size.height - ch), Size(maxOf(1f, bw - 1f), ch)) }
            }
        }
        Text("72 часа: синий — приложение запущено, зелёный — VPN подключён. История появится после первого сигнала.", color = Ab.muted, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
    }
}
