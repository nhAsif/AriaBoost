package com.ariaboost.app.openwith

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostTheme
import java.util.Locale

data class CompanionAppEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val isCompanion: Boolean,
)

class OpenWithActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val targetUri = intent?.data ?: intent?.getStringExtra(EXTRA_TARGET_URL)?.let(Uri::parse)
        val mimeType = intent?.type ?: intent?.getStringExtra(EXTRA_MIME_TYPE)

        if (targetUri == null) {
            finish()
            return
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = preferenceKey(targetUri, mimeType)
        val savedPkg = prefs.getString(key, null)

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            if (!mimeType.isNullOrBlank()) {
                setDataAndType(targetUri, mimeType)
            } else {
                data = targetUri
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (!savedPkg.isNullOrBlank() && intent?.getBooleanExtra(EXTRA_IGNORE_DEFAULT, false) != true) {
            val direct = Intent(viewIntent).setPackage(savedPkg)
            val launched = runCatching { startActivity(direct) }.isSuccess
            if (launched) {
                finish()
                return
            }
        }

        val candidates = resolveCandidates(viewIntent, targetUri.host.orEmpty())

        setContent {
            AriaBoostTheme(darkTheme = isSystemInDarkTheme(), dynamicColor = true) {
                OpenWithSheet(
                    title = targetUri.host?.takeIf { it.isNotBlank() } ?: targetUri.lastPathSegment ?: "Open with",
                    candidates = candidates,
                    onOpenApp = { entry, always ->
                        if (always) {
                            prefs.edit().putString(key, entry.packageName).apply()
                        }
                        runCatching {
                            startActivity(
                                Intent(viewIntent).setClassName(entry.packageName, entry.className),
                            )
                        }
                        finish()
                    },
                    onSystemSheet = {
                        runCatching {
                            startActivity(Intent.createChooser(viewIntent, "Open with"))
                        }
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    private fun resolveCandidates(viewIntent: Intent, host: String): List<CompanionAppEntry> {
        val companionPackages = loadCompanionPackagesForHost(host)
        val matches: List<ResolveInfo> = runCatching {
            packageManager.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())

        return matches
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .map { info ->
                val pkg = info.activityInfo.packageName
                CompanionAppEntry(
                    packageName = pkg,
                    className = info.activityInfo.name,
                    label = info.loadLabel(packageManager).toString(),
                    isCompanion = companionPackages.contains(pkg),
                )
            }
            .sortedWith(
                compareByDescending<CompanionAppEntry> { it.isCompanion }
                    .thenBy { companionPackages.indexOf(it.packageName).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
                    .thenBy { it.label.lowercase(Locale.US) },
            )
    }

    private fun loadCompanionPackagesForHost(rawHost: String): List<String> {
        val host = rawHost.lowercase(Locale.US).trim()
        if (host.isEmpty()) return emptyList()
        val lines = runCatching {
            assets.open("domain_app_mapping.txt").bufferedReader().use { it.readLines() }
        }.getOrDefault(emptyList())

        val result = mutableListOf<String>()
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val sep = line.indexOf(' ')
            if (sep <= 0) return@forEach
            val pattern = line.substring(0, sep).trim().lowercase(Locale.US)
            val pkgs = line.substring(sep + 1).split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val matched = when {
                pattern.startsWith("*.") -> {
                    val suffix = pattern.removePrefix("*.")
                    host == suffix || host.endsWith(".$suffix")
                }
                else -> host == pattern || host.contains(pattern)
            }
            if (matched) result.addAll(pkgs)
        }
        return result.distinct()
    }

    private fun preferenceKey(uri: Uri, mimeType: String?): String {
        val host = uri.host.orEmpty().lowercase(Locale.US)
        val mime = mimeType.orEmpty().lowercase(Locale.US)
        return "default_${host}_$mime"
    }

    companion object {
        const val EXTRA_TARGET_URL = "extra_target_url"
        const val EXTRA_MIME_TYPE = "extra_mime_type"
        const val EXTRA_IGNORE_DEFAULT = "extra_ignore_default"
        private const val PREFS_NAME = "ariaboost_open_with_defaults"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenWithSheet(
    title: String,
    candidates: List<CompanionAppEntry>,
    onOpenApp: (CompanionAppEntry, Boolean) -> Unit,
    onSystemSheet: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by remember { mutableStateOf(candidates.firstOrNull()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Open with",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            if (candidates.isEmpty()) {
                Text(
                    text = "No compatible apps found on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(candidates, key = { "${it.packageName}/${it.className}" }) { item ->
                        val isSelected = selected == item
                        ListItem(
                            headlineContent = { Text(item.label) },
                            supportingContent = {
                                Text(if (item.isCompanion) "Companion app · ${item.packageName}" else item.packageName)
                            },
                            modifier = Modifier.clickable {
                                if (isSelected) {
                                    onOpenApp(item, false)
                                } else {
                                    selected = item
                                }
                            },
                            tonalElevation = if (isSelected) 3.dp else 0.dp,
                        )
                        HorizontalDivider()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSystemSheet) {
                    Text("System sheet")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = selected != null,
                        onClick = { selected?.let { onOpenApp(it, false) } },
                    ) {
                        Text("Just once")
                    }
                    TextButton(
                        enabled = selected != null,
                        onClick = { selected?.let { onOpenApp(it, true) } },
                    ) {
                        Text("Always")
                    }
                }
            }
        }
    }
}
