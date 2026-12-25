package com.artisha.engineer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artisha.engineer.AppState
import com.artisha.engineer.BuildConfig
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.MonitorMetrics
import com.artisha.engineer.data.MonitorPayload
import com.artisha.engineer.data.MonitorSample
import com.artisha.engineer.data.TelegramStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun GuestRoot(state: AppState) {
    var telegram by rememberSaveable { mutableStateOf(false) }
    if (telegram) TelegramLoginScreen(state, onBack = { telegram = false })
    else LandingScreen(state, onTelegram = { telegram = true })
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, tint: Color = Ab.accent) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        IconTile(icon, tint); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium, color = Ab.ink); Spacer(Modifier.height(3.dp)); Text(text, style = MaterialTheme.typography.bodySmall, color = Ab.muted) }
    }
}

@Composable
fun LandingScreen(state: AppState, onTelegram: () -> Unit) { AppBackground { LandingContent(state, onTelegram) } }

@Composable
private fun LandingContent(state: AppState, onTelegram: () -> Unit) {
    val scope = rememberCoroutineScope()
    var invite by rememberSaveable { mutableStateOf("") }
    var inviteOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (isActive) { delay(4000); state.refreshMonitorOnly() } }
    val metrics = state.monitor?.metrics
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().imePadding(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 34.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BraNdHeader()
                Spacer(Modifier.weight(1f))
                if (metrics != null) Pill(if (metrics.online) "ONLINE" else "OFFLINE", if (metrics.online) Ab.green else Ab.red)
            }
        }
        item {
            Column { Eyebrow("ARTISHA CONTINUUM · ANDROID"); Spacer(Modifier.height(10.dp)); Text("Личный кабинет, который всегда с тобой.", style = MaterialTheme.typography.displayLarge, color = Ab.ink); Spacer(Modifier.height(12.dp)); Text("Тот же аккаунт, что и на сайте. Ключ, подписка, мониторинг и управление — в одном нативном приложении.", style = MaterialTheme.typography.bodyLarge, color = Ab.soft); Spacer(Modifier.height(12.dp)); Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(if (metrics?.online == true) Ab.green else Ab.muted); Spacer(Modifier.width(7.dp)); Text(if (metrics?.online == true) "Узел ARTISHA-01 · доступен" else "Узел ARTISHA-01 · проверяем…", style = MaterialTheme.typography.labelMedium, color = Ab.soft) } }
        }
        state.monitor?.maintenance?.let { mm -> if (mm.enabled) item { GlassCard(color = Ab.mixAmber, line = Ab.amber.copy(alpha = 0.3f), padding = 14.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Warning, null, tint = Ab.amber); Spacer(Modifier.width(10.dp)); Column { Eyebrow("ВАЖНЫЙ БАННЕР", Ab.amber); Text(mm.message, style = MaterialTheme.typography.bodySmall, color = Ab.soft) } } } } }
        item {
            GlassCard(color = Color(0xFF10283F), line = Ab.lineBright) {
                Eyebrow("ВХОД В АККАУНТ"); Spacer(Modifier.height(5.dp)); Text("Продолжить с тем же аккаунтом", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(6.dp))
                Text("Google или Telegram — как на сайте. Для Google откроется браузер, после подтверждения ты автоматически вернёшься в приложение.", style = MaterialTheme.typography.bodySmall, color = Ab.soft); Spacer(Modifier.height(16.dp))
                val auth = state.authMethods
                if (auth != null && auth.google) { PrimaryButton("Войти через Google", icon = Icons.Rounded.AccountCircle, onClick = { state.startGoogleAuth(if (inviteOpen) invite else "") }) } else if (auth == null) { LoadingBox(Modifier.height(52.dp)) } else { Text("Вход через Google сейчас недоступен", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(9.dp))
                if (!inviteOpen) { Text("У меня есть код-приглашение", color = Ab.accent, modifier = Modifier.clickable { inviteOpen = true }, style = MaterialTheme.typography.labelMedium) } else { AppField(invite, { invite = it }, "Код-приглашение", placeholder = "Вставь ссылку или код"); Spacer(Modifier.height(6.dp)); Text("Код применится только к новому аккаунту Google.", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(12.dp)); HorizontalDivider(color = Ab.line); Spacer(Modifier.height(12.dp))
                val telegramOK = auth?.telegram != false
                if (telegramOK) SecondaryButton("Войти через Telegram", icon = Icons.Rounded.Send, modifier = Modifier.fillMaxWidth(), onClick = onTelegram)
                state.authNotice?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)) }
                state.bootError?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)) }
                Spacer(Modifier.height(12.dp)); Text("Продолжая, ты соглашаешься с правилами сервиса.", style = MaterialTheme.typography.bodySmall, color = Ab.dim)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { Text("Условия", color = Ab.accent, modifier = Modifier.clickable { state.openUrl(BuildConfig.SITE_URL + "/terms") }, style = MaterialTheme.typography.labelMedium); Text("Конфиденциальность", color = Ab.accent, modifier = Modifier.clickable { state.openUrl(BuildConfig.SITE_URL + "/privacy") }, style = MaterialTheme.typography.labelMedium) }
            }
        }
        item { SectionLine("СЕТЬ В РЕАЛЬНОМ ВРЕМЕНИ", "Узел ARTISHA-01") }
        item { MonitorCard(metrics) }
        item {
            GlassCard {
                Eyebrow("ВОЗМОЖНОСТИ"); Spacer(Modifier.height(4.dp)); Text("Всё, что было на сайте", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(16.dp))
                FeatureRow(Icons.Rounded.Key, "Личный ключ и подписка", "Использование, остаток лимита, срок действия, ссылки VLESS / Trojan и QR-код для Artisha Connect.", Ab.accent); Spacer(Modifier.height(15.dp))
                FeatureRow(Icons.Rounded.QrCode2, "Ключ можно перевыпустить", "Старый ключ удаляется, новый выпускается в S-UI и сразу подхватывает твои лимиты и срок.", Ab.violet); Spacer(Modifier.height(15.dp))
                FeatureRow(Icons.Rounded.AdminPanelSettings, "Панель разработчика", "Если у тебя есть права администратора: пользователи, приглашения, лимиты, live-мониторинг и важный баннер.", Ab.green)
            }
        }
        state.androidLatest?.let { latest -> if (latest.ok) item {
            GlassCard(color = Ab.mixBlue, line = Ab.blue.copy(alpha = 0.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { IconTile(Icons.Rounded.PhoneAndroid, Ab.blue); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Eyebrow("ОФИЦИАЛЬНЫЙ КЛИЕНТ", Ab.blue); Text("Artisha Connect " + latest.versionName, style = MaterialTheme.typography.titleLarge); Text(bytesHuman(latest.sizeBytes) + " · Android", color = Ab.muted, style = MaterialTheme.typography.bodySmall) } }
                Spacer(Modifier.height(12.dp)); SecondaryButton("Скачать последний APK", icon = Icons.Rounded.Download, modifier = Modifier.fillMaxWidth(), onClick = { state.openUrl(latest.downloadUrl) })
            }
        } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Artisha Continuum Engineer " + BuildConfig.VERSION_NAME, color = Ab.dim, style = MaterialTheme.typography.bodySmall); Text("API " + (state.status?.version ?: "—"), color = Ab.dim, style = MaterialTheme.typography.bodySmall) } }
    }
}

