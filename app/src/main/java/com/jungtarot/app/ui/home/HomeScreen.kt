package com.jungtarot.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jungtarot.app.data.SpreadType
import com.jungtarot.app.data.TarotCard
import com.jungtarot.app.ui.components.PrimaryButton

private const val COLUMNS = 3

@Composable
fun HomeScreen(
    state: HomeUiState,
    onSpreadSelected: (SpreadType) -> Unit,
    onCardSelected: (String) -> Unit,
    onCardRemoved: (String) -> Unit,
    onRandomSelection: () -> Unit,
    onShuffleDeck: () -> Unit,
    onResetDeck: () -> Unit,
    onRunReading: () -> Unit,
    onOpenMore: () -> Unit,
    onSignOut: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val deckDialog = remember { mutableStateOf(false) }
    if (deckDialog.value) {
        DeckPickerDialog(
            deck = state.deckOrder,
            selectedIds = state.selectedCards.map { it.id }.toSet(),
            onSelect = { onCardSelected(it) },
            onShuffle = onShuffleDeck,
            onReset = onResetDeck,
            onDismiss = { deckDialog.value = false }
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(tonalElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Tarot de Individuación", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Vía Jodorowsky · Jung", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onOpenMore) {
                            Text("Más", color = MaterialTheme.colorScheme.primary)
                        }
                        TextButton(onClick = onSignOut) {
                            Text("Salir", color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Meditative text
            Text(
                text = "Detente.\nRespira.\nConcentra tu mente en aquello que te inquieta.",
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            // Spread selector
            SpreadSelector(selected = state.spreadType, onSelect = onSpreadSelected)

            // Card slots
            CardSlots(
                selected = state.selectedCards,
                total = state.spreadType.cardCount,
                onCardRemoved = onCardRemoved
            )

            // Random + manual buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onRandomSelection,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  Al azar", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { deckDialog.value = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Elegir cartas", style = MaterialTheme.typography.bodyMedium)
                }
            }

            PrimaryButton(text = "Consultar el oráculo", enabled = state.canRunReading, onClick = onRunReading)

            Text(
                text = "por Black Pixel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun SpreadSelector(selected: SpreadType, onSelect: (SpreadType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Elige tu tirada", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        SpreadType.entries.forEach { spread ->
            val isSelected = spread == selected
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(spread) },
                shape = MaterialTheme.shapes.medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                tonalElevation = if (isSelected) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = spread.displayName(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = spread.description(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Composable
private fun CardSlots(
    selected: List<TarotCard>,
    total: Int,
    onCardRemoved: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "${selected.size} / $total cartas seleccionadas",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline
        )
        repeat(total) { index ->
            val card = selected.getOrNull(index)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (card != null) "✦  Carta ${index + 1}" else "·  Carta ${index + 1}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (card != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                    if (card != null) {
                        IconButton(onClick = { onCardRemoved(card.id) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Quitar", tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckPickerDialog(
    deck: List<TarotCard>,
    selectedIds: Set<String>,
    onSelect: (String) -> Unit,
    onShuffle: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Elige tus cartas", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Las cartas están boca abajo y barajadas. Elige sin saber cuál es.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    deck.chunked(COLUMNS).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { card ->
                                FaceDownCard(
                                    isSelected = card.id in selectedIds,
                                    onClick = { onSelect(card.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(COLUMNS - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onShuffle) {
                Text("Barajar", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) {
                Text("Reiniciar", color = MaterialTheme.colorScheme.outline)
            }
        }
    )
}

@Composable
private fun FaceDownCard(isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .height(84.dp)
            .clickable(enabled = !isSelected, onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
        tonalElevation = if (isSelected) 0.dp else 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (isSelected) "✓" else "✦",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}
