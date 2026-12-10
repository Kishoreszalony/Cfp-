package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CfpConstants
import com.example.ui.theme.DeepIndigo

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddCallSheet(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        field: String,
        type: String,
        deadline: String,
        eventDates: String,
        place: String,
        url: String,
        tagsCsv: String,
        note: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var field by remember { mutableStateOf("phil") }
    var type by remember { mutableStateOf("Conference") }
    var deadline by remember { mutableStateOf("") }
    var eventDates by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.action_add_call),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.local_only_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; validationError = null },
                label = { Text("Title *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_call_title_input")
            )

            Text(text = "Field", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("phil" to "Philosophy", "econ" to "Economics", "both" to "Both").forEach { (k, label) ->
                    FilterChip(
                        selected = field == k,
                        onClick = { field = k },
                        label = { Text(label) }
                    )
                }
            }

            Text(text = "Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CfpConstants.CALL_TYPES.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        label = { Text(t) }
                    )
                }
            }

            OutlinedTextField(
                value = deadline,
                onValueChange = { deadline = it; validationError = null },
                label = { Text("Deadline (YYYY-MM-DD, optional)") },
                placeholder = { Text("2027-02-15") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_call_deadline_input")
            )

            OutlinedTextField(
                value = eventDates,
                onValueChange = { eventDates = it },
                label = { Text("Event dates") },
                placeholder = { Text("2027-06-10 - 2027-06-12") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = place,
                onValueChange = { place = it },
                label = { Text("Place") },
                placeholder = { Text("City, Country or Online") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = url,
                onValueChange = { url = it; validationError = null },
                label = { Text("Call URL (must start with https://)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags (comma-separated)") },
                placeholder = { Text("justice, Ambedkar, PPE") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Short note") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        val trimmedDeadline = deadline.trim()
                        val trimmedUrl = url.trim()
                        when {
                            trimmedTitle.isEmpty() ->
                                validationError = "Please enter a title."
                            trimmedDeadline.isNotEmpty() && !Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmedDeadline) ->
                                validationError = "Deadline must use YYYY-MM-DD format."
                            trimmedUrl.isNotEmpty() && !trimmedUrl.startsWith("https://") ->
                                validationError = "URL must start with https://"
                            else -> {
                                onSave(
                                    trimmedTitle,
                                    field,
                                    type,
                                    trimmedDeadline,
                                    eventDates,
                                    place,
                                    trimmedUrl,
                                    tags,
                                    note
                                )
                                onDismiss()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepIndigo,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_local_call_button")
                ) {
                    Text("Save on phone")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
