package com.artisha.engineer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artisha.engineer.AppState
import com.artisha.engineer.BuildConfig

/**
 * Scope flag for the Engineer admin redesign. Only the developer panel (and its dialogs) switches
 * shared primitives to the official Artisha Continuum mobile-admin look; screens outside admin keep the
 * original glass style untouched.
 */
internal val LocalAdminSkin = compositionLocalOf { false }

@Composable
internal fun ProvideAdminSkin(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAdminSkin provides true, content = content)
}

/**
 * Tokens copied from the official site admin (artishavpn-go/templates/index.gohtml +
 * artishavpn-web/static/app.css): translucent navy panels, hairline ice-blue borders, cyan kicker
 * text, mono code badges and the blue pill navigation.
 */
internal object Adm {
    val surfaceTop = Color(0xB3132741)
    val surfaceBottom = Color(0xA60C1D31)
    val panel = Color(0xAD122339)
    val line = Color(0x21B7D8FF)
    val lineStrong = Color(0x3BB7D8FF)
    val rowLine = Color(0x14B7D8FF)
    val kicker = Color(0xFF79D4FF)
    val panelKicker = Color(0xFF7EABCA)
    val panelCode = Color(0xFF668EAB)
    val titleAccent = Color(0xFF84DCFF)
    val headline = Color(0xFFEEF8FF)
    val description = Color(0xFF91AEC7)
    val bodySoft = Color(0xFFB3C7DC)
    val statLabel = Color(0xFF7FA2BF)
    val statSub = Color(0xFF7596B0)
    val statAccent = Color(0xFF81DCFF)
    val statAmber = Color(0xFFFFD07C)
    val statViolet = Color(0xFFB4B0FF)
    val statGreen = Color(0xFF7CEDBD)
    val green = Color(0xFF73EFB9)
    val chipBg = Color(0xCC0B1D30)
    val chipText = Color(0xFFB7D8EE)
    val primaryStart = Color(0xFF5BC9FF)
    val primaryEnd = Color(0xFF4A8DFF)
    val onPrimary = Color(0xFF061526)
    val fieldBg = Color(0xFF07182B)
    val glassButton = Color(0x1791BEFF)
    val muted = Color(0xFF839AB3)
    val dim = Color(0xFF5D7793)
    val amber = Color(0xFFFFC66D)
}

/** Official site brand mark: gradient tile with a shield + terminal prompt glyph. */
@Composable
internal fun AdminBrandMark(size: Dp = 32.dp) {
    val shape = RoundedCornerShape(size * 0.29f)
    Box(
        modifier = Modifier.size(size).shadow(8.dp, shape, ambientColor = Color(0xFF3A97FF), spotColor = Color(0xFF3A97FF))
            .clip(shape).background(Brush.linearGradient(listOf(Color(0xFF72D9FF), Color(0xFF6178FF))), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val u = this.size.width / 40f
            val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val shield = Path().apply {
                moveTo(20f * u, 8.6f * u)
                lineTo(29.5f * u, 12f * u)
                lineTo(29.5f * u, 19.3f * u)
                cubicTo(29.5f * u, 25.1f * u, 25.8f * u, 29.2f * u, 20f * u, 31.3f * u)
                cubicTo(14.2f * u, 29.2f * u, 10.5f * u, 25.1f * u, 10.5f * u, 19.3f * u)
                lineTo(10.5f * u, 12f * u)
                close()
            }
            drawPath(shield, color = Color.White, style = stroke)
            val prompt = Path().apply {
                moveTo(16.3f * u, 18.2f * u)
                lineTo(20.4f * u, 20.3f * u)
                lineTo(16.3f * u, 22.4f * u)
                moveTo(22.3f * u, 23.3f * u)
                lineTo(26.3f * u, 23.3f * u)
            }
            drawPath(prompt, color = Color.White, style = stroke)
        }
    }
}

/** Fixed 64dp top bar, mirroring `.site-head` / `.head-inner` at the site's mobile breakpoint. */
@Composable
internal fun AdminTopBar(state: AppState, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color(0xF207111F))) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdminBrandMark(32.dp)
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Artisha", color = Ab.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, maxLines = 1)
                Text(" СБП", color = Color(0xFF8CDCFF), fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            TinyIconButton(Icons.Rounded.Refresh, onRefresh, tint = Color(0xFFB9DFF7), contentDescription = "Обновить")
            Spacer(Modifier.width(7.dp))
            val initial = state.me?.user?.displayName?.trim()?.take(1)?.uppercase().orEmpty().ifBlank { "A" }
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF173D61), Color(0xFF263366))))
                    .border(1.dp, Color(0x8869C9FF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(initial, color = Color(0xFFBDEFFF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.line))
    }
}

/** `.app-topline`: breadcrumbs + secure admin tag with a hairline bottom border. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminBreadcrumb() {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        FlowRow(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Администрирование", color = Adm.dim, fontSize = 10.sp, letterSpacing = 0.2.sp)
                Text("  /  ", color = Color(0xFF50738F), fontSize = 10.sp)
                Text("Artisha Continuum", color = Adm.dim, fontSize = 10.sp, letterSpacing = 0.2.sp)
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0x2458E3A2)).border(1.dp, Color(0xFF70E5BC), CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("Администратор · глобальный обзор", color = Color(0xFF7FB4CC), fontSize = 10.sp, letterSpacing = 0.1.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Adm.line))
    }
}

/** `.kicker` with the site's 16dp leading hairline. */
@Composable
internal fun AdminKicker(text: String, color: Color = Adm.kicker) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(16.dp).height(1.dp).background(color.copy(alpha = 0.8f)))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), color = color, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
    }
}

