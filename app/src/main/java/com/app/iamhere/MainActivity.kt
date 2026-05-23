package com.app.iamhere

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.app.iamhere.ui.theme.IamhereTheme

class MainActivity : FragmentActivity() {

    private val permissionStatus = mutableStateOf("Checking permissions...")
    private val allowedNumbers = mutableStateOf(emptySet<String>())

    private val permissions = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_CONTACTS
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }.toTypedArray()

    // ---------- Permission Launcher ----------
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.all { it.value }) {
                permissionStatus.value = "All permissions are already granted!"
            } else {
                permissionStatus.value = "Some permissions were denied."
            }
        }

    // ---------- Contact Picker ----------
    private val pickContactLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {

                val uri: Uri = result.data!!.data ?: return@registerForActivityResult

                val cursor = contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null,
                    null,
                    null
                )

                cursor?.use {
                    if (it.moveToFirst()) {
                        val number = it.getString(0)
                            .replace(Regex("""[\s-]"""), "")

                        val updated = allowedNumbers.value.toMutableSet()
                        updated.add(number)
                        allowedNumbers.value = updated
                        storeAllowedNumbers(updated)

                        Toast.makeText(
                            this,
                            "Contact added: $number",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        loadAllowedNumbers()
        requestPermissionsIfNeeded()

        setContent {
            IamhereTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    MainScreen(
                        modifier = Modifier.padding(padding),
                        permissionStatus = permissionStatus.value,
                        allowedNumbers = allowedNumbers.value,
                        onAddContact = { openContactPickerSafely() },
                        onClearContacts = { clearAllowedNumbers() }
                    )
                }
            }
        }
    }

    // ---------- SAFE CONTACT PICK ----------
    private fun openContactPickerSafely() {
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val intent = Intent(
                Intent.ACTION_PICK,
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            )
            pickContactLauncher.launch(intent)
        } else {
            Toast.makeText(
                this,
                "Contacts permission not granted",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ---------- PERMISSIONS ----------
    private fun requestPermissionsIfNeeded() {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            permissionStatus.value = "All permissions are already granted!"
        }
    }

    // ---------- STORAGE ----------
    private fun loadAllowedNumbers() {
        val prefs = getSharedPreferences("PhoneLocatorPrefs", Context.MODE_PRIVATE)
        allowedNumbers.value =
            prefs.getStringSet("allowed_numbers", emptySet()) ?: emptySet()
    }

    private fun storeAllowedNumbers(numbers: Set<String>) {
        val prefs = getSharedPreferences("PhoneLocatorPrefs", Context.MODE_PRIVATE)
        prefs.edit().putStringSet("allowed_numbers", numbers).apply()
    }

    private fun clearAllowedNumbers() {
        storeAllowedNumbers(emptySet())
        allowedNumbers.value = emptySet()
        Toast.makeText(this, "Allowed contacts cleared", Toast.LENGTH_SHORT).show()
    }
}

// ---------- UI ----------
@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    permissionStatus: String,
    allowedNumbers: Set<String>,
    onAddContact: () -> Unit,
    onClearContacts: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(Modifier.height(80.dp))

        Text(
            text = permissionStatus,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = onAddContact,
                modifier = Modifier.weight(1f)
            ) {
                Text("Add Contact")
            }
            Button(
                onClick = onClearContacts,
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Contacts")
            }
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Send \"where are you my phone\" from an allowed number to locate this device.",
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Important: Instruct your contacts to send the trigger phrase as an SMS, not an RCS chat message.",
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        if (allowedNumbers.isNotEmpty()) {
            Text("Allowed Contacts:", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            allowedNumbers.forEach {
                Text(it)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewMainScreen() {
    IamhereTheme {
        MainScreen(
            permissionStatus = "All permissions are already granted!",
            allowedNumbers = emptySet(),
            onAddContact = {},
            onClearContacts = {}
        )
    }
}
