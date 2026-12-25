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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.BuildConfig
import com.artisha.engineer.ota.AppUpdater
import com.artisha.engineer.ota.OtaPhase
import java.util.Locale

@Composable
fun UpdateBanner(state: AppState) {
    val ctx = LocalContext.current
    val ota by AppUpdater.get(ctx).state.collectAsState()
    val active = ota.phase == OtaPhase.DOWNLOADING || ota.phase == OtaPhase.VERIFYING || ota.phase == OtaPhase.INSTALLING || ota.phase == OtaPhase.AWAITING_CONFIRMATION
    if (ota.phase == OtaPhase.AVAILABLE || ota.phase == OtaPhase.READY_TO_INSTALL || active) {
        val manifest = ota.manifest ?: return
        GlassCard(modifier = Modifier.clickable { state.updatesOpen = true }, color = Ab.mixGreen, line = Ab.green.copy(alpha = 0.28f), padding = 14.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.SystemUpdate, Ab.green, 36.dp); Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(when (ota.phase) { OtaPhase.AVAILABLE -> "Доступно обновление"; OtaPhase.DOWNLOADING -> "Скачиваем обновление"; OtaPhase.VERIFYING -> "Проверяем обновление"; OtaPhase.AWAITING_CONFIRMATION -> "Подтвердите установку"; else -> "Устанавливаем обновление" }, style = MaterialTheme.typography.titleSmall, color = Ab.ink)
                    Text("Artisha Continuum Engineer " + manifest.versionName + if (ota.phase == OtaPhase.DOWNLOADING) " · " + (ota.progress * 100f).toInt() + "%" else "", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Ab.green)
            }
        }
    }
}

