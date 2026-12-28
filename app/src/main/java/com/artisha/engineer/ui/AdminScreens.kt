package com.artisha.engineer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminBackupAccessLink
import com.artisha.engineer.data.AdminLive
import com.artisha.engineer.data.AdminUser
import com.artisha.engineer.data.AdminUserConfigs
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.AuditEntry
import com.artisha.engineer.data.BACKUP_ACCESS_DEFAULT_TITLE
import com.artisha.engineer.data.PlanInfo
import com.artisha.engineer.data.currentPlan
import com.artisha.engineer.data.defaultPlanCatalog
import com.artisha.engineer.data.initialPlanDays
import com.artisha.engineer.data.recipientNames
import com.artisha.engineer.data.validateBackupAccessDraft
import com.artisha.engineer.data.validatePlanChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil

internal const val ADMIN_SECTION_TABS_TAG = "admin-section-tabs"
private const val PLAN_OPTION_TAG_PREFIX = "plan-option-"
internal const val BACKUP_EDITOR_TITLE_TAG = "backup-editor-title"
internal const val BACKUP_EDITOR_URL_TAG = "backup-editor-url"
internal const val BACKUP_EDITOR_SEARCH_TAG = "backup-editor-search"
internal const val BACKUP_RECIPIENT_TAG_PREFIX = "backup-recipient-"

private enum class AdminSection(val label: String) {
    Overview("Обзор"),
    Users("Люди"),
    Invites("Инвайты"),
    Live("Live"),
    Sui("S-UI"),
    Support("Поддержка"),
    Banner("Баннер"),
    Devices("Клиенты"),
    Backup("Резервный доступ"),
}

/**
 * Engineer developer panel, redesigned after the official Artisha СБП mobile admin
 * (artishavpn-go/templates/index.gohtml + static/app.css): fixed brand header, breadcrumb line,
 * "Панель разработчика." hero with status terminal, pill quick-nav and glass panels.
 */
