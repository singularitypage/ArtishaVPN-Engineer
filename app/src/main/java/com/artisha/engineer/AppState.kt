package com.artisha.engineer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.artisha.engineer.data.AdminBackupAccessLink
import com.artisha.engineer.data.AdminLive
import com.artisha.engineer.data.AdminOverview
import com.artisha.engineer.data.AdminUserConfigs
import com.artisha.engineer.data.AndroidLatest
import com.artisha.engineer.data.AppNotification
import com.artisha.engineer.data.ApiClient
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.AuthMethods
import com.artisha.engineer.data.BackupAccessLink
import com.artisha.engineer.data.Maintenance
import com.artisha.engineer.data.MePayload
import com.artisha.engineer.data.MonitorPayload
import com.artisha.engineer.data.ServiceStatus
import com.artisha.engineer.data.SuiPanelAccess
import com.artisha.engineer.data.SuiSnapshot
import com.artisha.engineer.data.SupportTicketDetail
import com.artisha.engineer.data.SupportTicketList
import com.artisha.engineer.data.SupportTicketSummary
import com.artisha.engineer.data.TelemetryClient
import com.artisha.engineer.data.TelemetryList
import com.artisha.engineer.data.UnauthorizedException
import com.artisha.engineer.data.UserPlanChangeResult
import com.artisha.engineer.ota.AppUpdater
import java.net.URLEncoder
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppState(val context: Context) {
    val api = ApiClient(context)
    var booting by mutableStateOf(true)
    var bootError by mutableStateOf<String?>(null)
    var me by mutableStateOf<MePayload?>(null)
    var authNotice by mutableStateOf<String?>(null)
    var status by mutableStateOf<ServiceStatus?>(null)
    var monitor by mutableStateOf<MonitorPayload?>(null)
    var authMethods by mutableStateOf<AuthMethods?>(null)
    var androidLatest by mutableStateOf<AndroidLatest?>(null)
    var lastError by mutableStateOf<String?>(null)
    // Backup access: developer-authored fallback links. The URLs live only in these two
    // dedicated states; they are never merged into /api/admin/overview.
    var backupLinks by mutableStateOf<List<BackupAccessLink>>(emptyList())
    var backupLinksLoading by mutableStateOf(false)
    var backupLinksError by mutableStateOf<String?>(null)
    var adminOverview by mutableStateOf<AdminOverview?>(null)
    var adminLive by mutableStateOf<AdminLive?>(null)
    var adminLoading by mutableStateOf(false)
    var adminError by mutableStateOf<String?>(null)
    var adminBackupLinks by mutableStateOf<List<AdminBackupAccessLink>>(emptyList())
    var adminBackupLoading by mutableStateOf(false)
    var adminBackupError by mutableStateOf<String?>(null)
    var adminBackupLoaded by mutableStateOf(false)
    var adminSui by mutableStateOf<SuiSnapshot?>(null)
    var adminSuiError by mutableStateOf<String?>(null)
    var adminTelemetry by mutableStateOf<TelemetryList?>(null)
    var adminTelemetryDetail by mutableStateOf<TelemetryClient?>(null)
    var adminTelemetryError by mutableStateOf<String?>(null)
    var adminTelemetryLoading by mutableStateOf(false)
    var adminVpnMaintenance by mutableStateOf<Maintenance?>(null)
    var adminSupportTickets by mutableStateOf<List<SupportTicketSummary>>(emptyList())
    var adminSupportCounts by mutableStateOf(com.artisha.engineer.data.SupportCounts())
    var adminSupportDetail by mutableStateOf<SupportTicketDetail?>(null)
    var adminSupportLoading by mutableStateOf(false)
    var adminSupportSending by mutableStateOf(false)
    var adminSupportError by mutableStateOf<String?>(null)
    var adminSupportOpenId by mutableStateOf<Long?>(null)
    var suiPanelOpen by mutableStateOf(false)
    var suiPanelAccess by mutableStateOf<SuiPanelAccess?>(null)
    var suiPanelLoading by mutableStateOf(false)
    var notifications by mutableStateOf<List<AppNotification>>(emptyList())
    var notificationUnread by mutableStateOf(0)
    var accessRequestNotification by mutableStateOf<AppNotification?>(null)
    var notificationLoaded by mutableStateOf(false)
    private val deferredNotificationIds = mutableSetOf<Long>()
    private val notificationPollMutex = Mutex()
    private val meReloadMutex = Mutex()
    private val backupAccessMutex = Mutex()
    private val adminBackupMutex = Mutex()
    /** Test seam: lets unit tests supply notification snapshots without the network. */
    internal var notificationFeedLoader: (suspend () -> com.artisha.engineer.data.NotificationFeed)? = null
    /** Test seams for admin flows; production always uses the real ApiClient. */
    internal var adminOverviewSource: (suspend () -> AdminOverview)? = null
    internal var adminSuiSource: (suspend () -> SuiSnapshot)? = null
    internal var adminPlanUpdater: (suspend (userId: Long, code: String, days: Long) -> UserPlanChangeResult)? = null
    internal var adminUserConfigsLoader: (suspend (Long) -> AdminUserConfigs)? = null
    internal var userBackupAccessSource: (suspend () -> List<BackupAccessLink>)? = null
    internal var adminBackupAccessSource: (suspend () -> List<AdminBackupAccessLink>)? = null
    internal var adminBackupCreator: (suspend (title: String, url: String, userIds: List<Long>) -> AdminBackupAccessLink)? = null
    internal var adminBackupUpdater: (suspend (id: Long, title: String, url: String, userIds: List<Long>) -> AdminBackupAccessLink)? = null
    internal var adminBackupDeleter: (suspend (id: Long) -> Unit)? = null
    /** Test seam so logout tests never touch the network. */
    internal var logoutSender: (suspend () -> Unit)? = null
    var previewNoNetwork by mutableStateOf(false)
    var googleWebOpen by mutableStateOf(false)
    var googleWebInvite by mutableStateOf("")
    var updatesOpen by mutableStateOf(false)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var initialized = false

    fun toast(message: String) { Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show() }
    private fun msg(t: Throwable): String = when (t) { is ApiException -> t.message; else -> t.message ?: "Проверь соединение и попробуй ещё раз." }

    fun bootstrap(scope: kotlinx.coroutines.CoroutineScope) {
        if (initialized || previewNoNetwork) return; initialized = true
        try { AppUpdater.get(context).autoCheckOnLaunch() } catch (_: Throwable) {}
        scope.launch {
            try { me = api.getMe() } catch (_: UnauthorizedException) { me = null } catch (t: Throwable) { bootError = msg(t) }
            try { status = api.getStatus() } catch (_: Throwable) {}
            try { monitor = api.getMonitor() } catch (_: Throwable) {}
            try { authMethods = api.getAuthMethods() } catch (_: Throwable) {}
            try { androidLatest = api.getAndroidLatest() } catch (_: Throwable) {}
            booting = false
            if (me?.accessState == "active") loadBackupAccess()
        }
    }

    suspend fun reloadMe(): Boolean = meReloadMutex.withLock {
        if (previewNoNetwork) return@withLock true
        try {
            val fresh = api.getMe()
            // A different account must never inherit cached links (user or admin side).
            if (me?.user?.id != fresh.user.id) { clearUserBackupAccess(); clearAdminBackupAccess() }
            me = fresh; lastError = null
            if (fresh.accessState == "active") loadBackupAccess() else clearUserBackupAccess()
            me != null
        }
        catch (_: UnauthorizedException) { me = null; clearUserBackupAccess(); clearAdminBackupAccess(); false }
        catch (t: Throwable) { lastError = msg(t); false }
    }

    /**
     * Rotation replaces the S-UI client and its subscription URL. Serialize it with the
     * periodic /api/me refresh so an older response cannot overwrite the newly issued key.
     */
    suspend fun regenerateKey(): Boolean = meReloadMutex.withLock {
        if (previewNoNetwork) return@withLock false
        try { me = api.regenerateKey(); lastError = null; true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { lastError = msg(t); false }
    }

    suspend fun refreshMonitorOnly() { if (previewNoNetwork) return; try { monitor = api.getMonitor(); status = api.getStatus() } catch (_: Throwable) {} }

    suspend fun reloadPublic() {
        if (previewNoNetwork) return
        try { status = api.getStatus() } catch (_: Throwable) {}
        try { monitor = api.getMonitor() } catch (_: Throwable) {}
        try { authMethods = api.getAuthMethods() } catch (_: Throwable) {}
        try { androidLatest = api.getAndroidLatest() } catch (_: Throwable) {}
    }

    suspend fun exchangeTicket(ticket: String): Boolean {
        return try { api.exchangeTicket(ticket); authNotice = null; reloadMe() }
        catch (t: Throwable) { authNotice = msg(t); false }
    }

    fun startGoogleAuth(invite: String = "") {
        if (!api.mobileAuthSupported) { googleWebInvite = invite; googleWebOpen = true; return }
        var u = BuildConfig.SITE_URL.trimEnd('/') + "/auth/google?mobile=1"
        if (invite.isNotBlank()) u += "&invite=" + URLEncoder.encode(invite.trim(), "UTF-8")
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (t: Throwable) { toast("Не удалось открыть браузер") }
    }

    fun acceptWebCookie(header: String?) {
        googleWebOpen = false
        if (header.isNullOrBlank() || !header.contains("artishavpn_session=")) { authNotice = "Не удалось получить сессию после входа."; return }
        api.importCookieHeader(header); api.csrf = ""
        appScope.launch { if (reloadMe()) { toast("Вход выполнен"); authNotice = null } else authNotice = lastError ?: "Сессия не подтверждена. Попробуй ещё раз." }
    }

    fun cancelGoogleWeb() { googleWebOpen = false }

    fun openUrl(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (t: Throwable) { toast("Не удалось открыть ссылку") }
    }


    suspend fun openSuiPanel() {
        if (previewNoNetwork) return
        suiPanelLoading = true
        try {
            val access = api.adminSuiAccess()
            if (access.url.isBlank() || access.cookieValue.isBlank()) { toast("S-UI не выдала сессию панели"); return }
            suiPanelAccess = access; suiPanelOpen = true
        } catch (t: Throwable) { toast(msg(t)) }
        finally { suiPanelLoading = false }
    }
    fun closeSuiPanel() { suiPanelOpen = false }
    suspend fun updateSuiClientConfigs(id: Long, inboundIDs: List<Long>): Boolean {
        return try {
            api.adminSuiConfigs(id, inboundIDs)
            loadAdminSui()
            toast(if (inboundIDs.isEmpty()) "Все конфиги клиента удалены" else "Конфиги клиента обновлены: " + inboundIDs.size)
            true
        } catch (t: Throwable) { toast(msg(t)); false }
    }

    suspend fun loadAdmin() {
        val source = adminOverviewSource
        if (previewNoNetwork && source == null) return
        adminLoading = true; adminError = null
        try { adminOverview = source?.invoke() ?: api.adminOverview(); adminError = null }
        catch (t: Throwable) { adminError = msg(t) }
        finally { adminLoading = false }
    }
    suspend fun loadAdminLive() {
        if (previewNoNetwork) return
        try { adminLive = api.adminLive(); adminError = null }
        catch (t: Throwable) { adminError = msg(t) }
    }
    /**
     * Changes a tariff package through the dedicated backend endpoint. This is intentionally
     * separate from `/limits`: packages are validated server-side (code + 0..3650 days) and
     * apply to both the profile and the linked S-UI client. Errors propagate to the dialog
     * so it can show them inline; the overview and S-UI snapshot are refreshed afterwards.
     */
    suspend fun changeUserPlan(userId: Long, code: String, days: Long): UserPlanChangeResult {
        val result = try {
            adminPlanUpdater?.invoke(userId, code, days) ?: api.adminChangeUserPlan(userId, code, days)
        } catch (e: UnauthorizedException) { me = null; throw e }
        loadAdmin()
        loadAdminSui()
        return result
    }
    /** Loads one user's personal configs only on explicit admin action (the overview stays secret-free). */
    suspend fun loadAdminUserConfigs(userId: Long): AdminUserConfigs {
        val source = adminUserConfigsLoader
        if (previewNoNetwork && source == null) throw IllegalStateException("Конфиги недоступны в офлайн-предпросмотре")
        return try { source?.invoke(userId) ?: api.adminUserConfigs(userId) }
        catch (e: UnauthorizedException) { me = null; throw e }
    }

    // ---- Backup access (developer-authored fallback links) ----

    private fun clearUserBackupAccess() { backupLinks = emptyList(); backupLinksError = null; backupLinksLoading = false }
    private fun clearAdminBackupAccess() { adminBackupLinks = emptyList(); adminBackupError = null; adminBackupLoading = false; adminBackupLoaded = false }

    /**
     * Loads the fallback links assigned to the signed-in user. Only an active account may see
     * them: any other state clears the cache and never calls the endpoint. Serialised so a slow
     * older reply cannot overwrite a newer snapshot.
     */
    suspend fun loadBackupAccess(): Boolean {
        if (me?.accessState != "active") { clearUserBackupAccess(); return false }
        val source = userBackupAccessSource
        if (previewNoNetwork && source == null) return true
        return backupAccessMutex.withLock {
            if (me?.accessState != "active") { clearUserBackupAccess(); return@withLock false }
            backupLinksLoading = true; backupLinksError = null
            try {
                backupLinks = source?.invoke() ?: api.getBackupAccess()
                backupLinksError = null; true
            } catch (e: CancellationException) { throw e }
            catch (_: UnauthorizedException) { me = null; clearUserBackupAccess(); clearAdminBackupAccess(); false }
            catch (t: Throwable) { backupLinksError = msg(t); false }
            finally { backupLinksLoading = false }
        }
    }

    /** Loads the admin backup-access list. URLs stay out of [adminOverview] by design. */
    suspend fun loadAdminBackupAccess(quiet: Boolean = false): Boolean {
        val source = adminBackupAccessSource
        if (previewNoNetwork && source == null) { adminBackupLoaded = true; adminBackupError = null; return true }
        // Serialised like the user list: the section, the refresh button and a post-save
        // refresh may overlap, and a slow old reply must not win over a newer snapshot.
        return adminBackupMutex.withLock {
            if (!quiet) adminBackupLoading = true
            try {
                adminBackupLinks = source?.invoke() ?: api.adminBackupAccess()
                adminBackupLoaded = true; adminBackupError = null; true
            } catch (e: CancellationException) { throw e }
            catch (_: UnauthorizedException) { me = null; clearUserBackupAccess(); clearAdminBackupAccess(); false }
            catch (t: Throwable) { if (!quiet) adminBackupError = msg(t); false }
            finally { if (!quiet) adminBackupLoading = false }
        }
    }

    private fun mergeAdminBackupLink(item: AdminBackupAccessLink) {
        adminBackupLinks = (adminBackupLinks.filterNot { it.id == item.id } + item)
            .sortedWith(compareByDescending<AdminBackupAccessLink> { it.updatedAt }.thenByDescending { it.id })
    }

    /**
     * Creates (null [id]) or updates one fallback link and refreshes the admin list. Errors are
     * rethrown so the editor can show them inline; the saved item is merged first so the list
     * still updates if the follow-up refresh fails. The developer may also be a recipient, so
     * the regular user's own card is refreshed too.
     */
    suspend fun saveAdminBackupAccess(id: Long?, title: String, url: String, userIds: List<Long>): AdminBackupAccessLink {
        val cleanTitle = title.trim()
        val cleanUrl = url.trim()
        val ids = userIds.distinct().sorted()
        val saved = try {
            if (id == null) adminBackupCreator?.invoke(cleanTitle, cleanUrl, ids) ?: api.adminCreateBackupAccess(cleanTitle, cleanUrl, ids)
            else adminBackupUpdater?.invoke(id, cleanTitle, cleanUrl, ids) ?: api.adminUpdateBackupAccess(id, cleanTitle, cleanUrl, ids)
        } catch (e: UnauthorizedException) { me = null; clearUserBackupAccess(); clearAdminBackupAccess(); throw e }
        mergeAdminBackupLink(saved)
        if (me?.accessState == "active") loadBackupAccess()
        loadAdminBackupAccess(quiet = true)
        return saved
    }

    /** Deletes one fallback link; errors are rethrown for the confirmation handler. */
    suspend fun deleteAdminBackupAccess(id: Long) {
        try { adminBackupDeleter?.invoke(id) ?: api.adminDeleteBackupAccess(id) }
        catch (e: UnauthorizedException) { me = null; clearUserBackupAccess(); clearAdminBackupAccess(); throw e }
        adminBackupLinks = adminBackupLinks.filterNot { it.id == id }
        if (me?.accessState == "active") loadBackupAccess()
        loadAdminBackupAccess(quiet = true)
    }

    suspend fun loadAdminSui() {
        val source = adminSuiSource
        if (previewNoNetwork && source == null) return
        try { adminSui = source?.invoke() ?: api.adminSuiSnapshot(); adminSuiError = null }
        catch (t: Throwable) { adminSuiError = msg(t) }
    }
    suspend fun loadAdminTelemetry(quiet: Boolean = false): Boolean {
        if (previewNoNetwork) return true
        if (!quiet) adminTelemetryLoading = true
        return try { adminTelemetry = api.adminTelemetryClients(); adminTelemetryError = null; true }
        catch (t: Throwable) { adminTelemetryError = msg(t); false }
        finally { if (!quiet) adminTelemetryLoading = false }
    }
    suspend fun loadAdminVpnMaintenance() {
        if (previewNoNetwork) return
        try { adminVpnMaintenance = api.getVpnMaintenance() } catch (_: Throwable) {}
    }
    suspend fun banAdminTelemetry(id: String, reason: String): Boolean {
        return try { api.adminBanTelemetry(id, reason); adminTelemetryDetail = api.adminTelemetryClient(id); loadAdminTelemetry(true); toast("Устройство заблокировано"); true }
        catch (t: Throwable) { toast(msg(t)); false }
    }
    suspend fun unbanAdminTelemetry(id: String): Boolean {
        return try { api.adminUnbanTelemetry(id); adminTelemetryDetail = api.adminTelemetryClient(id); loadAdminTelemetry(true); toast("Устройство разблокировано"); true }
        catch (t: Throwable) { toast(msg(t)); false }
    }
    suspend fun loadAdminTelemetryDetail(id: String, quiet: Boolean = false) {
        if (previewNoNetwork) return
        try { adminTelemetryDetail = api.adminTelemetryClient(id); adminTelemetryError = null }
        catch (t: Throwable) { if (!quiet) adminTelemetryError = msg(t) }
    }
    suspend fun deleteAdminTelemetry(id: String): Boolean {
        return try {
            api.adminDeleteTelemetry(id)
            if (adminTelemetryDetail?.id == id) adminTelemetryDetail = null
            loadAdminTelemetry(true); toast("Клиент и его лог удалены"); true
        } catch (t: Throwable) { toast(msg(t)); false }
    }
    suspend fun loadAdminSupport(quiet: Boolean = false): Boolean {
        if (previewNoNetwork) return true
        if (!quiet) adminSupportLoading = true
        return try { val res = api.adminSupportTickets(); adminSupportTickets = res.tickets; adminSupportCounts = res.counts; adminSupportError = null; true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { if (!quiet) adminSupportError = msg(t); false }
        finally { if (!quiet) adminSupportLoading = false }
    }
    suspend fun loadAdminSupportTicket(id: Long, quiet: Boolean = false): Boolean {
        if (previewNoNetwork) return true
        if (!quiet) adminSupportLoading = true
        return try { adminSupportDetail = api.adminSupportTicket(id); adminSupportError = null; true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { if (!quiet) { adminSupportError = msg(t); toast(msg(t)) }; false }
        finally { if (!quiet) adminSupportLoading = false }
    }
    suspend fun replyAdminSupport(id: Long, text: String): Boolean {
        if (text.isBlank()) { toast("Напишите ответ клиенту"); return false }
        adminSupportSending = true
        return try { adminSupportDetail = api.adminSupportReply(id, text.trim()); toast("Ответ отправлен клиенту"); loadAdminSupport(true); true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { toast(msg(t)); false }
        finally { adminSupportSending = false }
    }
    suspend fun closeAdminSupport(id: Long): Boolean {
        return try { adminSupportDetail = api.adminSupportClose(id); toast("Тикет закрыт"); loadAdminSupport(true); true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { toast(msg(t)); false }
    }
    suspend fun reopenAdminSupport(id: Long): Boolean {
        return try { adminSupportDetail = api.adminSupportReopen(id); toast("Тикет снова открыт"); loadAdminSupport(true); true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { toast(msg(t)); false }
    }
    suspend fun adminCall(block: suspend () -> Unit): Boolean {
        return try { block(); lastError = null; true }
        catch (_: UnauthorizedException) { me = null; false }
        catch (t: Throwable) { toast(msg(t)); lastError = msg(t); false }
    }

    suspend fun pollNotifications() {
        if (previewNoNetwork || me == null) return
        // The periodic loop, "Обновить", "Прочитать все" and approval completion may all call
        // this. Serialising the whole fetch+apply prevents a slower old reply from arriving after
        // a newer one and resetting the notifications (which used to close the approval dialog).
        notificationPollMutex.withLock {
            if (previewNoNetwork || me == null) return@withLock
            try {
                val feed = notificationFeedLoader?.invoke() ?: api.notifications()
                applyNotificationFeed(feed)
            } catch (_: UnauthorizedException) { me = null }
            catch (_: Throwable) {}
        }
    }

    /**
     * Applies one complete server snapshot. An open approval prompt is never cleared by a
     * poll: only a successful real decision ("Позже"/approve/reject) may close it. If another
     * administrator already processed the request, the dialog stays visible in a read-only
     * "already processed" state instead of silently vanishing before the admin can read it.
     */
    internal fun applyNotificationFeed(feed: com.artisha.engineer.data.NotificationFeed) {
        notifications = feed.items
        notificationUnread = feed.unread
        notificationLoaded = true
        val current = accessRequestNotification
        if (current != null) {
            feed.items.firstOrNull { it.id == current.id }?.let { fresh ->
                accessRequestNotification = fresh
            }
        } else {
            val candidate = feed.items.firstOrNull {
                it.kind == "access_request" && !it.read && !it.stale && it.dataUserId != null && !deferredNotificationIds.contains(it.id)
            }
            if (candidate != null) accessRequestNotification = candidate
        }
    }
    suspend fun pollPendingState() {
        if (previewNoNetwork || me == null) return
        val before = me?.accessState ?: return
        if (before == "active" || before == "profile_required") return
        try {
            val fresh = api.getMe()
            me = fresh
            if (before == "awaiting_code" && fresh.accessState == "active") toast("Доступ одобрен — ключ готов.")
        } catch (_: UnauthorizedException) { me = null } catch (_: Throwable) {}
    }
    suspend fun clearAllNotifications() {
        try {
            api.deleteAllNotifications()
            notifications = emptyList(); notificationUnread = 0; accessRequestNotification = null; deferredNotificationIds.clear()
            toast("Все уведомления удалены")
        } catch (_: UnauthorizedException) { me = null }
        catch (t: Throwable) { toast(msg(t)) }
    }
    suspend fun markAllNotificationsRead() {
        try {
            val res = api.markAllNotificationsRead()
            notifications = notifications.map { if (it.stale) it else it.copy(read = true) }
            notificationUnread = res.optInt("unread", 0)
            toast("Все уведомления прочитаны")
            pollNotifications()
        } catch (_: UnauthorizedException) { me = null }
        catch (t: Throwable) { toast(msg(t)) }
    }
    suspend fun markNotificationRead(id: Long) {
        try {
            val res = api.markNotificationRead(id)
            notificationUnread = res.optInt("unread", notificationUnread)
            notifications = notifications.map { if (it.id == id) it.copy(read = true) else it }
        } catch (_: Throwable) {}
    }
    suspend fun deferAccessRequest() {
        val n = accessRequestNotification ?: return
        // "Позже" must be reversible: keep it unread in the notification centre so the card can
        // reopen the approval prompt. Previously a stray outside tap marked it read and it was
        // never shown again.
        deferredNotificationIds.add(n.id)
        accessRequestNotification = null
    }

    /** Reopens an actionable access request from the notification centre (after "Позже"). */
    fun reopenAccessRequest(n: AppNotification) {
        if (n.kind != "access_request" || n.stale || n.dataUserId == null) return
        deferredNotificationIds.remove(n.id)
        accessRequestNotification = n
    }
    suspend fun completeAccessRequest(n: AppNotification) {
        if (!n.read) markNotificationRead(n.id)
        notifications = notifications.map { if (it.id == n.id) it.copy(read = true) else it }
        deferredNotificationIds.add(n.id)
        accessRequestNotification = null
        if (adminOverview != null) loadAdmin()
        pollNotifications()
    }
    suspend fun logout() {
        try { logoutSender?.invoke() ?: api.logout() } catch (_: Throwable) {}
        me = null; adminOverview = null; adminLive = null; authNotice = null
        adminSupportTickets = emptyList(); adminSupportDetail = null; adminSupportCounts = com.artisha.engineer.data.SupportCounts(); adminSupportError = null; adminSupportOpenId = null
        clearUserBackupAccess(); clearAdminBackupAccess()
        notifications = emptyList(); notificationUnread = 0; accessRequestNotification = null; notificationLoaded = false; deferredNotificationIds.clear()
    }
}
