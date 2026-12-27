package com.rakibtech.xrbrowser.ui.screens

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

data class FakeIdentity(
    val firstName: String,
    val lastName: String,
    val gender: String,
    val dateOfBirth: String,
    val password: String,
) {
    fun toFileEntry(savedAt: Date = Date()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(savedAt)
        return buildString {
            append("---- ").append(stamp).append(" ----\n")
            append("First name: ").append(firstName).append('\n')
            append("Last name: ").append(lastName).append('\n')
            append("Gender: ").append(gender).append('\n')
            append("Date of birth: ").append(dateOfBirth).append('\n')
            append("Password: ").append(password).append("\n\n")
        }
    }
}

object FakeIdentityGenerator {
    const val MIN_PASSWORD_LENGTH = 6
    const val MAX_PASSWORD_LENGTH = 8
    const val MIN_AGE = 18
    const val MAX_AGE = 40

    private val maleNames = listOf(
        "James", "Daniel", "Michael", "David", "Ryan", "Kevin", "Brian", "Jason", "Adam", "Ethan",
        "Noah", "Liam", "Lucas", "Nathan", "Aaron", "Justin", "Eric", "Tyler", "Mark", "Paul",
        "Steven", "Andrew", "Peter", "Oliver", "Henry", "Leo", "Owen", "Caleb", "Isaac", "Julian",
    )
    private val femaleNames = listOf(
        "Emma", "Olivia", "Sophia", "Mia", "Emily", "Sarah", "Laura", "Anna", "Grace", "Chloe",
        "Ella", "Lily", "Hannah", "Julia", "Nora", "Zoe", "Alice", "Clara", "Ruby", "Ivy",
        "Megan", "Rachel", "Amy", "Lucy", "Eva", "Leah", "Maya", "Nina", "Sara", "Jessica",
    )
    private val lastNames = listOf(
        "Smith", "Johnson", "Brown", "Taylor", "Anderson", "Thomas", "Jackson", "White", "Harris",
        "Martin", "Thompson", "Walker", "Young", "Allen", "King", "Wright", "Scott", "Green",
        "Baker", "Adams", "Nelson", "Hill", "Campbell", "Mitchell", "Roberts", "Carter", "Phillips",
        "Evans", "Turner", "Parker", "Collins", "Edwards", "Stewart", "Morris", "Murphy", "Cook",
        "Rogers", "Morgan", "Cooper", "Reed",
    )
    private const val LETTERS = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"

    fun generate(random: Random = Random.Default, today: Calendar = Calendar.getInstance()): FakeIdentity {
        val isMale = random.nextBoolean()
        val first = (if (isMale) maleNames else femaleNames).random(random)
        val last = lastNames.random(random)
        return FakeIdentity(
            firstName = first,
            lastName = last,
            gender = if (isMale) "Male" else "Female",
            dateOfBirth = randomDateOfBirth(random, today),
            password = randomPassword(random),
        )
    }

    /** A real calendar date for someone aged MIN_AGE..MAX_AGE, formatted dd/MM/yyyy. */
    fun randomDateOfBirth(random: Random, today: Calendar): String {
        val birth = today.clone() as Calendar
        birth.add(Calendar.YEAR, -random.nextInt(MIN_AGE, MAX_AGE + 1))
        // Move back up to a year, so the person has already had this year's birthday.
        birth.add(Calendar.DAY_OF_YEAR, -random.nextInt(1, 365))
        return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(birth.time)
    }

    /** 6 to 8 characters, always with at least one letter and one digit. */
    fun randomPassword(random: Random): String {
        val length = random.nextInt(MIN_PASSWORD_LENGTH, MAX_PASSWORD_LENGTH + 1)
        val chars = MutableList(length) { (LETTERS + DIGITS).random(random) }
        chars[0] = LETTERS.random(random)
        chars[length - 1] = DIGITS.random(random)
        return chars.joinToString("")
    }
}

/** Appends entries to Documents/XR_browser/profile.txt on shared storage, creating it if missing. */
object ProfileTextStore {
    const val FOLDER_NAME = "XR_browser"
    const val FILE_NAME = "profile.txt"
    const val DISPLAY_PATH = "Documents/$FOLDER_NAME/$FILE_NAME"

