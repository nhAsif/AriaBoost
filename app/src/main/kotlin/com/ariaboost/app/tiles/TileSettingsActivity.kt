package com.ariaboost.app.tiles

import android.content.ComponentName
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ariaboost.app.AriaBoostApp
import com.ariaboost.app.common.ui.AriaBoostTheme
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.settings.Phase12Settings
import com.ariaboost.app.component.settings.QuickSettingsTileAction
import com.ariaboost.app.component.settings.ThemeMode
import kotlinx.coroutines.launch

class TileSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AriaBoostApp

        setContent {
            val settings by app.container.settingsStore.settingsFlow.collectAsState(
                initial = app.repository.settings.value,
            )
            val scope = rememberCoroutineScope()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AriaBoostTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                TileSettingsScreen(
                    phase12 = settings.phase12,
                    onBack = { finish() },
                    onAssign = { slot, action ->
                        scope.launch {
                            app.container.settingsStore.update { current ->
                                val nextP12 = when (slot) {
                                    TileSlot.PRIMARY -> current.phase12.copy(qsTilePrimaryAction = action)
                                    TileSlot.SECONDARY -> current.phase12.copy(qsTileSecondaryAction = action)
                                    TileSlot.TERTIARY -> current.phase12.copy(qsTileTertiaryAction = action)
                                    TileSlot.QUATERNARY -> current.phase12.copy(qsTileQuaternaryAction = action)
                                }
                                current.copy(phase12 = nextP12)
                            }
                            requestTileRefresh(slot)
                        }
                    },
                )
            }
        }
    }

    private fun requestTileRefresh(slot: TileSlot) {
        val serviceClass = when (slot) {
            TileSlot.PRIMARY -> PrimaryTileService::class.java
            TileSlot.SECONDARY -> SecondaryTileService::class.java
            TileSlot.TERTIARY -> TertiaryTileService::class.java
            TileSlot.QUATERNARY -> QuaternaryTileService::class.java
        }
        runCatching {
            TileService.requestListeningState(this, ComponentName(this, serviceClass))
        }
    }
}

enum class TileSlot(val title: String) {
    PRIMARY("Primary Tile (Tile 1)"),
    SECONDARY("Secondary Tile (Tile 2)"),
    TERTIARY("Tertiary Tile (Tile 3)"),
    QUATERNARY("Quaternary Tile (Tile 4)"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TileSettingsScreen(
    phase12: Phase12Settings,
    onBack: () -> Unit,
    onAssign: (TileSlot, QuickSettingsTileAction) -> Unit,
) {
    var editingSlot by remember { mutableStateOf<TileSlot?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quick Settings Tiles") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Assign an action to each of the four AriaBoost Quick Settings tiles. Long-press any tile in the notification shade to jump back here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            HorizontalDivider()
            TileSlot.entries.forEach { slot ->
                val current = when (slot) {
                    TileSlot.PRIMARY -> phase12.qsTilePrimaryAction
                    TileSlot.SECONDARY -> phase12.qsTileSecondaryAction
                    TileSlot.TERTIARY -> phase12.qsTileTertiaryAction
                    TileSlot.QUATERNARY -> phase12.qsTileQuaternaryAction
                }
                ListItem(
                    headlineContent = { Text(slot.title) },
                    supportingContent = { Text(current.label) },
                    modifier = Modifier.clickable { editingSlot = slot },
                )
                HorizontalDivider()
            }
        }
    }

    editingSlot?.let { slot ->
        val current = when (slot) {
            TileSlot.PRIMARY -> phase12.qsTilePrimaryAction
            TileSlot.SECONDARY -> phase12.qsTileSecondaryAction
            TileSlot.TERTIARY -> phase12.qsTileTertiaryAction
            TileSlot.QUATERNARY -> phase12.qsTileQuaternaryAction
        }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text(slot.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    QuickSettingsTileAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssign(slot, action)
                                    editingSlot = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = action == current,
                                onClick = {
                                    onAssign(slot, action)
                                    editingSlot = null
                                },
                            )
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Close") }
            },
        )
    }
}
