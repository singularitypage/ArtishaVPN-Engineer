package com.artisha.engineer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset

@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ab.bg, Ab.bg2, Ab.bg)))) {
        Canvas(Modifier.matchParentSize()) {
            val step = 34.dp.toPx()
            var x = 0f
            while (x < size.width) { drawLine(Ab.accent.copy(alpha = 0.035f), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(Ab.accent.copy(alpha = 0.03f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
            drawCircle(brush = Brush.radialGradient(listOf(Ab.blue.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.92f, size.height * 0.06f), radius = size.width * 0.72f), radius = size.width * 0.72f, center = Offset(size.width * 0.92f, size.height * 0.06f))
        }
        content()
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, color: Color = Ab.surface, line: Color = Ab.line, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    if (LocalAdminSkin.current) {
        // Admin redesign: official-site translucent navy panel (app.css `.panel` / `.ops-tile`).
        val skinShape = RoundedCornerShape(20.dp)
        val fill = if (color == Ab.surface) Brush.verticalGradient(listOf(Adm.surfaceTop, Adm.surfaceBottom))
            else Brush.verticalGradient(listOf(color.copy(alpha = minOf(color.alpha, 0.82f)), Color(0xFF0A192B).copy(alpha = 0.82f)))
        val edge = if (line == Ab.line) Adm.line else line
        Column(modifier.fillMaxWidth().clip(skinShape).background(fill).border(1.dp, edge, skinShape).padding(padding), content = content)
        return
    }
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(color, Color(0xFF0A192B)))).border(1.dp, line, shape).padding(padding), content = content)
}

@Composable
fun Eyebrow(text: String, color: Color = Ab.accent) {
    if (LocalAdminSkin.current) {
        Text(text.uppercase(), color = if (color == Ab.accent) Adm.kicker else color, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp))
        return
    }
    Text(text.uppercase(), color = color, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.25.sp)
}

@Composable
fun Pill(text: String, color: Color = Ab.accent, solid: Boolean = false) {
    if (LocalAdminSkin.current) {
        // `.live-pill` / `.table-count`: tinted 28% outline + 9-12% fill.
        val shape = RoundedCornerShape(50)
        Box(Modifier.clip(shape).background(if (solid) color else color.copy(alpha = 0.10f)).border(1.dp, color.copy(alpha = if (solid) 0f else 0.28f), shape).padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(text, color = if (solid) Adm.onPrimary else color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.25.sp, maxLines = 1)
        }
        return
    }
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (solid) color else color.copy(alpha = 0.12f)).border(1.dp, color.copy(alpha = if (solid) 0f else 0.28f), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 4.dp)) {
        Text(text, color = if (solid) Color(0xFF031322) else color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun StatusDot(color: Color = Ab.green, size: Dp = 8.dp) { Box(Modifier.size(size).clip(CircleShape).background(color)) }

@Composable
fun BrandMark(size: Dp = 40.dp) {
    Box(Modifier.size(size).shadow(10.dp, RoundedCornerShape(13.dp), ambientColor = Ab.accent, spotColor = Ab.accent).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Ab.accent, Ab.blue, Ab.accent2))), contentAlignment = Alignment.Center) {
        Text("A", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.55f).sp)
    }
}

