package com.ariaboost.app.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    folderLabel: String,
    onPickFolder: () -> Unit,
    onContinue: () -> Unit,
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(AriaBoostSpacing.Xl),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Lg)) {
                Spacer(Modifier.height(AriaBoostSpacing.Xl))
                Icon(
                    painterResource(DesignR.drawable.ic_download),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    "AriaBoost",
                    style = MaterialTheme.typography.displaySmallEmphasized,
                )
                Text(
                    "Runs aria2 1.37.0 in a local child process for HTTP, HTTPS, FTP, SFTP, BitTorrent, magnet, and Metalink downloads.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(AriaBoostSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    ) {
                        Text("Download folder", style = MaterialTheme.typography.titleSmallEmphasized)
                        Text(
                            folderLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onPickFolder) {
                            Text("Choose another folder")
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(AriaBoostSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                    ) {
                        Text("Background reliability", style = MaterialTheme.typography.titleSmallEmphasized)
                        Text(
                            "Some phones pause apps aggressively when the screen is off. If transfers stop in the background, allow unrestricted battery use for AriaBoost in Android settings. Notifications are requested when you start your first download.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Button(
                onClick = onContinue,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MediumContainerHeight),
            ) {
                Text("Continue to downloads")
            }
        }
    }
}
