package com.jennike.searchthis

import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun BottomSheetSearch(
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        TextField(
            value = "",
            onValueChange = { /*TODO: Handle search input*/ },
            label = { Text("Suchen...") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        // TODO: Hier kommen die Suchergebnisse hin (RecyclerView-Äquivalent in Compose ist LazyColumn)
        Text("Suchergebnisse werden hier angezeigt")
    }
}