@Composable
fun AdminRoot(state: AppState) {
    val scope = rememberCoroutineScope()
    // Persist the section by name (not by ordinal) so a restored panel always resolves to a real tab.
    var sectionName by rememberSaveable { mutableStateOf(AdminSection.Overview.name) }
    val section = AdminSection.entries.firstOrNull { it.name == sectionName } ?: AdminSection.Overview
    var lastRefresh by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { state.loadAdmin(); state.loadAdminLive(); state.loadAdminSui(); state.loadAdminTelemetry(); lastRefresh = System.currentTimeMillis() }
    LaunchedEffect(state.adminSupportOpenId) { if (state.adminSupportOpenId != null) sectionName = AdminSection.Support.name }
    LaunchedEffect(section) {
        when (section) {
            AdminSection.Sui -> state.loadAdminSui()
            AdminSection.Support -> state.loadAdminSupport()
            AdminSection.Devices -> state.loadAdminTelemetry()
            AdminSection.Backup -> {
                state.loadAdminBackupAccess()
                if (state.adminOverview == null) state.loadAdmin()
            }
            else -> Unit
        }
    }
    fun refreshAll() {
        scope.launch {
            state.loadAdmin(); state.loadAdminLive(); state.loadAdminSui(); state.loadAdminTelemetry()
            if (section == AdminSection.Support) state.loadAdminSupport()
            if (section == AdminSection.Backup) state.loadAdminBackupAccess()
            lastRefresh = System.currentTimeMillis()
            state.toast("Данные обновлены")
        }
    }
    ProvideAdminSkin {
        Column(Modifier.fillMaxSize()) {
            AdminTopBar(state, onRefresh = { refreshAll() })
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 15.dp)) {
                AdminBreadcrumb()
                AdminHero(state, lastRefresh)
                Spacer(Modifier.height(16.dp))
                AdminSectionTabs(selected = section, onSelect = { sectionName = it.name })
                Spacer(Modifier.height(9.dp))
                SecondaryButton(
                    if (state.suiPanelLoading) "Открываем S-UI панель…" else "Открыть S-UI панель",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.suiPanelLoading,
                    onClick = { scope.launch { state.openSuiPanel() } },
                )
                Spacer(Modifier.height(14.dp))
                state.adminError?.let {
                    ErrorBox(it) { scope.launch { state.loadAdmin(); state.loadAdminLive() } }
                    Spacer(Modifier.height(12.dp))
                }
                when (section) {
                    AdminSection.Overview -> AdminOverviewSection(state, scope)
                    AdminSection.Users -> AdminUsersSection(state, scope)
                    AdminSection.Invites -> AdminInvitesSection(state, scope)
                    AdminSection.Live -> AdminLiveSection(state, scope)
                    AdminSection.Sui -> AdminSuiSection(state, scope)
                    AdminSection.Support -> AdminSupportSection(state, scope)
                    AdminSection.Banner -> AdminBannerSection(state, scope)
                    AdminSection.Devices -> AdminTelemetrySection(state, scope)
                    AdminSection.Backup -> AdminBackupAccessSection(state, scope)
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

/**
 * One scrollable tab strip. Selection is the only persistent highlight; the pressed tint exists
 * strictly while a pointer is down and the focus ring strictly while keyboard-focused. We draw
 * those states ourselves (indication = null) so Material's default ripple/state layer cannot
 * leave an extra "selected-looking" pill behind after a tap, swipe-cancel or hover.
 *
 * Styling follows the website's `.admin-quick-nav` pills, with the active one using the site's
 * `.btn-primary` cyan→blue gradient so the current section stays obvious on a small screen.
 */
@Composable
private fun AdminSectionTabs(selected: AdminSection, onSelect: (AdminSection) -> Unit) {
    val entries = AdminSection.entries
    val listState = rememberLazyListState()
    LaunchedEffect(listState, selected) {
        // Wait for the first layout so a restored/deep-linked section can be revealed immediately.
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == selected.ordinal }
        if (item == null) {
            listState.animateScrollToItem(selected.ordinal)
        } else {
            val viewportStart = info.viewportStartOffset
            val viewportEnd = info.viewportEndOffset - info.afterContentPadding
            val delta = when {
                item.offset < viewportStart -> item.offset - viewportStart
                item.offset + item.size > viewportEnd -> item.offset + item.size - viewportEnd
                else -> 0
            }
            if (delta != 0) listState.animateScrollBy(delta.toFloat())
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().selectableGroup().testTag(ADMIN_SECTION_TABS_TAG),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(entries, key = { it.name }) { item ->
            AdminChoicePill(
                label = item.label,
                selected = selected == item,
                role = Role.Tab,
                onClick = { onSelect(item) },
            )
        }
    }
}

@Composable
private fun AdminChoicePill(
    label: String,
    selected: Boolean,
    role: Role,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val background = when {
        selected -> Brush.linearGradient(listOf(Adm.primaryStart, Adm.primaryEnd))
        pressed && enabled -> Brush.linearGradient(listOf(Color(0xCC164467), Color(0xCC164467)))
        else -> Brush.linearGradient(listOf(Adm.chipBg, Adm.chipBg))
    }
    val foreground = when {
        selected -> Adm.onPrimary
        pressed && enabled -> Color(0xFFEDF8FF)
        else -> if (enabled) Adm.chipText else Adm.dim
    }
    val outline = when {
        focused && enabled -> Adm.kicker
        selected -> Color.Transparent
        pressed && enabled -> Adm.lineStrong
        else -> Adm.line
    }
    Box(
        modifier.heightIn(min = 40.dp).clip(shape).background(background).border(1.dp, outline, shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = role,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = foreground, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, letterSpacing = 0.1.sp, maxLines = 1)
    }
}

@Composable
private fun AdminOverviewSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val ov = state.adminOverview
    if (ov == null) { if (state.adminLoading) LoadingBox() else EmptyMessage("Нет данных панели"); return }
    val c = ov.counts
    Column {
        // `.stat-grid` on mobile: two equal columns, 8dp gap, soft glass tiles.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Всего", c.total.toString(), "пользователей", Adm.statAccent, Modifier.weight(1f))
            MetricTile("Активны", c.active.toString(), "с доступом", Adm.statGreen, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Ждут код", c.pending.toString(), "pending", Adm.statAmber, Modifier.weight(1f))
            MetricTile("S-UI ключи", c.keys.toString(), "выпущено", Adm.statViolet, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Приостановлены", c.suspended.toString(), "suspended", Ab.red, Modifier.weight(1f))
            MetricTile("Инвайты", c.invitesActive.toString(), "активных", Adm.statGreen, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        AdminPanel(kicker = "ЖУРНАЛ СОБЫТИЙ", code = "A2") {
            AdminPanelTitle("Последние действия", "Входы, доступы, приглашения и изменения конфигурации — свежие события панели.")
            if (ov.audit.isEmpty()) EmptyMessage("Событий пока нет")
            else {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.line))
                ov.audit.forEachIndexed { index, entry ->
                    AdminAuditRow(entry)
                    if (index != ov.audit.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.rowLine))
                }
            }
        }
    }
}

@Composable
private fun AdminAuditRow(e: AuditEntry) {
    val isWarn = e.action.contains("delete") || e.action.contains("suspend") || e.action.contains("revok")
    val accent = when {
        e.action.contains("maintenance") -> Adm.statAmber
        isWarn -> Ab.red
        else -> Color(0xFFBFDCF0)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(timeAgo(e.at), color = Color(0xFF688BA8), fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(66.dp).padding(top = 1.dp), maxLines = 1)
        Column(Modifier.weight(1f)) {
            Text(actionTitle(e.action), color = accent, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(e.target.ifBlank { "—" }, color = Color(0xFF6F91AD), fontSize = 10.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdminUsersSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val ov = state.adminOverview
    var selected by remember { mutableStateOf<Long?>(null) }
    var createOpen by remember { mutableStateOf(false) }
    Column {
        AdminPanel(kicker = "ПОЛЬЗОВАТЕЛИ", code = "A3") {
            AdminPanelTitle("Доступ пользователей", "Нажми на пользователя, чтобы изменить тариф, выдать код доступа, настроить лимиты или посмотреть его конфиги для проверки подключения.")
            PrimaryButton("Создать аккаунт вручную", icon = Icons.Rounded.PersonAdd, onClick = { createOpen = true })
            Spacer(Modifier.height(10.dp))
            if (ov == null) LoadingBox()
            else if (ov.users.isEmpty()) EmptyMessage("Пользователи не найдены")
            else {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.line))
                ov.users.forEachIndexed { index, u ->
                    AdminUserRow(u) { selected = u.id }
                    if (index != ov.users.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.rowLine))
                }
            }
        }
    }
    if (createOpen) CreateUserDialog(state, onClose = { createOpen = false })
    selected?.let { id -> UserDetailDialog(state, id) { selected = null } }
}

@Composable
private fun AdminUserRow(u: AdminUser, onClick: () -> Unit) {
    val b = u.base
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF205A87), Color(0xFF2B3A76))))
                .border(1.dp, Color(0x5571CFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(b.displayName.take(1).uppercase(), color = Color(0xFFD9F4FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.displayName, color = Color(0xFFE4F1FB), fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (u.isOwner) { Spacer(Modifier.width(5.dp)); Pill("OWNER", Adm.statAmber) }
                else if (b.isAdmin) { Spacer(Modifier.width(5.dp)); Pill("ADMIN", Adm.statAmber) }
            }
            Text(b.email, color = Color(0xFF7E9FBB), fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(stateColor(b.accessState), 5.dp)
                Spacer(Modifier.width(4.dp))
                Text(accessStateLabel(b.accessState), color = stateColor(b.accessState), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(7.dp))
                Text(bytesHuman(u.used) + " / " + bytesHuman(u.volume), color = Color(0xFF7D9FB9), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF688BA8), modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun UserDetailDialog(state: AppState, uid: Long, onClose: () -> Unit) {
    val user = state.adminOverview?.users?.firstOrNull { it.id == uid } ?: run { onClose(); return }
    val b = user.base
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var issuedCode by remember(uid) { mutableStateOf<String?>(null) }
    var issuedExpiry by remember(uid) { mutableStateOf(0L) }
    var editLimits by remember { mutableStateOf(false) }
    var changePlan by remember { mutableStateOf(false) }
    var viewConfigs by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val plans = state.adminOverview?.plans?.takeIf { it.isNotEmpty() } ?: defaultPlanCatalog()
    val currentPlan = user.currentPlan(plans)
    fun applyAdmin(path: String, body: JSONObject = JSONObject(), onOk: (JSONObject) -> Unit = {}) {
        scope.launch {
            busy = true
            try {
                val o = state.api.adminPost(path, body)
                state.loadAdmin()
                state.loadAdminLive()
                onOk(o)
                state.toast("Готово")
            } catch (e: ApiException) {
                state.toast(e.message)
            } catch (t: Throwable) {
                state.toast(t.message ?: "Ошибка")
            } finally {
                busy = false
            }
        }
    }
    if (confirmDelete) ConfirmDialog("Удалить пользователя?", "Аккаунт " + b.email + " будет удалён вместе с ключом S-UI. Это действие нельзя отменить.", "Удалить", danger = true, onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; applyAdmin("/api/admin/users/" + uid + "/reject") { onClose() } })
    if (editLimits) LimitsDialog(state, user, onClose = { editLimits = false })
    if (changePlan) ChangePlanDialog(state, user, onClose = { changePlan = false })
    if (viewConfigs) UserConfigsDialog(state, user, onClose = { viewConfigs = false })
    ProvideAdminSkin {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 50.dp, bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
                AdminDialogCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                    Column(Modifier.heightIn(max = 690.dp).verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                AdminKicker("ПОЛЬЗОВАТЕЛЬ #" + b.id)
                                Spacer(Modifier.height(4.dp))
                                Text(b.displayName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(b.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            }
                            TinyIconButton(Icons.Rounded.Close, onClose, contentDescription = "Закрыть")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(roleLabel(b.role), if (b.isAdmin) Adm.statAmber else Adm.kicker)
                            Pill(accessStateLabel(b.accessState), stateColor(b.accessState))
                            if (user.isOwner) Pill("Владелец защищён", Adm.statViolet)
                        }
                        Spacer(Modifier.height(12.dp))
                        AdminInsetCard(padding = 12.dp) {
                            ProfileLine("Тариф", currentPlan.label + " · " + b.planGb.toString() + " ГБ · " + if (b.planDays > 0) b.planDays.toString() + " дн." else "без срока")
                            ProfileLine("Использовано", bytesHuman(user.used) + " из " + bytesHuman(user.volume))
                            ProfileLine("Срок", if (b.planExpiresAt != null) dateTime(b.planExpiresAt) else "не задан")
                            ProfileLine("S-UI ключ", if (b.suiClientId != null) "#" + b.suiClientId!! + if (user.live) " · live" else "" else "не выпущен")
                            ProfileLine("Настоящее имя", b.realName.ifBlank { "—" })
                            ProfileLine("Создан", dateTime(b.createdAt))
                            ProfileLine("Последний вход", b.lastLoginAt?.let { dateTime(it) } ?: "—")
                        }
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton("Изменить тариф", icon = Icons.Rounded.SwapHoriz, modifier = Modifier.fillMaxWidth(), onClick = { changePlan = true })
                        if (b.suiClientId != null) {
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton("Конфиги пользователя", icon = Icons.Rounded.Key, modifier = Modifier.fillMaxWidth(), onClick = { viewConfigs = true })
                        }
                        if (issuedCode != null) {
                            Spacer(Modifier.height(12.dp))
                            GlassCard(color = Ab.mixGreen, line = Ab.green.copy(alpha = 0.3f), padding = 14.dp) {
                                AdminKicker("КОД ДОСТУПА", Adm.green)
                                Spacer(Modifier.height(4.dp))
                                Text(issuedCode ?: "", style = MaterialTheme.typography.displaySmall, color = Ab.green, letterSpacing = 3.sp)
                                Text("Действует до " + dateTime(issuedExpiry), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(7.dp))
                                Text("Скопировать код", color = Adm.kicker, modifier = Modifier.clickable { clipboard.setText(AnnotatedString(issuedCode ?: "")); state.toast("Код скопирован") }, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (b.role == "admin") {
                            if (b.email == state.me?.user?.email) Text("Это твой аккаунт.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            if (user.canDemote) SecondaryButton("Снять права администратора", icon = Icons.Rounded.AdminPanelSettings, modifier = Modifier.fillMaxWidth(), color = Ab.amber, onClick = { applyAdmin("/api/admin/users/" + uid + "/role", JSONObject().put("role", "user")) })
                        } else {
                            if (b.status == "pending") {
                                if (b.accessState == "rejected") { Text("Заявка отклонена. Можно одобрить её без кода.", color = Ab.red, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(6.dp)) }
                                PrimaryButton("Одобрить без кода", enabled = !busy, icon = Icons.Rounded.CheckCircle, onClick = { applyAdmin("/api/admin/users/" + uid + "/approve-direct") { onClose() } })
                                Spacer(Modifier.height(8.dp))
                                if (b.accessState != "rejected") {
                                    PrimaryButton("Выдать одноразовый код", enabled = !busy, icon = Icons.Rounded.Password, onClick = { applyAdmin("/api/admin/users/" + uid + "/access-code") { o -> issuedCode = o.optString("code"); issuedExpiry = o.optLong("expires_at") } })
                                    Spacer(Modifier.height(8.dp))
                                    SecondaryButton("Отклонить заявку", enabled = !busy, icon = Icons.Rounded.Cancel, modifier = Modifier.fillMaxWidth(), color = Ab.red, onClick = { applyAdmin("/api/admin/users/" + uid + "/reject-request") { onClose() } })
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            if (b.status == "suspended") { SecondaryButton("Восстановить доступ", icon = Icons.Rounded.Restore, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/approve") }); Spacer(Modifier.height(8.dp)) }
                            if (b.status == "active") {
                                SecondaryButton("Перевыпустить ключ", icon = Icons.Rounded.Autorenew, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/rotate") })
                                Spacer(Modifier.height(8.dp))
                                SecondaryButton("Приостановить доступ", icon = Icons.Rounded.Block, modifier = Modifier.fillMaxWidth(), color = Ab.amber, onClick = { applyAdmin("/api/admin/users/" + uid + "/suspend") })
                                Spacer(Modifier.height(8.dp))
                            }
                            SecondaryButton("Индивидуальные лимиты", icon = Icons.Rounded.Tune, modifier = Modifier.fillMaxWidth(), onClick = { editLimits = true })
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton("Сделать администратором", icon = Icons.Rounded.AdminPanelSettings, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/role", JSONObject().put("role", "admin")) })
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton("Удалить аккаунт", icon = Icons.Rounded.DeleteForever, modifier = Modifier.fillMaxWidth(), color = Ab.red, onClick = { confirmDelete = true })
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Закрыть", modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(12.dp), color = Ab.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.4f))
        Text(value, color = Ab.ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f))
    }
}

@Composable
internal fun UserConfigsDialog(state: AppState, user: AdminUser, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
            UserConfigsDialogContent(state, user, onClose, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun UserConfigsDialogContent(state: AppState, user: AdminUser, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var data by remember(user.id) { mutableStateOf<AdminUserConfigs?>(null) }
    var loading by remember(user.id) { mutableStateOf(true) }
    var error by remember(user.id) { mutableStateOf<String?>(null) }
    var attempt by remember(user.id) { mutableIntStateOf(0) }
    LaunchedEffect(user.id, attempt) {
        loading = true
        error = null
        try {
            val loaded = state.loadAdminUserConfigs(user.id)
            data = loaded
            if (loaded.hasKey && state.adminSui == null) state.loadAdminSui()
        } catch (e: CancellationException) { throw e }
        catch (e: ApiException) { error = e.message }
        catch (t: Throwable) { error = t.message ?: "Не удалось загрузить конфиги" }
        finally { loading = false }
    }
    ProvideAdminSkin {
        AdminDialogCard(modifier.heightIn(max = 740.dp), padding = 18.dp) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        AdminKicker("ДОСТУП ПОЛЬЗОВАТЕЛЯ · КОНФИГИ")
                        Spacer(Modifier.height(3.dp))
                        Text("Конфиги пользователя", style = MaterialTheme.typography.titleLarge)
                        Text(user.base.displayName + " · " + user.base.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TinyIconButton(Icons.Rounded.Close, onClose, contentDescription = "Закрыть")
                }
                Spacer(Modifier.height(8.dp))
                Text("Личные ключи и прямые ссылки для помощи и теста подключения. Эти данные содержат доступ пользователя — не передавай их третьим лицам.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                val cfg = data
                when {
                    loading -> LoadingBox()
                    error != null -> AdminInsetCard(padding = 12.dp) {
                        Text(error ?: "Не удалось загрузить конфиги", color = Ab.red, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton("Повторить", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { attempt++ })
                    }
                    cfg == null || !cfg.hasKey -> AdminInsetCard(padding = 12.dp) {
                        Text(cfg?.message?.ifBlank { "Ключ ещё не выпущен." } ?: "Ключ ещё не выпущен.", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    }
                    else -> UserConfigsContent(state, cfg)
                }
                Spacer(Modifier.height(10.dp))
                Text("Закрыть", modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(12.dp), color = Ab.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun UserConfigsContent(state: AppState, config: AdminUserConfigs) {
    val context = LocalContext.current
    val key = config.key
    if (key == null) {
        AdminInsetCard(padding = 12.dp) { Text(config.message.ifBlank { "Ключ ещё не выпущен." }, color = Ab.soft, style = MaterialTheme.typography.bodySmall) }
        return
    }
    val protocols = key.links.map { it.scheme.uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct()
    AdminInsetCard(padding = 12.dp) {
        ProfileLine("Клиент S-UI", "#" + key.id + (if (key.enable) " · включён" else " · выключен"))
        ProfileLine("Трафик", bytesHuman(key.used) + " / " + bytesHuman(key.volume))
        ProfileLine("Срок", if (key.expiry > 0) "до " + dateShort(key.expiry) else "∞")
        if (protocols.isNotEmpty()) ProfileLine("Протоколы", protocols.joinToString(" · "))
    }
    Spacer(Modifier.height(12.dp))
    AdminKicker("ПОДПИСКА · ВСЕ КОНФИГИ ОДНИМ URL")
    Spacer(Modifier.height(6.dp))
    AdminInsetCard(padding = 12.dp) {
        if (key.subscriptionUrl.isBlank()) {
            Text("Ссылка-подписка не выдана.", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        } else {
            Text(key.subscriptionUrl, color = Adm.bodySoft, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Скопировать подписку", icon = Icons.Rounded.ContentCopy, modifier = Modifier.fillMaxWidth(), onClick = {
                copySensitiveText(context, "Artisha VPN · подписка пользователя", key.subscriptionUrl)
                state.toast("Подписка скопирована")
            })
            Spacer(Modifier.height(6.dp))
            Text("Нажми «Скопировать подписку» и вставь её в тестовый клиент для проверки подключения.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (key.links.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        AdminKicker("ПРЯМЫЕ КОНФИГИ · " + key.links.size)
        key.links.forEachIndexed { idx, link ->
            Spacer(Modifier.height(6.dp))
            val remark = link.remark.ifBlank { "Конфиг " + (idx + 1) }
            AdminInsetCard(padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(link.scheme.uppercase(Locale.ROOT).ifBlank { "LINK" }, Adm.kicker)
                    Spacer(Modifier.width(7.dp))
                    Text(remark, color = Adm.headline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TinyIconButton(Icons.Rounded.ContentCopy, onClick = {
                        copySensitiveText(context, "Artisha VPN · " + remark, link.uri)
                        state.toast("Конфиг скопирован: " + remark)
                    }, contentDescription = "Копировать конфиг " + remark)
                }
                Spacer(Modifier.height(5.dp))
                Text(link.uri, color = Adm.bodySoft, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
            }
        }
    }
    if (config.inboundIds.isNotEmpty()) {
        val inbounds = state.adminSui?.inbounds.orEmpty().associateBy { it.id }
        Spacer(Modifier.height(12.dp))
        AdminKicker("НАЗНАЧЕННЫЕ INBOUND-КОНФИГИ S-UI · " + config.inboundIds.size)
        Spacer(Modifier.height(6.dp))
        AdminInsetCard(padding = 12.dp) {
            config.inboundIds.forEachIndexed { idx, id ->
                val inb = inbounds[id]
                val label = if (inb != null) inb.type.uppercase(Locale.ROOT) + " · " + inb.tag + (if (inb.listenPort > 0) " :" + inb.listenPort else "") else "#" + id
                Text(label, color = Adm.bodySoft, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
                if (idx < config.inboundIds.lastIndex) Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun LimitsDialog(state: AppState, user: AdminUser, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var gb by remember(user.id) { mutableStateOf(user.base.planGb.toString()) }
    var days by remember(user.id) { mutableStateOf(if (user.base.planExpiresAt != null) ceil((user.base.planExpiresAt - System.currentTimeMillis() / 1000).coerceAtLeast(0) / 86400.0).toLong().toString() else "0") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    ProvideAdminSkin {
        Dialog(onDismissRequest = { if (!busy) onClose() }) {
            AdminDialogCard(Modifier.heightIn(max = 680.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AdminKicker("ПОЛЬЗОВАТЕЛЬ #" + user.id)
                    Spacer(Modifier.height(4.dp))
                    Text("Индивидуальные лимиты", style = MaterialTheme.typography.titleLarge)
                    Text(user.base.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    AppField(gb, { gb = it.filter { c -> c.isDigit() }; err = null }, "Трафик, ГБ", enabled = !busy, keyboardType = KeyboardType.Number)
                    Spacer(Modifier.height(8.dp))
                    AppField(days, { days = it.filter { c -> c.isDigit() }; err = null }, "Срок, дней от сегодня (0 = бессрочно)", enabled = !busy, keyboardType = KeyboardType.Number)
                    Spacer(Modifier.height(6.dp))
                    Text("Произвольный объём трафика и срок для профиля и S-UI-клиента. Тарифный пакет меняется отдельно — кнопкой «Изменить тариф».", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    err?.let { Spacer(Modifier.height(4.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Отмена", modifier = Modifier.weight(1f), enabled = !busy, onClick = onClose)
                        PrimaryButton(if (busy) "Сохраняем…" else "Сохранить", modifier = Modifier.weight(1f), enabled = !busy, loading = busy, onClick = {
                            val p = gb.toLongOrNull()
                            val d = days.toLongOrNull()
                            if (p == null || p !in 1..1000000 || d == null || d < 0) { err = "Проверь значения полей"; return@PrimaryButton }
                            scope.launch {
                                busy = true; err = null
                                try {
                                    val exp = if (d == 0L) 0L else System.currentTimeMillis() / 1000 + d * 86400
                                    state.api.adminPost("/api/admin/users/" + user.id + "/limits", JSONObject().put("plan_gb", p).put("expires_at", exp))
                                    state.loadAdmin(); state.loadAdminSui(); state.toast("Индивидуальные лимиты сохранены"); onClose()
                                } catch (e: CancellationException) { throw e }
                                catch (e: ApiException) { err = e.message }
                                catch (t: Throwable) { err = t.message }
                                finally { busy = false }
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanOptionRow(plan: PlanInfo, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) Adm.kicker.copy(alpha = 0.10f) else Adm.fieldBg)
            .border(1.dp, if (selected) Adm.kicker.copy(alpha = 0.65f) else Adm.line, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .testTag(PLAN_OPTION_TAG_PREFIX + plan.code)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = Adm.kicker,
                unselectedColor = Ab.muted,
                disabledSelectedColor = Adm.kicker.copy(alpha = 0.5f),
                disabledUnselectedColor = Ab.dim,
            ),
        )
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.label, color = Ab.ink, style = MaterialTheme.typography.titleSmall)
            Text(plan.trafficGb.toString() + " ГБ трафика", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ChangePlanDialog(state: AppState, user: AdminUser, onClose: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = { if (!busy) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
            ChangePlanDialogContent(state, user, onClose, busy = busy, onBusyChange = { busy = it })
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ChangePlanDialogContent(
    state: AppState,
    user: AdminUser,
    onClose: () -> Unit,
    busy: Boolean = false,
    onBusyChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val plans = state.adminOverview?.plans?.takeIf { it.isNotEmpty() } ?: defaultPlanCatalog()
    val nowSec = remember(user.id) { System.currentTimeMillis() / 1000 }
    val current = user.currentPlan(plans)
    var selectedCode by remember(user.id) { mutableStateOf(current.code) }
    var daysText by remember(user.id) { mutableStateOf(initialPlanDays(user.base.planExpiresAt, nowSec).toString()) }
    var err by remember { mutableStateOf<String?>(null) }
    val parsedDays = daysText.toLongOrNull()
    val validation = validatePlanChange(selectedCode, parsedDays, plans)
    val selectedPlan = plans.firstOrNull { it.code == selectedCode } ?: current
    ProvideAdminSkin {
        AdminDialogCard(modifier.widthIn(max = 440.dp).heightIn(max = 720.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        AdminKicker("ТАРИФНЫЙ ПАКЕТ")
                        Spacer(Modifier.height(3.dp))
                        Text("Изменить тариф", style = MaterialTheme.typography.titleLarge)
                        Text(user.base.displayName + " · " + user.base.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TinyIconButton(Icons.Rounded.Close, { if (!busy) onClose() }, contentDescription = "Закрыть")
                }
                Spacer(Modifier.height(8.dp))
                Text("Сейчас: " + current.label + " · " + user.base.planGb + " ГБ" + (user.base.planExpiresAt?.let { " · до " + dateShort(it) } ?: " · бессрочно"), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                plans.forEach { plan ->
                    PlanOptionRow(plan = plan, selected = plan.code == selectedCode, enabled = !busy, onClick = { selectedCode = plan.code; err = null })
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text("Срок действия", color = Ab.ink, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30L, 90L, 180L, 365L, 0L).forEach { value ->
                        AdminChoicePill(
                            label = if (value == 0L) "Бессрочно" else "$value дн.",
                            selected = parsedDays == value,
                            role = Role.RadioButton,
                            enabled = !busy,
                            onClick = { daysText = value.toString(); err = null },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AppField(daysText, { daysText = it.filter { ch -> ch.isDigit() }.take(4); err = null }, "Срок, дней (0 — бессрочно)", enabled = !busy, keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(5.dp))
                when {
                    validation != null -> Text(validation, color = Ab.red, style = MaterialTheme.typography.bodySmall)
                    parsedDays == 0L -> Text("Новый срок: бессрочно", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    parsedDays != null -> Text("Новый срок: до " + dateShort(nowSec + parsedDays * 86400), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                }
                err?.let { Spacer(Modifier.height(4.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(10.dp))
                Text("Срок отсчитывается от текущего момента. Тариф применяется к профилю и S-UI-клиенту; ключ не перевыпускается.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Отмена", modifier = Modifier.weight(1f), enabled = !busy, onClick = onClose)
                    PrimaryButton(
                        if (busy) "Применяем…" else "Применить тариф",
                        modifier = Modifier.weight(1f),
                        enabled = !busy && validation == null && parsedDays != null,
                        loading = busy,
                        onClick = {
                            val days = parsedDays
                            val problem = validatePlanChange(selectedCode, days, plans)
                            if (problem != null || days == null) { err = problem ?: "Укажи срок в целых днях"; return@PrimaryButton }
                            scope.launch {
                                onBusyChange(true)
                                err = null
                                try {
                                    val result = state.changeUserPlan(user.id, selectedCode, days)
                                    val refreshed = state.adminError == null
                                    val name = result.plan?.label?.takeIf { it.isNotBlank() } ?: selectedPlan.label
                                    val traffic = result.trafficGb.takeIf { it > 0 } ?: selectedPlan.trafficGb
                                    val expiry = if (result.expiresAt > 0) "до " + dateShort(result.expiresAt) else "бессрочно"
                                    val message = if (refreshed) "Тариф «$name» применён: $traffic ГБ, $expiry" else "Тариф изменён, но список не обновился — нажми «Обновить»"
                                    onClose()
                                    state.toast(message)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: ApiException) {
                                    err = e.message
                                } catch (t: Throwable) {
                                    err = t.message ?: "Не удалось изменить тариф"
                                } finally {
                                    onBusyChange(false)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateUserDialog(state: AppState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    ProvideAdminSkin {
        Dialog(onDismissRequest = onClose) {
            AdminDialogCard {
                AdminKicker("ПОЛЬЗОВАТЕЛИ")
                Spacer(Modifier.height(4.dp))
                Text("Новый пользователь", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                AppField(email, { email = it }, "Email Google-аккаунта", keyboardType = KeyboardType.Email)
                Spacer(Modifier.height(8.dp))
                AppField(name, { name = it }, "Настоящее имя")
                err?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Создать и выпустить ключ", loading = busy, enabled = email.contains("@") && name.length >= 2, onClick = {
                    scope.launch {
                        busy = true; err = null
                        try {
                            state.api.adminPost("/api/admin/users", JSONObject().put("email", email.trim()).put("name", name.trim()))
                            state.loadAdmin(); state.toast("Аккаунт создан"); onClose()
                        } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false }
                    }
                })
                Spacer(Modifier.height(8.dp))
                Text("Отмена", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AdminInvitesSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val ov = state.adminOverview
    val clipboard = LocalClipboardManager.current
    var createOpen by remember { mutableStateOf(false) }
    var revokeId by remember { mutableStateOf<Long?>(null) }
    Column {
        AdminPanel(kicker = "ПРИГЛАШЕНИЯ", code = "A4") {
            AdminPanelTitle("Ссылки-приглашения", "Активные ссылки можно копировать и отзывать. Использованные и просроченные отмечены автоматически.")
            PrimaryButton("Создать приглашение", icon = Icons.Rounded.Add, onClick = { createOpen = true })
            Spacer(Modifier.height(10.dp))
            if (ov == null) LoadingBox()
            else if (ov.invitations.isEmpty()) EmptyMessage("Активных приглашений нет")
            else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    ov.invitations.forEach { inv ->
                        AdminInsetCard(padding = 13.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Pill(inv.state.uppercase(), when (inv.state) { "active" -> Adm.green; "used" -> Adm.statAccent; "revoked" -> Ab.red; else -> Adm.amber })
                                Spacer(Modifier.width(7.dp))
                                Text(inv.email.ifBlank { "Любой Google-аккаунт" }, color = Adm.headline, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(inv.note.ifBlank { "без заметки" } + " · " + inv.uses + "/" + inv.maxUses + " использований", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(3.dp))
                            CodeText(inv.code, Adm.kicker)
                            Spacer(Modifier.height(4.dp))
                            Text(inv.planGb.toString() + " ГБ / " + inv.planDays.toString() + " дн." + if (inv.expiresAt != null) " · до " + dateShort(inv.expiresAt) else " · бессрочно", color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(9.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                SecondaryButton("Копировать", icon = Icons.Rounded.ContentCopy, modifier = Modifier.weight(1f), onClick = { clipboard.setText(AnnotatedString(inv.url)); state.toast("Ссылка-приглашение скопирована") })
                                if (inv.state == "active") SecondaryButton("Отозвать", icon = Icons.Rounded.LinkOff, modifier = Modifier.weight(1f), color = Ab.red, onClick = { revokeId = inv.id })
                            }
                        }
                    }
                }
            }
        }
    }
    if (createOpen) CreateInviteDialog(state, onClose = { createOpen = false })
    revokeId?.let { id ->
        ConfirmDialog("Отозвать приглашение?", "Ссылка перестанет работать для новых входов. Уже активированные пользователи не пострадают.", "Отозвать", danger = true, onDismiss = { revokeId = null }, onConfirm = {
            revokeId = null
            scope.launch {
                try { state.api.adminDelete("/api/admin/invitations/" + id); state.loadAdmin(); state.toast("Приглашение отозвано") }
                catch (e: ApiException) { state.toast(e.message) }
            }
        })
    }
}

@Composable
private fun CreateInviteDialog(state: AppState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var gb by remember { mutableStateOf("1000") }
    var days by remember { mutableStateOf("30") }
    var expire by remember { mutableStateOf("7") }
    var uses by remember { mutableStateOf("1") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    ProvideAdminSkin {
        Dialog(onDismissRequest = onClose) {
            AdminDialogCard(Modifier.heightIn(max = 680.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AdminKicker("ПРИГЛАШЕНИЯ")
                    Spacer(Modifier.height(4.dp))
                    Text("Новое приглашение", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    AppField(email, { email = it }, "Email (необязательно)", keyboardType = KeyboardType.Email)
                    Spacer(Modifier.height(6.dp))
                    AppField(note, { note = it }, "Заметка")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        AppField(gb, { gb = it.filter { c -> c.isDigit() } }, "ГБ", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                        AppField(days, { days = it.filter { c -> c.isDigit() } }, "Дней", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        AppField(expire, { expire = it.filter { c -> c.isDigit() } }, "Ссылка живёт, дн.", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                        AppField(uses, { uses = it.filter { c -> c.isDigit() } }, "Активаций", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    }
                    err?.let { Spacer(Modifier.height(4.dp)); Text(it!!, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Создать", loading = busy, onClick = {
                        val a = gb.toLongOrNull(); val b = days.toLongOrNull(); val c = expire.toLongOrNull(); val d = uses.toLongOrNull()
                        if (a == null || b == null || c == null || d == null) { err = "Заполни числовые поля"; return@PrimaryButton }
                        scope.launch {
                            busy = true; err = null
                            try {
                                val o = JSONObject().put("email", email.trim()).put("note", note.trim()).put("plan_gb", a).put("plan_days", b).put("expires_days", c).put("max_uses", d)
                                state.api.adminPost("/api/admin/invitations", o); state.loadAdmin(); state.toast("Приглашение создано"); onClose()
                            } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false }
                        }
                    })
                    Spacer(Modifier.height(8.dp))
                    Text("Отмена", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AdminLiveSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    LaunchedEffect(Unit) { while (isActive) { state.loadAdminLive(); delay(2200) } }
    val lv = state.adminLive
    var confirm by remember { mutableStateOf<String?>(null) }
    if (confirm != null) ConfirmDialog(
        if (confirm == "stop") "Выключить S-UI?" else "Перезагрузить ядро S-UI?",
        "Это может ненадолго прервать подключения пользователей.",
        if (confirm == "stop") "Выключить" else "Перезагрузить",
        danger = true,
        onDismiss = { confirm = null },
        onConfirm = {
            val a = confirm
            confirm = null
            scope.launch {
                try { state.api.adminPost("/api/admin/core/" + a); state.loadAdminLive(); state.loadAdmin(); state.toast("Команда выполнена") }
                catch (e: ApiException) { state.toast(e.message) }
            }
        },
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (lv == null) {
            AdminPanel(kicker = "S-UI · LIVE-МОНИТОРИНГ", code = "L0") {
                AdminPanelTitle("Ядро и сеть прямо сейчас", "Загружаем живое состояние S-UI…")
                LoadingBox()
            }
            return@Column
        }
        AdminPanel(kicker = "S-UI · LIVE-МОНИТОРИНГ", code = "L0") {
            AdminPanelTitle("Ядро и сеть прямо сейчас", "Суммарный трафик VPS, нагрузка ядра и клиенты S-UI в реальном времени. Показатели обновляются автоматически каждые 2 секунды.") {
                AdminLivePill(if (lv.active) "LIVE" else "OFFLINE", if (lv.active) Adm.green else Ab.red)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(if (lv.active) Adm.green else Ab.red, 7.dp)
                Spacer(Modifier.width(7.dp))
                Text(if (lv.active) "S-UI ONLINE" else "S-UI OFFLINE", color = if (lv.active) Adm.green else Ab.red, style = MaterialTheme.typography.labelMedium, letterSpacing = 0.4.sp)
                Spacer(Modifier.weight(1f))
                Pill(lv.serviceSystemdFor(), Adm.muted)
            }
            Spacer(Modifier.height(10.dp))
            Text(lv.coreStateLabel(), style = MaterialTheme.typography.displaySmall, color = if (lv.core.running) Adm.green else Adm.amber)
            Spacer(Modifier.height(2.dp))
            Text("Core " + (lv.core.appVersion ?: "—") + " · uptime " + uptimeHuman(lv.core.uptimeS), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("CPU", (lv.core.cpuPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + "%", "нагрузка", Adm.statAccent, Modifier.weight(1f))
                MetricTile("RAM", (lv.core.memoryPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + "%", bytesHuman(lv.core.memoryUsed ?: 0) + " / " + bytesHuman(lv.core.memoryTotal ?: 0), Adm.statViolet, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Клиенты", (lv.core.clients ?: 0).toString(), "S-UI", Adm.statGreen, Modifier.weight(1f))
                MetricTile("Потоки", (lv.core.threads ?: 0).toString(), "inbounds " + (lv.core.inbounds ?: 0), Adm.statAmber, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            AdminInsetCard(padding = 12.dp) {
                Text("Трафик сейчас", style = MaterialTheme.typography.titleMedium, color = Adm.headline)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("RX", speedHuman(lv.throughput.rxBytesPerSecond), bytesHuman(lv.throughput.rxTotalBytes) + " всего", Adm.statAccent, Modifier.weight(1f))
                    MetricTile("TX", speedHuman(lv.throughput.txBytesPerSecond), bytesHuman(lv.throughput.txTotalBytes) + " всего", Adm.statGreen, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text("Латентность S-UI API: " + (lv.core.latencyMs?.let { String.format(Locale.US, "%.1f", it) + " мс" } ?: "—"), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Рестарт ядра", icon = Icons.Rounded.Autorenew, modifier = Modifier.weight(1f), onClick = { confirm = "restart" })
                SecondaryButton(
                    if (lv.active) "Стоп S-UI" else "Старт S-UI",
                    icon = if (lv.active) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircle,
                    modifier = Modifier.weight(1f),
                    color = if (lv.active) Ab.amber else Ab.green,
                    onClick = {
                        if (lv.active) confirm = "stop"
                        else scope.launch { try { state.api.adminPost("/api/admin/core/start"); state.loadAdminLive(); state.toast("S-UI запущен") } catch (e: ApiException) { state.toast(e.message) } }
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            InfoBanner("Показатели обновляются автоматически каждые 2 секунды. Не перезапускай S-UI без необходимости.")
        }
    }
}

private fun AdminLive.serviceSystemdFor(): String = if (active) "systemd: " + systemd else "systemd: " + systemd
private fun AdminLive.coreStateLabel(): String = when (core.state) { "running" -> "Ядро работает"; "disabled" -> "Ядро выключено"; "inactive" -> "Ядро неактивно"; else -> "Ядро: " + core.state }

@Composable
private fun AdminBannerSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val current = state.adminLive?.maintenance ?: state.monitor?.maintenance
    var enabled by remember(current?.updatedAt) { mutableStateOf(current?.enabled ?: false) }
    var message by remember(current?.updatedAt) { mutableStateOf(current?.message ?: "") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { state.loadAdminLive() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminPanel(kicker = "ГЛАВНАЯ СТРАНИЦА · ОБЪЯВЛЕНИЕ", code = "L1") {
            AdminPanelTitle("Важный баннер", "Показывается на главной странице сайта и в приложении. Если включён, сообщение видят все пользователи.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Показывать баннер", style = MaterialTheme.typography.titleMedium, color = Adm.headline)
                    Text(if (enabled) "Баннер увидят все пользователи" else "Сейчас баннер скрыт", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                }
                Switch(enabled, { enabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Adm.primaryEnd, uncheckedThumbColor = Adm.muted, uncheckedTrackColor = Color(0xFF1B334C), uncheckedBorderColor = Adm.line))
            }
            Spacer(Modifier.height(12.dp))
            AppField(message, { message = it.take(180) }, "Текст сообщения", singleLine = false)
            Spacer(Modifier.height(6.dp))
            Text(message.length.toString() + " / 180", color = Adm.statSub, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            PrimaryButton(if (busy) "Сохраняем…" else "Сохранить баннер", loading = busy, onClick = {
                scope.launch {
                    busy = true
                    try {
                        state.api.adminPost("/api/admin/maintenance", JSONObject().put("enabled", enabled).put("message", message))
                        state.loadAdminLive(); state.loadAdmin(); state.reloadPublic(); state.toast("Баннер сохранён")
                    } catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка") } finally { busy = false }
                }
            })
            Spacer(Modifier.height(10.dp))
            InfoBanner("Если текст пустой, сервер подставит стандартное сообщение о технических работах.")
        }
    }
}

/**
 * Developer-side «Резервный доступ» management. The URLs are intentionally shown only here
 * (and to assigned users): they never enter the admin overview payload or its state.
 */
@Composable
private fun AdminBackupAccessSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val links = state.adminBackupLinks
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminBackupAccessLink?>(null) }
    var deleting by remember { mutableStateOf<AdminBackupAccessLink?>(null) }
    Column {
        AdminPanel(kicker = "РЕЗЕРВНЫЙ ДОСТУП", code = "A5") {
            AdminPanelTitle(
                "Резервный доступ",
                "Запасные ссылки, которые разработчик вручную выдаёт конкретным пользователям. Получатели видят их в личном кабинете, остальные — нет.",
            )
            PrimaryButton("Добавить ссылку", icon = Icons.Rounded.Add, onClick = { editing = null; editorOpen = true })
            Spacer(Modifier.height(10.dp))
            when {
                links.isEmpty() && state.adminBackupError != null -> AdminInsetCard(padding = 12.dp) {
                    Text(state.adminBackupError ?: "Не удалось загрузить резервные ссылки", color = Ab.red, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("Повторить", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.loadAdminBackupAccess() } })
                }
                links.isEmpty() && (state.adminBackupLoading || !state.adminBackupLoaded) -> LoadingBox()
                links.isEmpty() -> EmptyMessage("Резервных ссылок пока нет")
                else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    links.forEach { item ->
                        AdminBackupAccessRow(
                            state = state,
                            item = item,
                            users = state.adminOverview?.users.orEmpty(),
                            onEdit = { editing = item; editorOpen = true },
                            onDelete = { deleting = item },
                        )
                    }
                    if (state.adminBackupError != null) {
                        Text(state.adminBackupError ?: "", color = Ab.amber, style = MaterialTheme.typography.bodySmall)
                        SecondaryButton("Повторить", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), onClick = { scope.launch { state.loadAdminBackupAccess() } })
                    }
                }
            }
        }
    }
    if (editorOpen) AdminBackupAccessEditorDialog(state, editing, onClose = { editorOpen = false })
    deleting?.let { item ->
        ConfirmDialog(
            "Удалить резервный доступ?",
            "Ссылка «" + item.displayTitle + "» пропадёт у всех назначенных пользователей. Это действие нельзя отменить.",
            "Удалить навсегда",
            danger = true,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                scope.launch {
                    try {
                        state.deleteAdminBackupAccess(item.id)
                        state.toast("Резервный доступ удалён")
                    } catch (e: CancellationException) { throw e }
                    catch (e: ApiException) { state.toast(e.message) }
                    catch (t: Throwable) { state.toast(t.message ?: "Не удалось удалить резервный доступ") }
                }
            },
        )
    }
}

@Composable
private fun AdminBackupAccessRow(
    state: AppState,
    item: AdminBackupAccessLink,
    users: List<AdminUser>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val names = item.recipientNames(users)
    AdminInsetCard(padding = 13.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.displayTitle, color = Adm.headline, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.updatedAt > 0) Text("обновлено " + timeAgo(item.updatedAt), color = Adm.statSub, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            AdminLivePill("ПОЛУЧАТЕЛИ: " + item.recipientCount, if (item.userIds.isEmpty()) Adm.statAmber else Adm.kicker)
            Spacer(Modifier.width(7.dp))
            TinyIconButton(Icons.Rounded.ContentCopy, onClick = {
                copySensitiveText(context, "Artisha VPN · " + item.displayTitle, item.url)
                state.toast("Резервная ссылка скопирована")
            }, tint = Adm.kicker, contentDescription = "Копировать резервную ссылку " + item.displayTitle)
        }
        Spacer(Modifier.height(9.dp))
        AdminKicker("ССЫЛКА")
        Spacer(Modifier.height(5.dp))
        SelectionContainer {
            Text(item.url, color = Adm.bodySoft, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(9.dp))
        AdminKicker("ПОЛУЧАТЕЛИ · " + item.recipientCount)
        Spacer(Modifier.height(4.dp))
        Text(
            if (names.isEmpty()) "Никому не назначено — ссылка скрыта от всех пользователей." else names.joinToString(", "),
            color = if (names.isEmpty()) Adm.statAmber else Adm.bodySoft,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SecondaryButton("Изменить", icon = Icons.Rounded.Edit, modifier = Modifier.weight(1f), onClick = onEdit)
            SecondaryButton("Удалить", icon = Icons.Rounded.Delete, modifier = Modifier.weight(1f), color = Ab.red, onClick = onDelete)
        }
    }
}

/**
 * Create/edit dialog: optional title, required multiline URL, recipient checkboxes with a
 * search filter. Saving with zero recipients is explicit (the link is then hidden from users),
 * and validation mirrors the backend before the request is sent.
 */
@Composable
private fun AdminBackupAccessEditorDialog(state: AppState, item: AdminBackupAccessLink?, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val users = state.adminOverview?.users.orEmpty()
    var title by remember(item?.id) { mutableStateOf(item?.title.orEmpty()) }
    var url by remember(item?.id) { mutableStateOf(item?.url.orEmpty()) }
    var selected by remember(item?.id) { mutableStateOf(item?.userIds?.toSet() ?: emptySet()) }
    var query by remember(item?.id) { mutableStateOf("") }
    var busy by remember(item?.id) { mutableStateOf(false) }
    var err by remember(item?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(item?.id) { if (state.adminOverview == null) state.loadAdmin() }
    val validation = validateBackupAccessDraft(title, url)
    val normalizedQuery = query.trim()
    val filtered = users.filter {
        normalizedQuery.isEmpty() || it.base.displayName.contains(normalizedQuery, ignoreCase = true) || it.base.email.contains(normalizedQuery, ignoreCase = true)
    }
    // A recipient missing from the loaded roster must not be dropped silently: keep it visible
    // as its own checked row so it can be kept or unticked explicitly.
    val missingIds = if (users.isEmpty()) emptyList() else selected.filter { id -> users.none { it.id == id } }.sorted()
    ProvideAdminSkin {
        Dialog(onDismissRequest = { if (!busy) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 50.dp, bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
                AdminDialogCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                    Column(Modifier.heightIn(max = 720.dp).verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                AdminKicker(if (item == null) "РЕЗЕРВНЫЙ ДОСТУП · НОВАЯ ССЫЛКА" else "РЕЗЕРВНЫЙ ДОСТУП · #" + item.id)
                                Spacer(Modifier.height(3.dp))
                                Text(if (item == null) "Новая резервная ссылка" else "Изменить резервную ссылку", style = MaterialTheme.typography.titleLarge)
                            }
                            TinyIconButton(Icons.Rounded.Close, { if (!busy) onClose() }, contentDescription = "Закрыть")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Ссылка видна только выбранным получателям — в разделе «Резервный доступ» личного кабинета. В общий обзор админки она не попадает.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        AppField(title, { title = it.take(160); err = null }, "Название (необязательно)", modifier = Modifier.testTag(BACKUP_EDITOR_TITLE_TAG), placeholder = BACKUP_ACCESS_DEFAULT_TITLE, enabled = !busy)
                        Spacer(Modifier.height(9.dp))
                        AppField(url, { url = it; err = null }, "Ссылка", modifier = Modifier.testTag(BACKUP_EDITOR_URL_TAG).heightIn(min = 112.dp, max = 220.dp), enabled = !busy, singleLine = false)
                        Spacer(Modifier.height(6.dp))
                        validation?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                        err?.let { Spacer(Modifier.height(4.dp)); Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }
                        Spacer(Modifier.height(14.dp))
                        AdminKicker("ПОЛУЧАТЕЛИ · ВЫБРАНО " + selected.size)
                        Spacer(Modifier.height(5.dp))
                        Text("Отметь, кто увидит ссылку. Если не выбрать никого, она будет скрыта от всех пользователей.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        AppField(query, { query = it; err = null }, "Поиск по имени или email", modifier = Modifier.testTag(BACKUP_EDITOR_SEARCH_TAG), enabled = !busy)
                        Spacer(Modifier.height(7.dp))
                        when {
                            users.isEmpty() && state.adminLoading -> LoadingBox()
                            users.isEmpty() -> AdminInsetCard(padding = 12.dp) {
                                Text("Список пользователей ещё не загружен. Получателей можно назначить после обновления списка.", color = Adm.statAmber, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                SecondaryButton("Загрузить пользователей", icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { scope.launch { state.loadAdmin() } })
                            }
                            else -> Column(Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState()).clip(RoundedCornerShape(14.dp)).border(1.dp, Adm.line, RoundedCornerShape(14.dp))) {
                                if (filtered.isEmpty()) EmptyMessage("Пользователи не найдены")
                                else filtered.forEachIndexed { index, u ->
                                    BackupRecipientRow(
                                        name = u.base.displayName,
                                        email = u.base.email,
                                        admin = u.base.isAdmin,
                                        checked = u.id in selected,
                                        enabled = !busy,
                                        tag = BACKUP_RECIPIENT_TAG_PREFIX + u.id,
                                        onToggle = { checked -> selected = if (checked) selected + u.id else selected - u.id },
                                    )
                                    if (index != filtered.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.rowLine))
                                }
                            }
                        }
                        if (missingIds.isNotEmpty()) {
                            Spacer(Modifier.height(9.dp))
                            AdminKicker("НЕТ В СПИСКЕ ПОЛЬЗОВАТЕЛЕЙ · " + missingIds.size, Adm.statAmber)
                            Spacer(Modifier.height(4.dp))
                            missingIds.forEach { id ->
                                BackupRecipientRow(
                                    name = "Пользователь #" + id,
                                    email = "Нет в текущем списке пользователей",
                                    admin = false,
                                    checked = id in selected,
                                    enabled = !busy,
                                    tag = BACKUP_RECIPIENT_TAG_PREFIX + id,
                                    onToggle = { checked -> selected = if (checked) selected + id else selected - id },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (selected.isEmpty()) "Никому не назначено — ссылка будет скрыта от всех пользователей." else "Выбрано получателей: " + selected.size,
                            color = if (selected.isEmpty()) Adm.statAmber else Adm.green,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(13.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton("Отмена", modifier = Modifier.weight(1f), enabled = !busy, onClick = onClose)
                            PrimaryButton(
                                if (busy) "Сохраняем…" else "Сохранить",
                                modifier = Modifier.weight(1f),
                                enabled = !busy && validation == null,
                                loading = busy,
                                onClick = {
                                    val problem = validateBackupAccessDraft(title, url)
                                    if (problem != null) { err = problem; return@PrimaryButton }
                                    scope.launch {
                                        busy = true; err = null
                                        try {
                                            state.saveAdminBackupAccess(item?.id, title, url, selected.toList())
                                            state.toast(if (item == null) "Резервный доступ добавлен" else "Резервный доступ сохранён")
                                            onClose()
                                        } catch (e: CancellationException) { throw e }
                                        catch (e: ApiException) { err = e.message }
                                        catch (t: Throwable) { err = t.message ?: "Не удалось сохранить резервный доступ" }
                                        finally { busy = false }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupRecipientRow(
    name: String,
    email: String,
    admin: Boolean,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onToggle).testTag(tag).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = Adm.primaryEnd, uncheckedColor = Adm.muted, checkmarkColor = Color.White,
                disabledCheckedColor = Adm.primaryEnd.copy(alpha = 0.4f), disabledUncheckedColor = Adm.dim,
            ),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Adm.headline, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(email, color = Adm.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (admin) { Spacer(Modifier.width(6.dp)); Pill("ADMIN", Adm.statAmber) }
    }
}
