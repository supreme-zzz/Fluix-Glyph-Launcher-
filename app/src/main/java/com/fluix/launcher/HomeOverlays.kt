package com.fluix.launcher

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun QuickSettingsOverlay(
    prefs: Prefs,
    accent: Color,
    canEditHome: Boolean,
    editHomeMode: Boolean,
    onToggleEditHome: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenMainMenu: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Surface(
            color = Color(0xFF16161C),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 14.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(top = 68.dp, end = 16.dp)
                .width(228.dp)
                .graphicsLayer {
                    val v = anim.value
                    alpha = v.coerceIn(0f, 1f)
                    val s = 0.86f + 0.14f * v
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                QuickMenuItem("Wi-Fi") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                }
                QuickMenuItem("Bluetooth") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
                QuickMenuItem("Display") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                }
                QuickMenuItem("Sound") {
                    onDismiss()
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
                QuickMenuItem("Wallpaper", onClick = onOpenWallpaper)
                QuickMenuItem("Recent apps", onClick = onOpenRecents)
                if (canEditHome) {
                    QuickMenuItem(if (editHomeMode) "Finish editing Home" else "Edit Home layout") {
                        onToggleEditHome()
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 4.dp))
                QuickMenuItem("Fluix settings", textColor = accent, onClick = onOpenMainMenu)
            }
        }
    }
}

