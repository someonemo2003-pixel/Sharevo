package com.sharevo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.ui.theme.SharevoTheme

@Composable
fun HomeScreen(onSend: () -> Unit, onReceive: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.home_tagline),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(48.dp))
            Button(
                onClick = onSend,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text(stringResource(R.string.action_send), style = MaterialTheme.typography.titleLarge) }
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onReceive,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text(stringResource(R.string.action_receive), style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Preview(showBackground = true, locale = "ar")
@Composable
private fun HomePreview() {
    SharevoTheme(dynamicColor = false) { HomeScreen(onSend = {}, onReceive = {}) }
}
