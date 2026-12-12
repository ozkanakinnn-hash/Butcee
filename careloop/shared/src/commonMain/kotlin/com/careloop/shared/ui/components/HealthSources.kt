package com.careloop.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.careloop.shared.i18n.LocalStrings
import com.careloop.shared.platform.PlatformActions

/** Varsayılan ölçüm sınırlarının kaynakları (App Review 1.4.1: sağlık bilgisine bağlantılı kaynak). */
object HealthSources {
    val items = listOf(
        "WHO: Hypertension (140/90 mmHg)" to "https://www.who.int/news-room/fact-sheets/detail/hypertension",
        "American Diabetes Association: Blood sugar targets (< 180 mg/dL)" to "https://diabetes.org/living-with-diabetes/treatment-care/checking-your-blood-sugar",
        "NHS: Pulse oximeters (SpO2)" to "https://www.nhs.uk/conditions/pulse-oximeter/",
        "NHS: High temperature (fever) in adults" to "https://www.nhs.uk/symptoms/fever-in-adults/"
    )
}

@Composable
fun HealthSourcesLinks(modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(strings.get("threshold_sources_title"), style = MaterialTheme.typography.titleSmall)
        Text(strings.get("threshold_sources_note"), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        HealthSources.items.forEachIndexed { i, (label, url) ->
            TextButton(onClick = { PlatformActions.openUrl(url) }, modifier = Modifier.testTag("health_source_$i")) {
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.Underline)
            }
        }
    }
}