@Composable
fun EmptySpaceMenuSheet(
    prefs: Prefs,
    accent: Color,
    currentPage: Int,
    pageCount: Int,
    defaultPage: Int,
    onSetDefaultPage: () -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenAddApp: () -> Unit,
    onCreateFolder: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenRecents: () -> Unit,
    onEditLayout: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.58f * anim.value).coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 260f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .align(Alignment.CenterHorizontally)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Home Options", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Page ${currentPage + 1} of $pageCount" +
                                if (currentPage == defaultPage) " · Default" else "",
                            color = Color(0xFF9A9AA6),
                            fontSize = 12.sp
                        )
                    }
                    if (currentPage != defaultPage) {
                        Text(
                            "Set Default",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF23232C))
                                .clickable(onClick = onSetDefaultPage)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmptyMenuTile(Icons.Default.Wallpaper, "Wallpaper", accent, Modifier.weight(1f), onOpenWallpaper)
                    EmptyMenuTile(Icons.Default.Widgets, "Widgets", accent, Modifier.weight(1f), onOpenWidgets)
                    EmptyMenuTile(Icons.Default.AddToHomeScreen, "Add App", accent, Modifier.weight(1f), onOpenAddApp)
                    EmptyMenuTile(Icons.Default.CreateNewFolder, "Folder", accent, Modifier.weight(1f), onCreateFolder)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmptyMenuTile(Icons.Default.GridView, "Pages", accent, Modifier.weight(1f), onOpenOverview)
                    EmptyMenuTile(Icons.Default.History, "Recents", accent, Modifier.weight(1f), onOpenRecents)
                    EmptyMenuTile(Icons.Default.OpenWith, "Arrange", accent, Modifier.weight(1f), onEditLayout)
                    EmptyMenuTile(Icons.Default.Tune, "Settings", accent, Modifier.weight(1f), onOpenSettings)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pageCount < 5) {
                        OutlinedButton(onClick = onAddPage, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add page", color = Color.White, fontSize = 12.sp)
                        }
                    }
                    if (pageCount > 1) {
                        OutlinedButton(onClick = onRemovePage, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Remove page", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMenuTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1F1F26))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerAppActionSheet(
    app: AppEntry,
    onHome: Boolean,
    onDock: Boolean,
    isPrivate: Boolean,
    isHidden: Boolean,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onOpenApp: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onPlaceOnHome: () -> Unit,
    onLaunchShortcut: (ShortcutOption) -> Unit,
    onPinShortcut: (ShortcutOption) -> Unit,
    onTogglePrivate: () -> Unit,
    onToggleHidden: () -> Unit,
    onShare: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onForceStop: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val anim = remember(app.componentName) { Animatable(0f) }
    var shortcuts by remember(app.packageName) { mutableStateOf<List<ShortcutOption>>(emptyList()) }

    LaunchedEffect(app.componentName) {
        anim.animateTo(1f, fluixFloatSpring(prefs))
    }
    LaunchedEffect(app.packageName) {
        shortcuts = loadAppShortcuts(context, app.packageName)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.64f * anim.value).coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 280f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val appImage = remember(app.icon) { app.icon.asImageBitmap() }
                    Image(
                        bitmap = appImage,
                        contentDescription = app.label,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.size(52.dp).clip(iconShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("${app.categoryName} · ${app.packageName}", color = Color(0xFF9A9AA6), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onOpenApp) {
                        Icon(Icons.Default.OpenInNew, contentDescription = "Open", tint = accent)
                    }
                }

                if (shortcuts.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1E1E26))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Deep Shortcuts", color = Color(0xFF9A9AA6), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        shortcuts.forEach { sc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onLaunchShortcut(sc) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (sc.icon != null) {
                                        val scImage = remember(sc.icon) { sc.icon.asImageBitmap() }
                                        Image(
                                            bitmap = scImage,
                                            contentDescription = sc.label,
                                            modifier = Modifier.size(22.dp).clip(CircleShape)
                                        )
                                    }
                                    Text(sc.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onPinShortcut(sc) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.PushPin, contentDescription = "Pin shortcut", tint = accent, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggleHome,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Icon(if (onHome) Icons.Default.DeleteOutline else Icons.Default.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (onHome) "Remove Home" else "Add to Home", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    SheetSecondaryButton(
                        icon = Icons.Default.Dock,
                        label = if (onDock) "Undock" else "Dock",
                        modifier = Modifier.weight(0.75f),
                        onClick = onToggleDock
                    )
                }

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionPill(Icons.Default.OpenWith, "Place on Home", onPlaceOnHome)
                    ActionPill(Icons.Default.Lock, if (isPrivate) "Unhide Private" else "Private", onTogglePrivate)
                    ActionPill(Icons.Default.VisibilityOff, if (isHidden) "Show in Drawer" else "Hide", onToggleHidden)
                    ActionPill(Icons.Default.Share, "Share", onShare)
                    ActionPill(Icons.Default.Info, "App info", onOpenAppInfo)
                    ActionPill(Icons.Default.StopCircle, "Force stop", onForceStop)
                    if (app.packageName != context.packageName) {
                        ActionPill(Icons.Default.DeleteOutline, "Uninstall", onUninstall, Color(0xFFF87171))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF25252E))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeItemActionSheet(
    item: HomeItem,
    previewBmp: Bitmap?,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onMove: () -> Unit,
    onToggleDock: () -> Unit,
    onCreateFolderFromItem: () -> Unit,
    onOpenFolder: () -> Unit,
    onResize: (Int, Int) -> Unit,
    onOpenAppInfo: () -> Unit,
    onForceStop: () -> Unit,
    onShare: () -> Unit,
    onUninstall: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val anim = remember(item.id) { Animatable(0f) }
    LaunchedEffect(item.id) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.62f * anim.value).coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 260f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(Modifier.height(14.dp))
                if (previewBmp != null) {
                    val previewImage = remember(previewBmp) { previewBmp.asImageBitmap() }
                    Image(
                        bitmap = previewImage,
                        contentDescription = item.label,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.size(56.dp).clip(iconShape)
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(item.label.ifBlank { item.packageName }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (item.isDock) "Dock · Slot ${item.col + 1}"
                    else "Page ${item.page + 1} · Row ${item.row + 1}, Col ${item.col + 1} · ${item.colSpan}×${item.rowSpan}",
                    color = Color(0xFF9A9AA6),
                    fontSize = 12.sp
                )

                if ((item.type == HomeItemType.WIDGET || item.type == HomeItemType.SHORTCUT || item.type == HomeItemType.FOLDER) && !item.isDock) {
                    Spacer(Modifier.height(12.dp))
                    val maxC = if (item.type == HomeItemType.FOLDER) 3.coerceAtMost(prefs.homeCols) else prefs.homeCols
                    val maxR = if (item.type == HomeItemType.FOLDER) 3.coerceAtMost(prefs.homeRows) else prefs.homeRows
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1F1F27))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AspectRatio, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Text("Size ${item.colSpan}×${item.rowSpan}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SizeAdjustChip("W-") { onResize((item.colSpan - 1).coerceAtLeast(1), item.rowSpan) }
                            SizeAdjustChip("W+") { onResize((item.colSpan + 1).coerceAtMost(maxC), item.rowSpan) }
                            SizeAdjustChip("H-") { onResize(item.colSpan, (item.rowSpan - 1).coerceAtLeast(1)) }
                            SizeAdjustChip("H+") { onResize(item.colSpan, (item.rowSpan + 1).coerceAtMost(maxR)) }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onMove,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Move", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onRemove,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF272730), contentColor = Color.White),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Remove", fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.type != HomeItemType.WIDGET && item.colSpan == 1 && item.rowSpan == 1) {
                        ActionPill(
                            icon = if (item.isDock) Icons.Default.Home else Icons.Default.Dock,
                            label = if (item.isDock) "Move to Home" else "Move to Dock",
                            onClick = onToggleDock
                        )
                    }
                    if (item.type == HomeItemType.FOLDER) {
                        ActionPill(Icons.Default.OpenInNew, "Open folder", onOpenFolder)
                    }
                    if (item.type == HomeItemType.APP || item.type == HomeItemType.SHORTCUT) {
                        ActionPill(Icons.Default.CreateNewFolder, "New folder", onCreateFolderFromItem)
                    }
                    if (item.type == HomeItemType.APP) {
                        ActionPill(Icons.Default.Share, "Share", onShare)
                        ActionPill(Icons.Default.Info, "App info", onOpenAppInfo)
                        ActionPill(Icons.Default.StopCircle, "Force stop", onForceStop)
                        if (item.packageName != context.packageName) {
                            ActionPill(Icons.Default.DeleteOutline, "Uninstall", onUninstall, Color(0xFFF87171))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SizeAdjustChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2D2D38))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}

@Composable
fun FolderPopupOverlay(
    folder: HomeItem,
    apps: List<AppEntry>,
    shortcutIcons: Map<String, Bitmap>,
    badgeCounts: Map<String, Int>,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onRename: (String) -> Unit,
    onLaunchChild: (HomeFolderChild) -> Unit,
    onRemoveChild: (String) -> Unit,
    onAddAppsToFolder: () -> Unit,
    onResizeFolder: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember(folder.id) { Animatable(0f) }
    var nameText by remember(folder.id, folder.label) { mutableStateOf(folder.label) }
    LaunchedEffect(folder.id) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.68f * anim.value).coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (nameText.trim() != folder.label) onRename(nameText)
                    onDismiss()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF17171D),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    val s = 0.84f + 0.16f * anim.value
                    scaleX = s
                    scaleY = s
                }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BasicTextField(
                        value = nameText,
                        onValueChange = {
                            nameText = it
                            onRename(it)
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onAddAppsToFolder, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add app to folder", tint = accent)
                    }
                }
                Spacer(Modifier.height(14.dp))

                if (folder.children.isEmpty()) {
                    Text("Empty folder. Tap + to add apps.", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                } else {
                    val rows = folder.children.chunked(4)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { rowChildren ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (i in 0 until 4) {
                                    val child = rowChildren.getOrNull(i)
                                    if (child != null) {
                                        val bmp = resolveFolderChildBitmap(child, apps, shortcutIcons)
                                        val badge = if (prefs.notificationBadgesEnabled) badgeCounts[child.packageName] ?: 0 else 0
                                        Box(modifier = Modifier.weight(1f)) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onLaunchChild(child) }
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                Box {
                                                    if (bmp != null) {
                                                        val childImage = remember(bmp) { bmp.asImageBitmap() }
                                                        Image(
                                                            bitmap = childImage,
                                                            contentDescription = child.label,
                                                            filterQuality = FilterQuality.High,
                                                            modifier = Modifier.size(48.dp).clip(iconShape)
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier.size(48.dp).clip(iconShape).background(Color(0xFF282832)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(child.label.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    if (badge > 0) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .size(12.dp)
                                                                .clip(CircleShape)
                                                                .background(accent)
                                                                .border(1.5.dp, Color(0xFF17171D), CircleShape)
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    child.label,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF2D2D36))
                                                    .clickable { onRemoveChild(child.id) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(10.dp))
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (!folder.isDock) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Grid Size:", color = Color(0xFF9A9AA6), fontSize = 11.sp)
                        SizeAdjustChip("1×1") { onResizeFolder(1, 1) }
                        SizeAdjustChip("2×1") { onResizeFolder(2, 1) }
                        SizeAdjustChip("2×2") { onResizeFolder(2, 2) }
                        SizeAdjustChip("3×2") { onResizeFolder(3, 2) }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetPickerSheet(
    prefs: Prefs,
    accent: Color,
    onSelectWidget: (WidgetProviderEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var widgets by remember { mutableStateOf<List<WidgetProviderEntry>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    val anim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        anim.animateTo(1f, fluixFloatSpring(prefs))
    }
    LaunchedEffect(prefs.homeCols, prefs.homeRows) {
        widgets = loadInstalledWidgets(context, prefs.homeCols, prefs.homeRows)
    }

    val filtered = remember(widgets, search) {
        if (search.isBlank()) widgets
        else widgets.filter {
            it.widgetLabel.contains(search, ignoreCase = true) ||
                it.appLabel.contains(search, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.65f * anim.value).coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 280f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Add Widget", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9A9AA6))
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF22222A))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    if (search.isEmpty()) Text("Filter widgets...", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.providerInfo.provider.flattenToString() }) { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E1E25))
                                .clickable { onSelectWidget(w) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (w.preview != null) {
                                val widgetImage = remember(w.preview) { w.preview.asImageBitmap() }
                                Image(
                                    bitmap = widgetImage,
                                    contentDescription = w.widgetLabel,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2A34)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Widgets, contentDescription = null, tint = accent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(w.widgetLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${w.appLabel} · ${w.defaultColSpan}×${w.defaultRowSpan}", color = Color(0xFF9A9AA6), fontSize = 11.sp)
                            }
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddAppPickerSheet(
    title: String,
    apps: List<AppEntry>,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onPickApp: (AppEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    val filtered = remember(apps, search) {
        if (search.isBlank()) apps else apps.filter { it.label.contains(search, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.65f * anim.value).coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 280f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9A9AA6))
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF22222A))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    if (search.isEmpty()) Text("Search apps...", color = Color(0xFF9A9AA6), fontSize = 13.sp)
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.componentName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPickApp(app) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val pickerImage = remember(app.icon) { app.icon.asImageBitmap() }
                            Image(
                                bitmap = pickerImage,
                                contentDescription = app.label,
                                modifier = Modifier.size(38.dp).clip(iconShape)
                            )
                            Text(app.label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.Add, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PageOverviewOverlay(
    prefs: Prefs,
    accent: Color,
    currentPage: Int,
    pageCount: Int,
    defaultPage: Int,
    homeItems: List<HomeItem>,
    onSelectPage: (Int) -> Unit,
    onSetDefaultPage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: (Int) -> Unit,
    onOpenWallpaper: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.84f * anim.value).coerceIn(0f, 1f)))
            .systemBarsPadding()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    val s = 0.88f + 0.12f * anim.value
                    scaleX = s
                    scaleY = s
                }
                .padding(vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pages & Overview", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item { Spacer(Modifier.width(12.dp)) }
                items(pageCount) { p ->
                    val countOnPage = homeItems.count { !it.isDock && it.page == p }
                    val isCurrent = p == currentPage
                    val isDefault = p == defaultPage
                    Surface(
                        color = Color(0xFF17171E),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .width(200.dp)
                            .fillMaxHeight(0.75f)
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) accent else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { onSelectPage(p) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Page ${p + 1}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { onSetDefaultPage(p) }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        Icons.Default.Home,
                                        contentDescription = "Set default page",
                                        tint = if (isDefault) accent else Color(0xFF6E6E7A),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Text("$countOnPage", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Text("item${if (countOnPage == 1) "" else "s"}", color = Color(0xFF9A9AA6), fontSize = 12.sp)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isDefault) "Default" else "Tap to open",
                                    color = if (isDefault) accent else Color(0xFF9A9AA6),
                                    fontSize = 11.sp
                                )
                                if (pageCount > 1) {
                                    IconButton(onClick = { onRemovePage(p) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete page", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (pageCount < 5) {
                    item {
                        Surface(
                            color = Color(0xFF141418),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .width(120.dp)
                                .fillMaxHeight(0.55f)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                                .clickable(onClick = onAddPage)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add page", tint = accent, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.height(6.dp))
                                Text("Add page", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.width(12.dp)) }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmptyMenuTile(Icons.Default.Wallpaper, "Wallpaper", accent, Modifier.weight(1f), onOpenWallpaper)
                EmptyMenuTile(Icons.Default.Widgets, "Widgets", accent, Modifier.weight(1f), onOpenWidgets)
                EmptyMenuTile(Icons.Default.History, "Recents", accent, Modifier.weight(1f), onOpenRecents)
                EmptyMenuTile(Icons.Default.Tune, "Settings", accent, Modifier.weight(1f), onOpenSettings)
            }
        }
    }
}

@Composable
fun RecentAppsSheet(
    recentApps: List<AppEntry>,
    prefs: Prefs,
    accent: Color,
    iconShape: Shape,
    onLaunchApp: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onClearRecents: () -> Unit,
    onDismiss: () -> Unit
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, fluixFloatSpring(prefs)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (0.65f * anim.value).coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF16161B),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = anim.value.coerceIn(0f, 1f)
                    translationY = (1f - anim.value) * 260f
                }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Apps", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (recentApps.isNotEmpty()) {
                        Text(
                            "Clear all",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onClearRecents)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (recentApps.isEmpty()) {
                    Text(
                        "Apps you open from Fluix appear here for fast switching.",
                        color = Color(0xFF9A9AA6),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recentApps, key = { it.componentName }) { app ->
                            Surface(
                                color = Color(0xFF202028),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .width(104.dp)
                                    .clickable { onLaunchApp(app) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val recentImage = remember(app.icon) { app.icon.asImageBitmap() }
                                    Image(
                                        bitmap = recentImage,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(48.dp).clip(iconShape)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Info",
                                        color = accent,
                                        fontSize = 10.sp,
                                        modifier = Modifier.clickable { onAppInfo(app) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SheetSecondaryButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF272730), contentColor = Color.White),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.height(44.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun QuickMenuItem(
    label: String,
    textColor: Color = Color.White,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = textColor,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}
