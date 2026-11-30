package com.lilystation.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lilystation.app.R
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.core.designsystem.component.ExpressiveSettingsGroup
import com.lilystation.core.designsystem.component.ThemeAppliedOverlay
import com.lilystation.core.designsystem.component.ThemeBarPhase
import com.lilystation.core.designsystem.component.ThemeChangeBar
import com.lilystation.core.designsystem.theme.AccentIntensity
import com.lilystation.core.designsystem.theme.ColorPreset
import com.lilystation.core.designsystem.theme.CornerStyle
import com.lilystation.core.designsystem.theme.LilyPersonalization
import com.lilystation.core.designsystem.theme.NavLabelMode
import com.lilystation.core.designsystem.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    committed: LilyPersonalization,
    current: LilyPersonalization,
    onPreviewChange: (LilyPersonalization?) -> Unit,
    onCommit: (LilyPersonalization) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var barPhase by remember { mutableStateOf(ThemeBarPhase.IDLE) }
    val hasPendingChanges = current != committed

    val updateDraft: (LilyPersonalization) -> Unit = { updated ->
        if (barPhase == ThemeBarPhase.IDLE) {
            onPreviewChange(updated)
        }
    }

    val handleDismiss: () -> Unit = {
        onPreviewChange(null)
        onDismiss()
    }

    BackHandler(onBack = handleDismiss)

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    saveCustomHomeBanner(context, uri)
                }
                if (savedPath != null) {
                    updateDraft(current.copy(showHomeBanner = true, customBannerPath = savedPath))
                } else {
                    Toast.makeText(context, "Unable to decode selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var customBannerBitmap by remember(current.customBannerPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(current.customBannerPath) {
        val path = current.customBannerPath
        customBannerBitmap = if (path != null) {
            ThumbnailCache.loadSampledImage(File(path), maxPx = 1280)
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(11f)
            .pointerInput(Unit) {},
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = handleDismiss) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "Appearance & Theme",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Live preview • save to apply",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { updateDraft(LilyPersonalization()) },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset defaults",
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                },
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = if (hasPendingChanges) 104.dp else 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // Home Banner Preview & Picker
                    item {
                        ExpressiveSettingsGroup(
                            title = "Home Hero Banner",
                            icon = Icons.Rounded.Image,
                            items = listOf(
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(132.dp)
                                                .clip(MaterialTheme.shapes.large),
                                        ) {
                                            if (customBannerBitmap != null) {
                                                Image(
                                                    bitmap = customBannerBitmap!!,
                                                    contentDescription = "Custom banner preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(R.drawable.lily_home_banner_default),
                                                    contentDescription = "Default Lily Station banner",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                Color.Transparent,
                                                                Color.Black.copy(alpha = 0.56f),
                                                            ),
                                                        ),
                                                    ),
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.58f),
                                                contentColor = Color.White,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp),
                                            ) {
                                                Text(
                                                    text = if (current.showHomeBanner) {
                                                        if (current.customBannerPath != null) "Custom Banner" else "Lily Station Mascot"
                                                    } else {
                                                        "Hidden on Home"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Show Home Banner",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "Display mascot or custom art above storage card",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = current.showHomeBanner,
                                                onCheckedChange = {
                                                    updateDraft(current.copy(showHomeBanner = it))
                                                },
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = { bannerPicker.launch("image/*") },
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Image,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Pick Image", maxLines = 1)
                                            }
                                            if (current.customBannerPath != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        updateDraft(current.copy(customBannerPath = null))
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Default", maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                },
                            ),
                        )
                    }

                    // Theme & Colors
                    item {
                        ExpressiveSettingsGroup(
                            title = "Theme & Colors",
                            icon = Icons.Rounded.Palette,
                            items = listOf(
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Theme Brightness",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ThemeMode.entries.forEach { mode ->
                                                val icon = when (mode) {
                                                    ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                                }
                                                FilterChip(
                                                    selected = current.themeMode == mode,
                                                    onClick = { updateDraft(current.copy(themeMode = mode)) },
                                                    leadingIcon = {
                                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    },
                                                    label = { Text(mode.label, maxLines = 1) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "AMOLED Pure Black",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "Pure #000000 surfaces in Dark Mode",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = current.amoledBlack,
                                                onCheckedChange = {
                                                    updateDraft(current.copy(amoledBlack = it))
                                                },
                                            )
                                        }
                                    }
                                },
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Color Palette",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = current.colorPreset.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            ColorPreset.entries.forEach { preset ->
                                                val selected = current.colorPreset == preset
                                                val swatch = if (preset == ColorPreset.DYNAMIC) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    Color(preset.swatchHex)
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(MaterialTheme.shapes.medium)
                                                        .clickable {
                                                            updateDraft(current.copy(colorPreset = preset))
                                                        }
                                                        .padding(4.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .background(swatch)
                                                            .then(
                                                                if (selected) {
                                                                    Modifier.border(
                                                                        BorderStroke(
                                                                            3.dp,
                                                                            MaterialTheme.colorScheme.onSurface,
                                                                        ),
                                                                        CircleShape,
                                                                    )
                                                                } else {
                                                                    Modifier.border(
                                                                        BorderStroke(
                                                                            1.dp,
                                                                            MaterialTheme.colorScheme.outlineVariant,
                                                                        ),
                                                                        CircleShape,
                                                                    )
                                                                },
                                                            ),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = preset.label,
                                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.size(20.dp),
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = preset.label.substringBefore(' '),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (selected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Accent Intensity",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = current.accentIntensity.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AccentIntensity.entries.forEach { level ->
                                                FilterChip(
                                                    selected = current.accentIntensity == level,
                                                    onClick = {
                                                        updateDraft(current.copy(accentIntensity = level))
                                                    },
                                                    label = { Text(level.label, maxLines = 1) },
                                                )
                                            }
                                        }
                                    }
                                },
                            ),
                        )
                    }

                    // Shape, Navigation & Motion
                    item {
                        ExpressiveSettingsGroup(
                            title = "Shape, Navigation & Motion",
                            icon = Icons.Rounded.Tune,
                            items = listOf(
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Card Corner Style",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = "${current.cornerStyle.baseRadiusDp.toInt()} dp",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CornerStyle.entries.forEach { corner ->
                                                FilterChip(
                                                    selected = current.cornerStyle == corner,
                                                    onClick = {
                                                        updateDraft(current.copy(cornerStyle = corner))
                                                    },
                                                    label = { Text(corner.label, maxLines = 1) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                },
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Floating Nav Dock Scale",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = "${(current.navScale * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Slider(
                                            value = current.navScale,
                                            onValueChange = {
                                                updateDraft(current.copy(navScale = it.coerceIn(0.78f, 1.05f)))
                                            },
                                            valueRange = 0.78f..1.05f,
                                        )
                                        Text(
                                            text = "Navigation Labels",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            NavLabelMode.entries.forEach { labelMode ->
                                                FilterChip(
                                                    selected = current.navLabelMode == labelMode,
                                                    onClick = {
                                                        updateDraft(current.copy(navLabelMode = labelMode))
                                                    },
                                                    label = { Text(labelMode.label, maxLines = 1) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                },
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Transition Speed",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.2fx", current.motionScale),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Slider(
                                            value = current.motionScale,
                                            onValueChange = {
                                                updateDraft(current.copy(motionScale = it.coerceIn(0.5f, 1.5f)))
                                            },
                                            valueRange = 0.5f..1.5f,
                                            steps = 3,
                                        )
                                    }
                                },
                            ),
                        )
                    }
                }
            }

            ThemeChangeBar(
                visible = hasPendingChanges || barPhase != ThemeBarPhase.IDLE,
                phase = barPhase,
                onDiscard = { onPreviewChange(null) },
                onSave = {
                    scope.launch {
                        barPhase = ThemeBarPhase.APPLYING
                        delay(260L)
                        onCommit(current)
                        barPhase = ThemeBarPhase.APPLIED
                        delay(650L)
                        barPhase = ThemeBarPhase.IDLE
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )

            ThemeAppliedOverlay(phase = barPhase)
        }
    }
}

private fun saveCustomHomeBanner(context: android.content.Context, uri: Uri): String? = runCatching {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sample = 1
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    while (longest / (sample * 2) >= 1440) sample *= 2

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        ?: return@runCatching null

    context.filesDir.listFiles { f -> f.name.startsWith("custom_home_banner_") }?.forEach {
        it.delete()
    }
    val outFile = File(context.filesDir, "custom_home_banner_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
    }
    bmp.recycle()
    outFile.absolutePath
}.getOrNull()