/** `.cab-head`: kicker, two-tone title, subtitle and the status terminal from the web admin. */
@Composable
internal fun AdminHero(state: AppState, lastRefresh: Long) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        AdminKicker("Глобальная статистика")
        Spacer(Modifier.height(9.dp))
        Text(
            text = buildAnnotatedString {
                append("Панель ")
                withStyle(SpanStyle(color = Adm.titleAccent)) { append("разработчика.") }
            },
            color = Ab.ink,
            fontFamily = ArtishaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            letterSpacing = (-1.1).sp,
            // Fits on one line at the 412dp test width; wraps instead of ellipsizing on narrow phones.
            maxLines = 2,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Пользователи, приглашения и персональные ключи — в одном месте. Эти данные не видны обычным пользователям.",
            color = Adm.bodySoft,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(14.dp))
        AdminStatusTerminal(state, lastRefresh)
    }
}

@Composable
private fun AdminStatusTerminal(state: AppState, lastRefresh: Long) {
    val ov = state.adminOverview
    val nodeColor = when (ov?.nodeOnline) { true -> Adm.green; false -> Ab.red; null -> Adm.statSub }
    val nodeLabel = when (ov?.nodeOnline) { true -> "ONLINE"; false -> "OFFLINE"; null -> "…" }
    val apiColor = when (ov?.coreApiOnline) { true -> Adm.green; false -> Ab.red; null -> Adm.statSub }
    val apiLabel = when (ov?.coreApiOnline) { true -> "ONLINE"; false -> "OFFLINE"; null -> "…" }
    val shape = RoundedCornerShape(13.dp)
    Column(
        Modifier.widthIn(min = 224.dp, max = 310.dp).clip(shape)
            .background(Color(0x8C122339)).border(1.dp, Adm.line, shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        AdminTerminalLine("Сетевое ядро", nodeLabel, nodeColor, dot = true)
        AdminTerminalLine("S-UI API", apiLabel, apiColor)
        AdminTerminalLine("Роль", "Администратор", Adm.green)
        Spacer(Modifier.height(4.dp))
        Text("Artisha Continuum v" + BuildConfig.VERSION_NAME, color = Color(0xFF98C8E1), fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 0.8.sp)
        Text("Снимок обновлён " + timeAgo(lastRefresh / 1000), color = Color(0xFF6688A3), fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 0.5.sp)
    }
}

@Composable
private fun AdminTerminalLine(label: String, value: String, valueColor: Color, dot: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(19.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot) {
            StatusDot(valueColor, 6.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = Color(0xFF94B5CE), fontSize = 10.5.sp, letterSpacing = 0.1.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, maxLines = 1)
    }
}

/** Panel kicker + mono code badge, as in the `.panel-top` rows of the website admin. */
@Composable
internal fun AdminCodeBadge(code: String) {
    Text(
        code,
        color = Adm.panelCode,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.3.sp,
        modifier = Modifier.clip(RoundedCornerShape(7.dp)).border(1.dp, Adm.line, RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

/** `.panel`: 20dp glass card with a 1px ice-blue border and the optional `.panel-top` row. */
@Composable
internal fun AdminPanel(
    modifier: Modifier = Modifier,
    kicker: String? = null,
    code: String? = null,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Adm.surfaceTop, Adm.surfaceBottom)))
            .border(1.dp, Adm.line, shape).padding(padding),
    ) {
        if (kicker != null || code != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (kicker ?: "").uppercase(), color = Adm.panelKicker, fontSize = 9.5.sp, lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (code != null) { Spacer(Modifier.width(8.dp)); AdminCodeBadge(code) }
            }
        }
        content()
    }
}

/** `.live-head`/`.table-head` inside a panel: 22sp title, 12.5sp description, optional trailing. */
@Composable
internal fun AdminPanelTitle(title: String, description: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Adm.headline, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp)
            if (description != null) {
                Spacer(Modifier.height(5.dp))
                Text(description, color = Adm.description, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
        }
        trailing()
    }
    Spacer(Modifier.height(14.dp))
}

/** Official-style section header for admin tabs that are not wrapped in a single panel. */
@Composable
internal fun AdminSectionHeader(
    kicker: String,
    code: String,
    title: String,
    description: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                kicker.uppercase(), color = Adm.panelKicker, fontSize = 9.5.sp, lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp, modifier = Modifier.weight(1f),
            )
            trailing()
            Spacer(Modifier.width(7.dp))
            AdminCodeBadge(code)
        }
        Spacer(Modifier.height(7.dp))
        Text(title, color = Adm.headline, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp)
        if (description != null) {
            Spacer(Modifier.height(5.dp))
            Text(description, color = Adm.description, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Solid glass sheet used inside dialogs so the panel reads well over the dialog scrim. */
@Composable
internal fun AdminDialogCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF11263F), Color(0xFF0B1C30))))
            .border(1.dp, Adm.lineStrong, shape).padding(padding),
        content = content,
    )
}

/** Compact inset card used inside admin panels (traffic block, dialogs' profile summary, etc.). */
@Composable
internal fun AdminInsetCard(
    modifier: Modifier = Modifier,
    padding: Dp = 13.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Color(0x590B1D30)).border(1.dp, Adm.line, shape).padding(padding),
        content = content,
    )
}

/** `.live-pill`: tiny mono/uppercase status chip. */
@Composable
internal fun AdminLivePill(text: String, color: Color = Adm.green) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.09f)).border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(text.uppercase(), color = color, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

/** Sub-heading used above form controls inside a panel. */
@Composable
internal fun AdminFieldLabel(text: String) {
    Text(text.uppercase(), color = Color(0xFF80A0BA), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.85.sp)
}
