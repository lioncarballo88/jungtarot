package com.jungtarot.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jungtarot.app.ui.components.ScreenTopBar

private data class LicenseEntry(val name: String, val license: String)

// Mantenida a mano a partir de las dependencias reales de app/build.gradle.kts.
private val DEPENDENCIES = listOf(
    LicenseEntry("Kotlin", "Apache License 2.0"),
    LicenseEntry("AndroidX Core KTX", "Apache License 2.0"),
    LicenseEntry("AndroidX Lifecycle", "Apache License 2.0"),
    LicenseEntry("AndroidX Activity Compose", "Apache License 2.0"),
    LicenseEntry("Jetpack Compose (UI, Material 3)", "Apache License 2.0"),
    LicenseEntry("AndroidX Navigation Compose", "Apache License 2.0"),
    LicenseEntry("AndroidX Credentials", "Apache License 2.0"),
    LicenseEntry("Google Identity (googleid)", "Apache License 2.0"),
    LicenseEntry("AndroidX Security Crypto", "Apache License 2.0"),
    LicenseEntry("OkHttp", "Apache License 2.0"),
    LicenseEntry("JUnit 4", "Eclipse Public License 1.0")
)

@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar("Licencias", onBack) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Este proyecto se distribuye bajo licencia MIT. Las dependencias de " +
                    "código abierto que utiliza son:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            DEPENDENCIES.forEach { entry ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.license,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = "Imágenes de las cartas: Tarot de Marseille de Nicolas Conver (1760), " +
                    "dominio público, vía Wikimedia Commons",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
