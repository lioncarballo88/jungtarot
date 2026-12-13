package com.jungtarot.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

/** Loads the Conver scan shipped in assets/cards, or null when the asset is missing. */
@Composable
fun rememberCardArtwork(cardId: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(cardId) {
        runCatching {
            context.assets.open("cards/$cardId.webp").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
}