@Composable
private fun Sparkline(samples: List<MonitorSample>, modifier: Modifier = Modifier, color: Color = Ab.accent) {
    Canvas(modifier) {
        if (samples.size < 2) return@Canvas
        val maxLat = samples.maxOf { it.latencyMs }.coerceAtLeast(1.0)
        val path = Path()
        samples.forEachIndexed { i, s ->
            val x = size.width * i / (samples.size - 1).toFloat()
            val y = size.height - (s.latencyMs / maxLat * size.height * 0.86 + 2.0).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MonitorCard(metrics: MonitorMetrics?) {
    if (metrics == null) { GlassCard { LoadingBox(Modifier.height(80.dp)) }; return }
    GlassCard(color = if (metrics.online) Color(0xFF0C2337) else Ab.mixRed, line = if (metrics.online) Ab.accent.copy(alpha = 0.28f) else Ab.red.copy(alpha = 0.3f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { StatusDot(if (metrics.online) Ab.green else Ab.red); Spacer(Modifier.width(8.dp)); Text(if (metrics.online) "ONLINE" else "OFFLINE", color = if (metrics.online) Ab.green else Ab.red, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp); Spacer(Modifier.weight(1f)); Text("обновлено сейчас", color = Ab.dim, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(16.dp)); Row(verticalAlignment = Alignment.Bottom) { Text(String.format(java.util.Locale.US, "%.1f", metrics.coreLatencyMs ?: 0.0), style = MaterialTheme.typography.displayLarge, color = Ab.ink); Spacer(Modifier.width(5.dp)); Text("мс", style = MaterialTheme.typography.titleMedium, color = Ab.muted, modifier = Modifier.padding(bottom = 5.dp)) }
        Text("Пинг до ядра S-UI · замер каждую секунду", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp)); Sparkline(metrics.history.takeLast(70), Modifier.fillMaxWidth().height(52.dp), if (metrics.online) Ab.accent else Ab.red)
        Spacer(Modifier.height(14.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            MetricTile("Доступность", String.format(java.util.Locale.US, "%.1f", metrics.availabilityPercent ?: 0.0) + "%", "за " + metrics.observationHours.toInt() + " ч", Ab.green, Modifier.weight(1f))
            MetricTile("Замеров", metrics.sampleCount.toString(), "в истории", Ab.violet, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp)); val up = metrics.tcp.values.count { it }; val all = metrics.tcp.size
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Lan, null, tint = Ab.muted, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)); Text("TCP-порты: " + up + " / " + all + " отвечают", color = Ab.soft, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun TelegramLoginScreen(state: AppState, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var start by remember { mutableStateOf<TelegramStart?>(null) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(round) {
        loading = true; err = null; statusMsg = null; code = ""
        try { start = state.api.telegramStart() } catch (t: Throwable) { err = t.message } finally { loading = false }
    }
    LaunchedEffect(start?.nonce) {
        val nonce = start?.nonce ?: return@LaunchedEffect
        while (isActive) {
            delay(2200)
            try { val o = state.api.telegramStatus(nonce); val st = o.optString("state"); if (st == "confirmed") { state.reloadMe(); state.toast("Вход через Telegram выполнен"); return@LaunchedEffect } else if (st == "expired") { statusMsg = "Код истёк. Запроси новый." } }
            catch (_: Throwable) {}
        }
    }
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 18.dp)) {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) { TinyIconButton(Icons.Rounded.ArrowBack, onBack); Spacer(Modifier.width(10.dp)); BraNdHeader("ВХОД ЧЕРЕЗ TELEGRAM") }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp)) {
                Text("Код из Telegram", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(6.dp)); Text("Открой бота @artishavpn_bot по кнопке ниже и нажми Start. Он пришлёт шестизначный код — введи его здесь.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium); Spacer(Modifier.height(18.dp))
                if (loading) GlassCard { LoadingBox(Modifier.height(90.dp)) } else if (start != null) {
                    GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { IconTile(Icons.Rounded.Send, Ab.blue); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Шаг 1 · Открой Telegram", style = MaterialTheme.typography.titleMedium); Text("Бот @" + (start?.url?.substringAfter("t.me/")?.substringBefore("?") ?: "artishavpn_bot"), color = Ab.muted, style = MaterialTheme.typography.bodySmall) } }; Spacer(Modifier.height(12.dp)); PrimaryButton("Открыть Telegram", icon = Icons.Rounded.OpenInNew, onClick = { state.openUrl(start!!.url) }) }
                    Spacer(Modifier.height(16.dp)); GlassCard { Text("Шаг 2 · Введи код из сообщения", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(10.dp)); AppField(code, { code = it.filter { c -> c.isDigit() }.take(6) }, "Код из Telegram", keyboardType = KeyboardType.NumberPassword); Spacer(Modifier.height(10.dp)); PrimaryButton("Войти", enabled = code.length == 6, loading = busy, onClick = { scope.launch { busy = true; err = null; try { val res = state.api.telegramCode(start!!.nonce, code); if (res.ok) { val ok = state.reloadMe(); if (!ok) err = state.lastError ?: "Не удалось загрузить профиль" } else err = "Не удалось войти" } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } }) }
                } else { ErrorBox(err ?: "Не удалось получить код Telegram", onRetry = { round++ }) }
                err?.let { if (start != null) { Spacer(Modifier.height(10.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) } }
                statusMsg?.let { Spacer(Modifier.height(8.dp)); Text(it, color = Ab.amber, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(14.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text("Не пришёл код?", color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.width(6.dp)); Text("Запросить заново", color = Ab.accent, modifier = Modifier.clickable { round++ }, style = MaterialTheme.typography.labelMedium) }; Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun OnboardingScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    val user = state.me?.user
    var name by rememberSaveable { mutableStateOf(user?.realName?.ifBlank { user?.name ?: "" } ?: "") }
    var consent by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(16.dp)); BraNdHeader("ЗАВЕРШЕНИЕ НАСТРОЙКИ"); Spacer(Modifier.height(30.dp))
            Eyebrow("ПОСЛЕДНИЙ ШАГ"); Spacer(Modifier.height(8.dp)); Text("Представься по-настоящему", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(8.dp)); Text("Это имя увидит администратор при одобрении доступа. Используй своё настоящее имя — аккаунты проверяются по правилам сервиса.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp)); GlassCard { AppField(name, { name = it.take(80) }, "Настоящее имя", placeholder = "Например, Артур Шевцов"); Spacer(Modifier.height(12.dp)); Row(verticalAlignment = Alignment.Top) { Checkbox(consent, { consent = it }, colors = CheckboxDefaults.colors(checkedColor = Ab.accent, uncheckedColor = Ab.muted, checkmarkColor = Color(0xFF031322))); Spacer(Modifier.width(4.dp)); Text("Подтверждаю, что имя настоящее, и согласен с правилами модерации аккаунта.", color = Ab.soft, style = MaterialTheme.typography.bodySmall) } }
            Spacer(Modifier.height(14.dp)); err?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(8.dp)) }
            PrimaryButton("Сохранить и продолжить", enabled = name.trim().length >= 2 && consent, loading = busy, onClick = { scope.launch { busy = true; err = null; try { state.me = state.api.profileRegister(name.trim()); state.toast("Анкета сохранена") } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } })
            Spacer(Modifier.height(16.dp)); Text("Адрес аккаунта: " + (user?.email ?: ""), color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()); Spacer(Modifier.height(12.dp)); Text("Выйти из аккаунта", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable { scope.launch { state.logout() } }, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium); Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun AwaitCodeScreen(state: AppState, onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val me = state.me
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(16.dp)); BraNdHeader("ОДОБРЕНИЕ ДОСТУПА"); Spacer(Modifier.height(30.dp)); IconTile(Icons.Rounded.Lock, Ab.amber, 56.dp); Spacer(Modifier.height(14.dp)); Text("Доступ ожидает одобрения", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(8.dp)); Text("Администратор проверит анкету. При одобрении без кода доступ откроется сам — статус проверяется каждую секунду. Код нужен только если администратор выдаст его.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp)); GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(Ab.amber); Spacer(Modifier.width(8.dp)); Text("Аккаунт " + (me?.user?.email ?: ""), color = Ab.soft, style = MaterialTheme.typography.bodySmall) }; Spacer(Modifier.height(14.dp)); AppField(code, { code = it.filter { c -> c.isDigit() }.take(6) }, "Одноразовый код", keyboardType = KeyboardType.NumberPassword); Spacer(Modifier.height(10.dp)); PrimaryButton("Активировать доступ", enabled = code.length == 6, loading = busy, onClick = { scope.launch { busy = true; err = null; try { state.me = state.api.redeem(code); state.toast("Доступ активирован") } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } }); Spacer(Modifier.height(8.dp)); Text(if (me?.user?.accessCodeIssued == true) "Код уже выдан — введи его в течение 30 минут." else "Ожидаем одобрения. Статус обновляется автоматически каждую секунду.", color = Ab.muted, style = MaterialTheme.typography.bodySmall); err?.let { Spacer(Modifier.height(8.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) } }
            Spacer(Modifier.height(12.dp)); SecondaryButton("Обновить статус", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { val ok = state.reloadMe(); if (ok) state.toast("Статус обновлён") } }); Spacer(Modifier.height(8.dp)); Text("Выйти", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable { onLogout() }.padding(12.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun RejectedScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp)); BraNdHeader("ДОСТУП ЗАКРЫТ"); Spacer(Modifier.height(30.dp)); IconTile(Icons.Rounded.Block, Ab.red, 56.dp); Spacer(Modifier.height(14.dp)); Text("Заявка отклонена", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(8.dp)); Text(state.me?.user?.rejectionReason?.ifBlank { "Администратор отклонил заявку на доступ." } ?: "Администратор отклонил заявку на доступ.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(14.dp)); Text("Статус проверяется автоматически каждую секунду. Если администратор пересмотрит решение, доступ откроется без обновления страницы.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(18.dp)); SecondaryButton("Проверить снова", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.reloadMe() } }); Spacer(Modifier.height(10.dp)); SecondaryButton("Выйти из аккаунта", icon = Icons.Rounded.Logout, color = Ab.red, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.logout() } })
        }
    }
}

@Composable
fun SuspendedScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(16.dp)); BraNdHeader("ДОСТУП ПРИОСТАНОВЛЕН"); Spacer(Modifier.height(30.dp)); IconTile(Icons.Rounded.Block, Ab.red, 56.dp); Spacer(Modifier.height(14.dp)); Text("Доступ приостановлен", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(8.dp)); Text("Аккаунт временно ограничен. Напиши в поддержку через Telegram-бота — администратор проверит состояние.", color = Ab.soft, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp)); PrimaryButton("Написать в поддержку", icon = Icons.Rounded.Send, onClick = { state.openUrl("https://t.me/artishavpn_bot") }); Spacer(Modifier.height(10.dp)); SecondaryButton("Проверить снова", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.reloadMe() } }); Spacer(Modifier.height(20.dp)); Text("Выйти из аккаунта", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable { scope.launch { state.logout() } }, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
        }
    }
}
