
package com.voicecontact.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.voicecontact.app.contacts.AndroidContactsRepository
import com.voicecontact.app.contacts.Contact
import com.voicecontact.app.language.LanguageRegistry
import com.voicecontact.app.search.ContactMatcher
import com.voicecontact.app.speech.VoiceRecognitionManager

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            VoiceContactApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceContactApp() {

    val context = LocalContext.current

    var contactsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var audioGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var contacts by remember {
        mutableStateOf<List<Contact>>(emptyList())
    }

    var recognizedText by remember {
        mutableStateOf("")
    }

    var manualQuery by remember {
        mutableStateOf("")
    }

    var detectedLanguage by remember {
        mutableStateOf("")
    }

    var status by remember {
        mutableStateOf("Tap the microphone or type a contact name.")
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var permissionAsked by remember {
        mutableStateOf(false)
    }

    var selectedContactForCall by remember {
        mutableStateOf<Contact?>(null)
    }

    // Manual search takes priority over voice search.
    val effectiveQuery = manualQuery.ifBlank {
        recognizedText
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->

        contactsGranted =
            result[Manifest.permission.READ_CONTACTS] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CONTACTS
                ) == PackageManager.PERMISSION_GRANTED

        audioGranted =
            result[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
    }

    // Request permissions when the app starts.
    LaunchedEffect(Unit) {

        if (!permissionAsked) {
            permissionAsked = true

            if (!contactsGranted || !audioGranted) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.RECORD_AUDIO
                    )
                )
            }
        }
    }

    // Load contacts from Android Contacts Provider.
    val repository = remember {
        AndroidContactsRepository(context)
    }

    LaunchedEffect(contactsGranted) {

        if (contactsGranted) {

            contacts = repository.loadContacts()

            status = if (contacts.isEmpty()) {
                "No contacts with phone numbers were found."
            } else {
                "Ready. ${contacts.size} contacts available."
            }
        } else {
            contacts = emptyList()
        }
    }

    // Contact matching engine.
    val matcher = remember {
        ContactMatcher(LanguageRegistry.defaultProviders())
    }

    // Search contacts whenever the query or contact list changes.
    val results = remember(contacts, effectiveQuery) {

        if (effectiveQuery.isBlank()) {
            emptyList()
        } else {
            matcher.search(
                rawQuery = effectiveQuery,
                contacts = contacts,
                limit = 10
            )
        }
    }

    // Voice recognition manager.
    val speechManager = remember {

        VoiceRecognitionManager(
            context = context,

            onReady = {
                isListening = true
                status = "Listening... Speak now."
            },

            onPartial = { partial ->

                if (partial.isNotBlank()) {
                    manualQuery = ""
                    recognizedText = partial
                }
            },

            onResult = { text, language ->

                isListening = false
                manualQuery = ""
                recognizedText = text
                detectedLanguage = language.orEmpty()

                status = if (text.isBlank()) {
                    "I couldn't understand. Please try again."
                } else {
                    "Select the correct contact."
                }
            },

            onError = { message ->

                isListening = false
                status = message
            }
        )
    }

    DisposableEffect(speechManager) {
        onDispose {
            speechManager.destroy()
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF176B3A),
            secondary = Color(0xFF315D9B),
            background = Color(0xFFF7F8FA)
        )
    ) {

        Scaffold(

            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Voice Contact",
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp
                        )
                    }
                )
            }

        ) { padding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp, vertical = 12.dp),

                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    "Who would you like to call?",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "नाम बोलें  •  Speak a name",
                    fontSize = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(22.dp))

                // Microphone button.
                FilledIconButton(

                    onClick = {

                        recognizedText = ""
                        manualQuery = ""
                        detectedLanguage = ""

                        if (!contactsGranted || !audioGranted) {

                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CONTACTS,
                                    Manifest.permission.RECORD_AUDIO
                                )
                            )

                        } else if (SpeechRecognizer.isRecognitionAvailable(context)) {

                            speechManager.startListening()

                        } else {

                            status =
                                "Speech recognition is not available on this phone."
                        }
                    },

                    modifier = Modifier.size(116.dp),

                    shape = CircleShape,

                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )

                ) {

                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Start voice search",
                        modifier = Modifier.size(58.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    if (isListening) "Listening..." else "Tap to Speak",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(18.dp))

                // Manual contact search field.
                OutlinedTextField(

                    value = manualQuery,

                    onValueChange = {
                        manualQuery = it
                        recognizedText = ""
                        detectedLanguage = ""

                        status = if (it.isBlank()) {
                            "Type a contact name or speak using the microphone."
                        } else {
                            "Searching contacts..."
                        }
                    },

                    modifier = Modifier.fillMaxWidth(),

                    singleLine = true,

                    shape = RoundedCornerShape(14.dp),

                    placeholder = {
                        Text("Type contact name...")
                    },

                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search contacts"
                        )
                    },

                    trailingIcon = {

                        if (manualQuery.isNotEmpty()) {

                            IconButton(
                                onClick = {
                                    manualQuery = ""
                                    status =
                                        "Tap the microphone or type a contact name."
                                }
                            ) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    }
                )


                Text(
                    text = "Contacts loaded: ${contacts.size} | " +
                            "Search: ${effectiveQuery.ifBlank { "None" }} | " +
                            "Matches: ${results.size}",
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Spacer(Modifier.height(12.dp))

                // Recognized speech.
                if (recognizedText.isNotBlank()) {

                    Card(
                        modifier = Modifier.fillMaxWidth(),

                        shape = RoundedCornerShape(16.dp),

                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {

                        Column(
                            Modifier.padding(16.dp)
                        ) {

                            Text(
                                "Recognized words",
                                style = MaterialTheme.typography.labelLarge
                            )

                            Text(
                                recognizedText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (detectedLanguage.isNotBlank()) {

                                Text(
                                    "Detected language: $detectedLanguage",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }


                Spacer(Modifier.height(8.dp))

                // Matching contacts heading.
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        Icons.Default.Search,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        "Matching contacts",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Results section.
                when {

                    !contactsGranted -> {

                        PermissionMessage(
                            message = "Contacts permission is needed to find the people saved on this phone.",

                            onGrant = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.RECORD_AUDIO
                                    )
                                )
                            }
                        )
                    }

                    effectiveQuery.isBlank() -> {

                        Text(
                            status,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    results.isEmpty() -> {

                        Text(
                            "Contact not found. Please try another name.",
                            fontSize = 19.sp,
                            textAlign = TextAlign.Center
                        )

                        TextButton(
                            onClick = {
                                recognizedText = ""
                                manualQuery = ""
                                detectedLanguage = ""
                                status =
                                    "Tap the microphone or type a contact name."
                            }
                        ) {

                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null
                            )

                            Text(
                                "Clear search",
                                fontSize = 18.sp
                            )
                        }
                    }

                    else -> {

                        LazyColumn(

                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),

                            verticalArrangement =
                                Arrangement.spacedBy(10.dp)

                        ) {

                            items(
                                results,
                                key = {
                                    "${it.contact.id}:${it.contact.numbers.firstOrNull().orEmpty()}"
                                }
                            ) { result ->

                                ContactRow(
                                    contact = result.contact,
                                    onCall = {
                                        selectedContactForCall = result.contact
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    status,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "Your contacts stay on this device.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Dialer / multiple phone number selection.
        selectedContactForCall?.let { contact ->

            if (contact.numbers.size <= 1) {

                LaunchedEffect(contact.id) {

                    val number = contact.numbers.firstOrNull()

                    if (!number.isNullOrBlank()) {

                        context.startActivity(
                            Intent(
                                Intent.ACTION_DIAL,
                                Uri.fromParts("tel", number, null)
                            )
                        )
                    }

                    selectedContactForCall = null
                }

            } else {

                AlertDialog(

                    onDismissRequest = {
                        selectedContactForCall = null
                    },

                    title = {
                        Text("Choose number for ${contact.displayName}")
                    },

                    text = {

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            contact.numbers.forEach { number ->

                                OutlinedButton(

                                    onClick = {

                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_DIAL,
                                                Uri.fromParts("tel", number, null)
                                            )
                                        )

                                        selectedContactForCall = null
                                    },

                                    modifier = Modifier.fillMaxWidth()

                                ) {

                                    Text(
                                        number,
                                        fontSize = 18.sp
                                    )
                                }
                            }
                        }
                    },

                    confirmButton = {

                        TextButton(
                            onClick = {
                                selectedContactForCall = null
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionMessage(
    message: String,
    onGrant: () -> Unit
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            message,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Button(onClick = onGrant) {

            Icon(
                Icons.Default.Settings,
                contentDescription = null
            )

            Spacer(Modifier.width(6.dp))

            Text("Grant permissions")
        }
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    onCall: () -> Unit
) {

    Card(

        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(16.dp),

        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )

    ) {

        Row(

            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),

            verticalAlignment = Alignment.CenterVertically

        ) {

            Surface(

                shape = CircleShape,

                color = MaterialTheme.colorScheme.primaryContainer,

                modifier = Modifier.size(48.dp)

            ) {

                Box(
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        contact.displayName.firstOrNull()?.uppercase() ?: "?",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                Modifier.weight(1f)
            ) {

                Text(
                    contact.displayName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    contact.numbers.firstOrNull().orEmpty(),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (contact.numbers.size > 1) {

                    Text(
                        "+${contact.numbers.size - 1} more number(s)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilledIconButton(

                onClick = onCall,

                modifier = Modifier.size(54.dp)

            ) {

                Icon(
                    Icons.Default.Call,
                    contentDescription = "Open dialer for ${contact.displayName}",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