@Composable
fun BraNdHeader(subtitle: String = "ЛИЧНЫЙ КАБИНЕТ") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        BrandMark()
        Column { Text("Artisha Continuum Engineer", style = MaterialTheme.typography.titleLarge, color = Ab.ink, maxLines = 1); Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Ab.muted, letterSpacing = 1.3.sp) }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false, icon: ImageVector? = null) {
    if (LocalAdminSkin.current) {
        // `.btn-primary`: 135deg cyan→blue gradient, navy text, 48dp action height.
        val skinShape = RoundedCornerShape(14.dp)
        val active = enabled && !loading
        val fg = if (active) Adm.onPrimary else Ab.muted
        val fill = if (active) Brush.linearGradient(listOf(Adm.primaryStart, Adm.primaryEnd))
            else Brush.linearGradient(listOf(Color(0xFF1A3049), Color(0xFF14283F)))
        Row(modifier.fillMaxWidth().height(48.dp).clip(skinShape).background(fill).clickable(enabled = active, onClick = onClick).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (loading) { CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp) }
            else {
                if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(7.dp)) }
                Text(text, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        return
    }
    val shape = RoundedCornerShape(16.dp)
    val fg = if (enabled && !loading) Color(0xFF031322) else Ab.muted
    Row(modifier.fillMaxWidth().height(52.dp).clip(shape).background(if (enabled && !loading) Brush.horizontalGradient(listOf(Ab.accent, Ab.blue)) else Brush.horizontalGradient(listOf(Ab.line, Ab.line))).clickable(enabled = enabled && !loading, onClick = onClick).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (loading) { CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp) }
        else { if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp)); if (icon != null) Spacer(Modifier.width(8.dp)); Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, color: Color = Ab.soft) {
    if (LocalAdminSkin.current) {
        // `.btn-glass` (and `.btn-danger` for destructive actions).
        val skinShape = RoundedCornerShape(13.dp)
        val danger = color == Ab.red
        val bg = if (danger) Color(0xFF431C2B) else Adm.glassButton
        val edge = if (danger) Color(0xFF7E394A) else Adm.line
        val fg = when { danger -> Color(0xFFFFD4D9); color == Ab.soft -> Color(0xFFE3EFFE); else -> color }
        Row(modifier.height(44.dp).clip(skinShape).background(bg).border(1.dp, edge, skinShape).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) { Icon(icon, null, tint = if (enabled) fg else Ab.dim, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)) }
            Text(text, color = if (enabled) fg else Ab.dim, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), maxLines = 1)
        }
        return
    }
    val shape = RoundedCornerShape(15.dp)
    Row(modifier.height(46.dp).clip(shape).background(Ab.surfaceHigh.copy(alpha = 0.75f)).border(1.dp, Ab.line, shape).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun TinyIconButton(icon: ImageVector, onClick: () -> Unit, tint: Color = Ab.soft, contentDescription: String? = null) {
    val admin = LocalAdminSkin.current
    val shape = RoundedCornerShape(11.dp)
    Box(Modifier.size(36.dp).clip(shape).background(if (admin) Adm.glassButton else Ab.surfaceHigh.copy(alpha = 0.8f)).border(1.dp, if (admin) Adm.line else Ab.line, shape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, contentDescription, tint = if (admin && tint == Ab.soft) Color(0xFFE3EFFE) else tint, modifier = Modifier.size(18.dp)) }
}

@Composable
fun IconTile(icon: ImageVector, tint: Color = Ab.accent, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)).border(1.dp, tint.copy(alpha = 0.23f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.53f)) }
}

@Composable
fun SectionLine(eyebrow: String, title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    if (LocalAdminSkin.current) {
        // `.panel-top` kicker row + `.panel`/`.live-head h2` size, without a surrounding card.
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(eyebrow.uppercase(), color = Adm.panelKicker, fontSize = 9.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp, modifier = Modifier.weight(1f))
                trailing()
            }
            Spacer(Modifier.height(7.dp))
            Text(title, color = Adm.headline, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Eyebrow(eyebrow); Spacer(Modifier.height(4.dp)); Text(title, style = MaterialTheme.typography.headlineMedium) }
        trailing()
    }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)? = null) {
    GlassCard(color = Ab.mixRed, line = Ab.red.copy(alpha = 0.25f), padding = 14.dp) {
        Text(message, color = Ab.red, style = MaterialTheme.typography.bodySmall)
        if (onRetry != null) { Spacer(Modifier.height(8.dp)); Text("Повторить", color = Ab.accent, modifier = Modifier.clickable(onClick = onRetry), style = MaterialTheme.typography.labelMedium) }
    }
}

