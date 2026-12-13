
package com.voicecontact.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
            VoiceContactRoot()
        }
    }
}

/**
 * Android 12 and later display the native system splash screen from the theme.
 * Earlier Android versions use this Compose splash screen as a fallback.
 */
@Composable
private fun VoiceContactRoot() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        var showSplash by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(1100)
            showSplash = false
        }

        if (showSplash) {
            VoiceContactSplashScreen()
        } else {
            VoiceContactApp()
        }
    } else {
        VoiceContactApp()
    }
}

@Composable
private fun VoiceContactSplashScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFFF4F8FF)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = com.voicecontact.app.R.drawable.voice_contact_logo),
                contentDescription = "Voice Contact logo",
                modifier = Modifier.size(184.dp)
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Voice Contact",
                color = Color(0xFF073B91),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Speak  •  Search  •  Call",
                color = Color(0xFF315D9B),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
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

    var callPhoneGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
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

    var pendingCallNumber by remember {
        mutableStateOf<String?>(null)
    }

    val effectiveQuery = manualQuery.ifBlank {
        recognizedText
    }

    // Launch a direct phone call.
    fun launchDirectCall(number: String) {

        if (number.isBlank()) {
            status = "This contact does not have a valid phone number."
            return
        }

        try {

            context.startActivity(
                Intent(
                    Intent.ACTION_CALL,
                    Uri.fromParts("tel", number, null)
                )
            )

        } catch (e: SecurityException) {

            status = "Phone permission is required to make calls."

        } catch (e: ActivityNotFoundException) {

            status = "Unable to start a phone call on this device."

        } catch (e: Exception) {

            status = "Unable to make the call: ${e.localizedMessage}"
        }
    }

    // Request all three permissions.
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

        callPhoneGranted =
            result[Manifest.permission.CALL_PHONE] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED

        // If a call was waiting for permission, start it now.
        val numberToCall = pendingCallNumber

        if (callPhoneGranted && !numberToCall.isNullOrBlank()) {

            pendingCallNumber = null
            launchDirectCall(numberToCall)

        } else if (!callPhoneGranted && !numberToCall.isNullOrBlank()) {

            pendingCallNumber = null
            status = "Phone permission denied. Please allow it in app settings."
        }
    }

    // Request missing permissions when the app starts.
    LaunchedEffect(Unit) {

        if (!permissionAsked) {

            permissionAsked = true

            if (!contactsGranted || !audioGranted || !callPhoneGranted) {

                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.CALL_PHONE
                    )
                )
            }
        }
    }

    // Load contacts.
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

    // Language providers and matching engine.
    val languageProviders = remember {
        LanguageRegistry.defaultProviders()
    }

    val matcher = remember(languageProviders) {
        ContactMatcher(languageProviders)
    }

    val hindiProvider = remember(languageProviders) {
        languageProviders.firstOrNull {
            it.languageTag.startsWith("hi")
        }
    }

    // Search contacts.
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

    // Bilingual search display.
    val containsHindi = effectiveQuery.any {
        it in '\u0900'..'\u097F'
    }

    val romanSearchText = if (containsHindi) {
        hindiProvider?.toLatin(effectiveQuery).orEmpty()
    } else {
        effectiveQuery
    }

    val hindiSearchText = if (containsHindi) {
        effectiveQuery
    } else {
        hindiProvider?.fromLatin(effectiveQuery).orEmpty()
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

    // Make a call, requesting permission if necessary.
    fun placeCall(number: String) {

        callPhoneGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED

        if (callPhoneGranted) {

            launchDirectCall(number)

        } else {

            pendingCallNumber = number

            permissionLauncher.launch(
                arrayOf(Manifest.permission.CALL_PHONE)
            )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(
                                    id = com.voicecontact.app.R.drawable.voice_contact_logo
                                ),
                                contentDescription = "Voice Contact logo",
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = "Voice Contact",
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                color = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF0754D8),
                        titleContentColor = Color.White
                    )
                )
            }

        ) { padding ->

            // One scrollable list for the entire screen.
            LazyColumn(

                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding(),

                contentPadding = PaddingValues(
                    horizontal = 20.dp,
                    vertical = 12.dp
                ),

                verticalArrangement = Arrangement.spacedBy(10.dp)

            ) {

                // Header and search controls.
                item(key = "search_header") {

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = "Who would you like to call?",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "नाम बोलें  •  Speak a name",
                            fontSize = 19.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(10.dp))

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

                                } else if (
                                    SpeechRecognizer.isRecognitionAvailable(context)
                                ) {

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
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Start voice search",
                                modifier = Modifier.size(58.dp)
                            )
                        }

                        Text(
                            text = if (isListening) {
                                "Listening..."
                            } else {
                                "Tap to Speak"
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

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
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search contacts"
                                )
                            },

                            trailingIcon = {

                                if (manualQuery.isNotEmpty()) {

                                    IconButton(
                                        onClick = {
                                            manualQuery = ""
                                            recognizedText = ""
                                            detectedLanguage = ""
                                            status =
                                                "Tap the microphone or type a contact name."
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            }
                        )

                        Text(
                            text = "Contacts loaded: ${contacts.size} | " +
                                "Matches: ${results.size}",
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Bilingual search information.
                if (effectiveQuery.isNotBlank()) {

                    item(key = "bilingual_search") {

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor =
                                    MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {

                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {

                                Text(
                                    text = "Searching contacts / संपर्क खोज रहे हैं",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = "Romanized text: $romanSearchText",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    text = "हिंदी: $hindiSearchText",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                if (detectedLanguage.isNotBlank()) {

                                    Text(
                                        text = "Detected language: $detectedLanguage",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Matching contacts heading.
                item(key = "matching_heading") {

                    Text(
                        text = "Matching contacts (${results.size})",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Permission and empty states.
                if (!contactsGranted) {

                    item(key = "permission_message") {

                        PermissionMessage(
                            message = "Please grant contacts permission.",
                            onGrant = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CONTACTS)
                                )
                            }
                        )
                    }

                } else if (effectiveQuery.isBlank()) {

                    item(key = "empty_search") {

                        Text(
                            text = "Tap the microphone or type a contact name to search.",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                } else if (results.isEmpty()) {

                    item(key = "no_results") {

                        Text(
                            text = "No matching contacts found.",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 17.sp
                        )
                    }

                } else {

                    // Contact cards.
                    items(
                        items = results,
                        key = { result ->
                            result.contact.id
                        }
                    ) { result ->

                        ContactRow(
                            contact = result.contact,
                            onCall = {

                                val contact = result.contact

                                if (contact.numbers.size == 1) {

                                    placeCall(contact.numbers.first())

                                } else {

                                    selectedContactForCall = contact
                                }
                            }
                        )
                    }
                }

                // Status and privacy information.
                item(key = "bottom_status") {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = status,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            text = "Your contacts stay on this device.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Multiple phone number selection.
        selectedContactForCall?.let { contact ->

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

                                    selectedContactForCall = null
                                    placeCall(number)
                                },

                                modifier = Modifier.fillMaxWidth()

                            ) {

                                Text(
                                    text = number,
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

@Composable
private fun PermissionMessage(
    message: String,
    onGrant: () -> Unit
) {

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = message,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Button(onClick = onGrant) {

            Icon(
                imageVector = Icons.Default.Settings,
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
                        text = contact.displayName.firstOrNull()?.uppercase() ?: "?",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = contact.displayName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = contact.numbers.firstOrNull().orEmpty(),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (contact.numbers.size > 1) {

                    Text(
                        text = "+${contact.numbers.size - 1} more number(s)",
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
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call ${contact.displayName} directly",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
