package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import com.example.update.ApkUpdateManager

@Composable
fun UpdateStudioScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val identity by viewModel.appIdentity.collectAsStateWithLifecycle()
    val env by viewModel.buildEnv.collectAsStateWithLifecycle()
    val pending by viewModel.pendingApkVerification.collectAsStateWithLifecycle()
    val history by viewModel.buildHistory.collectAsStateWithLifecycle()

    val pickApk = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (name, _) = FileFormatEngine.resolveDisplayNameAndSize(context, uri)
            viewModel.verifyCandidateApk(uri, name)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Installed App Identity Card
        item {
            GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Installed App Identity", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text("applicationId: ${identity.applicationId}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = MaterialTheme.colorScheme.primary)
                Text("Version: ${identity.versionName} (code ${identity.versionCode}) • SDK ${identity.minSdk}→${identity.targetSdk}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("APK Size: ${FileFormatEngine.formatBytes(identity.apkSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Signing SHA-256 (public digest):\n${identity.signingSha256.ifBlank { "Unavailable" }}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = SonicEmerald,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Honest Device Build Environment Check
        item {
            GlassCard(borderColor = if (env.canCompileLocally) SonicEmerald.copy(alpha = 0.4f) else SonicAmber.copy(alpha = 0.45f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Local Build Environment", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        if (env.canCompileLocally) "LOCAL READY" else "PC/CI REQUIRED",
                        if (env.canCompileLocally) SonicEmerald else SonicAmber
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("RAM: ${env.availableRamMb} MB free / ${env.totalRamMb} MB total • Storage: ${env.freeStorageMb} MB free", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = TextSecondary)
                Text("javac: ${if (env.hasLocalJavac) "YES" else "NO"} • gradle: ${if (env.hasLocalGradle) "YES" else "NO"}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Text(env.honestExplanation, style = MaterialTheme.typography.bodySmall, color = SonicAmber)
            }
        }

        // Actions: Pre-flight Backup & Verify Update APK
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SonicActionButton(
                    text = "Backup & Check",
                    icon = Icons.Rounded.Backup,
                    onClick = { viewModel.runWorkspacePreFlightAndBackup() },
                    outlined = true,
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Verify APK",
                    icon = Icons.Rounded.SystemUpdateAlt,
                    onClick = { pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Verification Result Card
        pending?.let { v ->
            item {
                GlassCard(borderColor = if (v.safeToInstallInPlace) SonicEmerald else SonicCrimson) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (v.safeToInstallInPlace) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (v.safeToInstallInPlace) SonicEmerald else SonicCrimson
                        )
                        Text(v.fileName, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Package: ${v.packageName} (${if (v.packageMatches) "MATCH" else "MISMATCH"})", style = MaterialTheme.typography.bodySmall, color = if (v.packageMatches) SonicEmerald else SonicCrimson)
                    Text("Signature SHA-256: ${if (v.signatureMatches) "COMPATIBLE" else "MISMATCH"}", style = MaterialTheme.typography.bodySmall, color = if (v.signatureMatches) SonicEmerald else SonicCrimson)
                    Text("Version: ${v.versionName} (code ${v.versionCode})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text(v.message, style = MaterialTheme.typography.bodySmall, color = if (v.safeToInstallInPlace) SonicEmerald else SonicCrimson)
                    Spacer(Modifier.height(10.dp))
                    if (v.safeToInstallInPlace) {
                        SonicActionButton(
                            text = "Launch System Installer (In-Place)",
                            icon = Icons.Rounded.SystemUpdateAlt,
                            onClick = {
                                if (!ApkUpdateManager.canRequestPackageInstalls(context)) {
                                    ApkUpdateManager.openInstallUnknownAppsSettings(context)
                                    viewModel.notifyMessage("Enable 'Install unknown apps' permission, then tap again.")
                                } else {
                                    ApkUpdateManager.launchSystemInstaller(context, v.localApkFile)
                                }
                            },
                            color = SonicEmerald,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            InfoBanner(
                text = "Never uninstalls your existing app or exposes signing keys. Updates require matching applicationId & signing certificate SHA-256 so Room profiles and workspace files stay intact.",
                icon = Icons.Rounded.Security,
                accent = MaterialTheme.colorScheme.primary
            )
        }

        item {
            SectionHeader("Validation & Verification History (${history.size})")
        }
        items(history.take(15), key = { it.id }) { h ->
            GlassCard(padding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(h.buildType, style = MaterialTheme.typography.titleMedium)
                    StatusPill(h.status, if (h.status == "VALIDATED" || h.status == "COMPATIBLE") SonicEmerald else SonicAmber)
                }
                Text("${h.versionName} (${h.versionCode}) • ${FileFormatEngine.formatDate(h.timestamp)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text(h.logSummary, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = TextSecondary)
            }
        }
    }
}