@Composable
fun InfoBanner(text: String, icon: ImageVector = Icons.Rounded.Lock) {
    if (LocalAdminSkin.current) {
        val shape = RoundedCornerShape(14.dp)
        Row(Modifier.fillMaxWidth().clip(shape).background(Color(0x1463D2FF)).border(1.dp, Color(0x2663D2FF), shape).padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Adm.kicker, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(9.dp)); Text(text, color = Adm.description, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        return
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Ab.accent.copy(alpha = 0.1f)).border(1.dp, Ab.accent.copy(alpha = 0.22f), RoundedCornerShape(15.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Ab.accent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(9.dp)); Text(text, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun AppField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, placeholder: String? = null, keyboardType: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, enabled: Boolean = true, visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None) {
    val admin = LocalAdminSkin.current
    val colors = if (admin) OutlinedTextFieldDefaults.colors(
        focusedTextColor = Adm.headline, unfocusedTextColor = Adm.headline,
        focusedBorderColor = Adm.kicker, unfocusedBorderColor = Adm.line, disabledBorderColor = Adm.line,
        cursorColor = Adm.kicker, focusedLabelColor = Adm.kicker, unfocusedLabelColor = Adm.statLabel, disabledLabelColor = Adm.statSub,
        focusedContainerColor = Adm.fieldBg, unfocusedContainerColor = Adm.fieldBg, disabledContainerColor = Adm.fieldBg.copy(alpha = 0.55f),
        disabledTextColor = Adm.statSub, focusedPlaceholderColor = Adm.dim, unfocusedPlaceholderColor = Adm.dim, errorBorderColor = Ab.red,
    ) else OutlinedTextFieldDefaults.colors(focusedTextColor = Ab.ink, unfocusedTextColor = Ab.ink, focusedBorderColor = Ab.accent, unfocusedBorderColor = Ab.line, cursorColor = Ab.accent, focusedLabelColor = Ab.accent, unfocusedLabelColor = Ab.muted, focusedContainerColor = Ab.surface, unfocusedContainerColor = Ab.surface, disabledContainerColor = Ab.surface.copy(alpha = 0.4f), disabledTextColor = Ab.muted, focusedPlaceholderColor = Ab.dim, unfocusedPlaceholderColor = Ab.dim)
    OutlinedTextField(value = value, onValueChange = onValueChange, modifier = modifier.fillMaxWidth(), label = { Text(label) }, placeholder = placeholder?.let { { Text(it, color = Ab.dim) } }, singleLine = singleLine, enabled = enabled, keyboardOptions = KeyboardOptions(keyboardType = keyboardType), visualTransformation = visualTransformation, shape = RoundedCornerShape(if (admin) 12.dp else 14.dp), textStyle = MaterialTheme.typography.bodyMedium, colors = colors)
}

@Composable
fun MetricTile(label: String, value: String, sub: String? = null, tint: Color = Ab.accent, modifier: Modifier = Modifier) {
    if (LocalAdminSkin.current) {
        // `.stat-grid article` / `.sui-stat`: uniform glass tile, tinted value, tiny uppercase label.
        val shape = RoundedCornerShape(16.dp)
        Column(modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xA0132740), Color(0x990C1D31)))).border(1.dp, Adm.line, shape).padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(label.uppercase(), color = Adm.statLabel, fontSize = 8.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.85.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(value, color = tint, fontSize = 30.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, maxLines = 1)
            if (sub != null) { Spacer(Modifier.height(3.dp)); Text(sub, color = Adm.statSub, fontSize = 9.5.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        return
    }
    GlassCard(modifier = modifier, color = tint.copy(alpha = 0.09f).compositeOver(Ab.surface), line = tint.copy(alpha = 0.24f), padding = 14.dp) {
        Text(label.uppercase(), color = Ab.muted, style = MaterialTheme.typography.labelSmall, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(5.dp)); Text(value, style = MaterialTheme.typography.displaySmall, color = tint)
        if (sub != null) { Spacer(Modifier.height(3.dp)); Text(sub, style = MaterialTheme.typography.bodySmall, color = Ab.muted) }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = Ab.surface, titleContentColor = Ab.ink, textContentColor = Ab.soft,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = { onConfirm() }) { Text(confirmLabel, color = if (danger) Ab.red else Ab.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Ab.muted) } })
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) { Box(modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ab.accent, strokeWidth = 2.dp) } }

@Composable
fun EmptyMessage(text: String) { Text(text, modifier = Modifier.fillMaxWidth().padding(22.dp), color = Ab.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }

@Composable
fun CodeText(text: String, color: Color = Ab.accent, modifier: Modifier = Modifier) { Text(text, color = color, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, fontSize = 13.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis) }