@Composable
fun UpdateDialog(state: AppState) {
    val ctx = LocalContext.current
    val updater = remember { AppUpdater.get(ctx.applicationContext) }
    val ota by updater.state.collectAsState()
    LaunchedEffect(Unit) { if (ota.phase == OtaPhase.IDLE) updater.checkForUpdates() }
    Dialog(onDismissRequest = { state.updatesOpen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 28.dp), contentAlignment = Alignment.Center) {
            GlassCard(Modifier.fillMaxWidth().heightIn(max = 720.dp), color = Color(0xFF0A1B2C), line = Ab.lineBright, padding = 18.dp) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.SystemUpdate, Ab.green, 40.dp); Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) { Eyebrow("OTA · GITHUB RELEASES", Ab.green); Text("Обновление приложения", style = MaterialTheme.typography.titleLarge) }
                        TinyIconButton(Icons.Rounded.Close, { state.updatesOpen = false })
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Установлено: " + BuildConfig.VERSION_NAME + "  ·  build " + BuildConfig.VERSION_CODE, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    Text("HTTPS · SHA-256 · подпись · системный PackageInstaller без выбора файла", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(14.dp))
                    when (ota.phase) {
                        OtaPhase.IDLE, OtaPhase.CHECKING -> { LoadingBox(Modifier.height(90.dp)); Text("Проверяем последнюю версию…", color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
                        OtaPhase.UP_TO_DATE -> {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, tint = Ab.green); Spacer(Modifier.width(8.dp)); Text("Установлена последняя версия", style = MaterialTheme.typography.titleMedium) }
                            Spacer(Modifier.height(6.dp)); Text("Artisha Continuum Engineer " + BuildConfig.VERSION_NAME + " — проверено только что.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp)); SecondaryButton("Проверить ещё раз", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { updater.checkForUpdates() })
                        }
                        OtaPhase.AVAILABLE -> {
                            val m = ota.manifest
                            Text("Доступно обновление", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp)); Text(m?.versionName ?: "—", style = MaterialTheme.typography.displayMedium, color = Ab.accent)
                            Spacer(Modifier.height(5.dp)); Text("Размер: " + bytesHuman(m?.apk?.sizeBytes ?: ota.totalBytes) + (m?.publishedAt?.let { " · " + it.take(10) } ?: ""), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            m?.notes?.let { Spacer(Modifier.height(10.dp)); GlassCard(padding = 12.dp) { Text(it, color = Ab.soft, style = MaterialTheme.typography.bodySmall) } }
                            Spacer(Modifier.height(12.dp)); PrimaryButton("Обновить приложение", icon = Icons.Rounded.SystemUpdate, onClick = { updater.downloadUpdate(autoInstall = true) })
                            Spacer(Modifier.height(7.dp)); Text("Одно нажатие: скачаем, проверим и сразу передадим в системный установщик. Прогресс появится в статус-баре.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(7.dp)); SecondaryButton("Проверить ещё раз", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { updater.checkForUpdates() })
                        }
                        OtaPhase.DOWNLOADING -> {
                            Text("Скачиваем обновление…", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(10.dp)); ProgressBar(ota.progress, Ab.accent); Spacer(Modifier.height(8.dp))
                            val percent = (ota.progress * 100f).toInt(); Text(String.format(Locale.US, "%d%% · %s из %s", percent, bytesHuman(ota.downloadedBytes), bytesHuman(ota.totalBytes)), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp)); Text("Прогресс виден в статус-баре. Можно свернуть приложение — загрузка продолжится.", color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(8.dp)); LoadingBox(Modifier.height(44.dp))
                        }
                        OtaPhase.VERIFYING -> {
                            LoadingBox(Modifier.height(70.dp)); Text("Проверяем SHA-256 и подпись APK…", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(5.dp)); Text("После проверки установка начнётся автоматически.", color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                        OtaPhase.READY_TO_INSTALL -> {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.VerifiedUser, null, tint = Ab.green); Spacer(Modifier.width(8.dp)); Text("Готово к установке", style = MaterialTheme.typography.titleLarge) }
                            Spacer(Modifier.height(5.dp)); val m = ota.manifest; Text("Artisha Continuum Engineer " + (m?.versionName ?: "—") + " · " + bytesHuman(ota.totalBytes) + " · SHA-256 подтверждена, подпись совпадает.", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp)); PrimaryButton("Установить обновление", icon = Icons.Rounded.InstallMobile, onClick = { val opened = updater.installUpdate(ctx); if (!opened) state.toast("Разрешите установку из этого приложения и вернитесь обратно.") })
                            Spacer(Modifier.height(8.dp)); Text("Откроется одно системное подтверждение «Обновить», без выбора APK и без пути к файлу.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        OtaPhase.INSTALLING -> {
                            LoadingBox(Modifier.height(70.dp)); Text("Устанавливаем обновление…", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(5.dp)); Text("Передаём проверенный пакет в PackageInstaller. Приложение обновится на месте.", color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                        OtaPhase.AWAITING_CONFIRMATION -> {
                            Text("Подтвердите установку", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(6.dp)); Text("Системное окно уже открыто. Нажмите «Обновить» — приложение перезапустится с новой версией. Путь к файлу не показывается.", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(10.dp)); LoadingBox(Modifier.height(44.dp))
                        }
                        OtaPhase.INSTALLED -> { Icon(Icons.Rounded.CheckCircle, null, tint = Ab.green); Text("Обновление установлено", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(5.dp)); Text("Приложение перезапустится с версией " + (ota.manifest?.versionName ?: "") + ".", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
                        OtaPhase.ERROR -> {
                            ErrorBox(ota.error ?: "Ошибка проверки обновлений")
                            Spacer(Modifier.height(10.dp))
                            val m = ota.manifest
                            if (m != null && m.isNewerThan(BuildConfig.VERSION_CODE)) PrimaryButton("Повторить обновление", icon = Icons.Rounded.Download, onClick = { updater.downloadUpdate(autoInstall = true) })
                            else PrimaryButton("Проверить снова", icon = Icons.Rounded.Refresh, onClick = { updater.checkForUpdates() })
                        }
                    }
                    Spacer(Modifier.height(14.dp)); HorizontalDivider(color = Ab.line); Spacer(Modifier.height(10.dp))
                    Text("Открыть релизы на GitHub", color = Ab.accent, modifier = Modifier.fillMaxWidth().clickable { state.openUrl(BuildConfig.UPDATE_REPO_URL + "/releases") }.padding(vertical = 6.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    Text("Обновления проверяются автоматически при запуске. Статус загрузки и установки виден в статус-баре.", color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
