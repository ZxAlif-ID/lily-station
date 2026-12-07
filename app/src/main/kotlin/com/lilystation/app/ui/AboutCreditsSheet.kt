package com.lilystation.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lilystation.app.R
import com.lilystation.core.designsystem.component.ExpressiveSettingsGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutCreditsSheet(
    onDismiss: () -> Unit,
    onDumpLogs: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.4.0-alpha.6"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.lily_emblem_badge),
                contentDescription = "Lily Station Emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape),
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Lily Station",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = "v$versionName",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = "Apache-2.0",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            ExpressiveSettingsGroup(
                title = "Design Inspirations",
                icon = Icons.Rounded.AutoAwesome,
                items = listOf(
                    {
                        CreditLine(
                            title = "Liliya2727/AZenith (Apache-2.0)",
                            subtitle = "UI personalization workflow: accent intensity, corner presets, staged Save/Discard confirmation bar, floating nav dock & custom banner concepts.",
                        )
                    },
                    {
                        CreditLine(
                            title = "mornyeapp/Mornye (Conceptual UX Inspiration)",
                            subtitle = "Clean-room Kotlin/Compose audio player UX inspiration: AMOLED pure black mode, swipeable album art & mini bar, audio spec badge, queue sheet & sleep timer.",
                        )
                    },
                    {
                        CreditLine(
                            title = "Material 3 Expressive & ColorOS 17 Motion",
                            subtitle = "Dynamic tonal surfaces, calibrated spring physics, and interruptible gesture choreography.",
                        )
                    },
                ),
            )

            ExpressiveSettingsGroup(
                title = "Open-Source Libraries",
                icon = Icons.Rounded.Code,
                items = listOf(
                    {
                        CreditLine(
                            title = "AndroidX • Jetpack Compose • Media3 ExoPlayer",
                            subtitle = "Licensed under Apache License 2.0",
                        )
                    },
                    {
                        CreditLine(
                            title = "Apache Commons Compress & Zip4j",
                            subtitle = "7z / TAR / AES-256 ZIP engine • Apache License 2.0",
                        )
                    },
                    {
                        CreditLine(
                            title = "zstd-jni (BSD-2-Clause) & XZ for Java (Public Domain)",
                            subtitle = "Native Zstandard & LZMA2 streaming archive codecs",
                        )
                    },
                ),
            )

            ExpressiveSettingsGroup(
                title = "Fan-Art & Non-Affiliation Notice",
                icon = Icons.Rounded.Favorite,
                items = listOf(
                    {
                        Text(
                            text = "Chibi mascot & banner illustrations are original non-commercial fan-art inspired by Lily from Wuthering Waves (Kuro Games). Lily Station is an independent open-source project and is not affiliated with Kuro Games.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start,
                        )
                    },
                ),
            )

            if (onDumpLogs != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onDumpLogs()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Diagnostic Log (/sdcard/Lily/lily-station-latest.txt)")
                }
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ZxAlif-ID/lily-station"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("View Repository & NOTICE.md on GitHub")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CreditLine(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
