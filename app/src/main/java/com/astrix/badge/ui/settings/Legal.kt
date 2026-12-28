package com.astrix.badge.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.astrix.badge.ui.components.SettingsCard

// If you edit these texts, change the date and update the web copies too
private const val LAST_UPDATED = "28 December 2026"

private val privacyPolicy = listOf(
    "Summary" to
        "Badge is a budgeting app made by Astrix. It has no ads and no analytics, and Astrix runs no server that receives your data. Your budget data stays on your device unless you choose to back it up or export it.",
    "What is stored on your device" to
        "The expenses, budgets, categories, accounts, quick buttons, recurring items and settings you enter. If you sign in with Google, Badge also keeps your name and email address to show which account is linked.",
    "Google sign-in and Google Drive" to
        "These are optional. Sign-in gives Badge your name and email address. Backups are saved in a private app folder in your own Google Drive, including automatic backups if you turn them on. Export to Google Sheets creates files in your own Drive. Badge cannot see your other Drive files. Astrix never receives any of this data.",
    "Google user data" to
        "Badge's use of information received from Google APIs follows the Google API Services User Data Policy, including the Limited Use requirements. It is used only for sign-in, backup, restore and export. It is never sold, used for ads or shared by Badge.",
    "Android backup" to
        "If backup is turned on in your phone's settings, Android may copy Badge's data to your Google account. You control this in your phone's settings.",
    "Update checks" to
        "To find new versions, Badge contacts GitHub, which receives ordinary connection details such as your IP address. You can turn off automatic checks in Settings.",
    "Permissions" to
        "Internet: sign-in, backup and updates. Notifications: budget alerts and reminders. Install packages: installing an update that you choose to install.",
    "Services from other companies" to
        "Google and GitHub handle the data they receive under their own privacy policies.",
    "Keeping and deleting data" to
        "Data on your device stays until you delete it, clear the app data or uninstall Badge. To delete Drive backups, open Google Drive on the web, go to Settings, then Manage apps, and delete the hidden app data for Badge. Delete exported files from Drive or your device yourself. You can remove Badge's access at myaccount.google.com/permissions.",
    "Children" to
        "Badge is not directed at children under 13.",
    "Changes and contact" to
        "Changes to this policy will appear here with a new date. Questions or requests: https://github.com/astrixjeiko/Badge/issues (this page is public, so leave out personal details).",
)

private val termsOfUse = listOf(
    "Using Badge" to
        "By using Badge, you agree to these terms. Badge is a personal tool for tracking spending and budgets.",
    "Not financial advice" to
        "Totals, charts and alerts are based only on what you enter. They are not financial, tax or legal advice.",
    "Your data" to
        "You are responsible for checking your entries and keeping your own backups.",
    "No warranty" to
        "Badge is provided as is and as available, without any promise that it is free of errors or that data will never be lost.",
    "Liability" to
        "As far as the law allows, Astrix is not liable for losses that result from using Badge. Rights that the law gives you and that cannot be waived still apply.",
    "Changes and contact" to
        "These terms may be updated, and the new date will be shown here. Questions: https://github.com/astrixjeiko/Badge/issues",
)

private val licenses = listOf(
    "Apache License 2.0" to
        "Badge uses these open-source libraries under the Apache License 2.0: AndroidX (Core, Activity, Lifecycle, Room, Paging, WorkManager, Glance, Credentials, Emoji2, Profile Installer, Splash Screen), Jetpack Compose and Material icons, and Kotlin with kotlinx.coroutines.\n\nFull licence: https://www.apache.org/licenses/LICENSE-2.0",
    "Google libraries" to
        "Google sign-in uses Google Play services and the Google Identity library, under their own terms: https://developer.android.com/studio/terms",
)

private class LegalPage(val title: String, val sections: List<Pair<String, String>>)

@Composable
fun LegalSection() {
    var open by remember { mutableStateOf<LegalPage?>(null) }
    val pages = remember {
        listOf(
            LegalPage("Privacy Policy", privacyPolicy),
            LegalPage("Terms of Use", termsOfUse),
            LegalPage("Open-source licences", licenses)
        )
    }

    SettingsCard {
        pages.forEach { page ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { open = page }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(page.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    open?.let { LegalDialog(it) { open = null } }
}

@Composable
private fun LegalDialog(page: LegalPage, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 8.dp)
        ) {
            Text(page.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Last updated " + LAST_UPDATED,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectionContainer(Modifier.weight(1f, fill = false)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    page.sections.forEach { (heading, body) ->
                        Text(
                            heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                        )
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Close") }
        }
    }
}
