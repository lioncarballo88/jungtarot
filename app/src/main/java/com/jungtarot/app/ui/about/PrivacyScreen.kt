package com.jungtarot.app.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jungtarot.app.ui.components.ScreenTopBar

private val PARAGRAPHS = listOf(
    "Este aviso explica qué datos recoge el Tarot de Individuación y para qué se usan.",
    "Qué datos recogemos: tu cuenta de Google (nombre y correo electrónico), las lecturas " +
        "que generas y los textos que escribes en la app (bitácora y feedback).",
    "Para qué: únicamente para prestarte el servicio. No vendemos ni cedemos tus datos a " +
        "terceros con fines publicitarios.",
    "Dónde viven: en Supabase, nuestro backend, y en el caso de la sesión, cifrada en tu " +
        "dispositivo. Las lecturas las genera DeepSeek a partir de las cartas de la tirada; " +
        "el prompt no incluye datos personales.",
    "Tus derechos: puedes borrar el contenido de tus lecturas y tus notas desde la app, y " +
        "eliminar tu cuenta por completo desde «Acerca de».",
    "Contacto para temas de privacidad: lioncarballo@gmail.com"
)

@Composable
fun PrivacyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    // TODO: enlazar la URL pública del aviso (https://bpmkt.netlify.app/privacidad) como versión extendida.
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar("Privacidad", onBack) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PARAGRAPHS.forEach { paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