    fun needsLegacyPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

    suspend fun append(context: Context, entry: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appendViaMediaStore(context, entry)
            } else {
                appendViaFile(entry)
            }
            DISPLAY_PATH
        }
    }

    private fun appendViaFile(entry: String) {
        @Suppress("DEPRECATION")
        val documents = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val folder = File(documents, FOLDER_NAME)
        if (!folder.exists() && !folder.mkdirs()) error("Could not create $FOLDER_NAME folder")
        File(folder, FILE_NAME).appendText(entry)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun appendViaMediaStore(context: Context, entry: String) {
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = Environment.DIRECTORY_DOCUMENTS + "/" + FOLDER_NAME + "/"

        val existing: Uri? = resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
            arrayOf(relativePath, FILE_NAME),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) ContentUris.withAppendedId(collection, cursor.getLong(0)) else null
        }

        val target = existing ?: resolver.insert(
            collection,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            },
        ) ?: error("Could not create $FILE_NAME")

        val appended = runCatching {
            resolver.openOutputStream(target, "wa")?.use { it.write(entry.toByteArray()) } != null
        }.getOrDefault(false)
        if (!appended) {
            // Some providers refuse append mode: rewrite the file with the old content plus the entry.
            val previous = runCatching {
                resolver.openInputStream(target)?.use { it.readBytes() }
            }.getOrNull() ?: ByteArray(0)
            val out = resolver.openOutputStream(target, "wt") ?: error("Could not open $FILE_NAME")
            out.use {
                it.write(previous)
                it.write(entry.toByteArray())
            }
        }
    }
}

@Composable
fun FakeProfileDialog(
    proxyLabel: String?,
    proxyEnabled: Boolean,
    onProxyEnabledChange: (Boolean) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var identity by remember { mutableStateOf<FakeIdentity?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun save(current: FakeIdentity) {
        saving = true
        scope.launch {
            val result = ProfileTextStore.append(context, current.toFileEntry())
            saving = false
            result
                .onSuccess { path ->
                    statusIsError = false
                    status = "Saved to $path"
                }
                .onFailure { err ->
                    statusIsError = true
                    status = "Save failed: ${err.localizedMessage ?: err.javaClass.simpleName}"
                }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val current = identity
        if (granted && current != null) {
            save(current)
        } else if (!granted) {
            statusIsError = true
            status = "Storage permission is needed to save ${ProfileTextStore.FILE_NAME}"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fake_profile_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Fake profile",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = proxyLabel != null) { onProxyEnabledChange(!proxyEnabled) }
                        .testTag("fake_profile_proxy_toggle"),
                ) {
                    Checkbox(
                        checked = proxyLabel != null && proxyEnabled,
                        onCheckedChange = if (proxyLabel != null) onProxyEnabledChange else null,
                        enabled = proxyLabel != null,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Proxy for this profile", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = when {
                                proxyLabel == null -> "No proxy assigned to this profile"
                                proxyEnabled -> "On: $proxyLabel"
                                else -> "Off: pages load with your real IP"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (proxyLabel != null && !proxyEnabled) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(end = 8.dp))

                val current = identity
                FakeProfileRow("First name", current?.firstName, onCopy)
                FakeProfileRow("Last name", current?.lastName, onCopy)
                FakeProfileRow("Gender", current?.gender, onCopy)
                FakeProfileRow("Date of birth", current?.dateOfBirth, onCopy)
                FakeProfileRow("Password", current?.password, onCopy)

                status?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp, top = 2.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            identity = FakeIdentityGenerator.generate()
                            status = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fake_profile_generate_btn"),
                    ) {
                        Text("Generate")
                    }
                    OutlinedButton(
                        onClick = {
                            val toSave = identity ?: return@OutlinedButton
                            if (ProfileTextStore.needsLegacyPermission(context)) {
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                save(toSave)
                            }
                        },
                        enabled = identity != null && !saving,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fake_profile_save_btn"),
                    ) {
                        Text(if (saving) "Saving…" else "Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun FakeProfileRow(
    label: String,
    value: String?,
    onCopy: (label: String, value: String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = value != null) { value?.let { onCopy(label, it) } }
            .padding(vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = value ?: "—",
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Copy $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
    }
}
