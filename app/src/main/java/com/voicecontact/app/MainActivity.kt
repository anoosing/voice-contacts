package com.voicecontact.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.voicecontact.app.contacts.AndroidContactsRepository
import com.voicecontact.app.contacts.Contact
import com.voicecontact.app.language.LanguageRegistry
import com.voicecontact.app.search.ContactMatcher
import com.voicecontact.app.speech.VoiceRecognitionManager

private val BrandBlue = Color(0xFF0754D8)
private val DeepBlue = Color(0xFF073B91)
private val PaleBlue = Color(0xFFEAF2FF)
private val PageBackground = Color(0xFFF5F8FE)
private val CallGreen = Color(0xFF16834A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VoiceContactRoot() }
    }
}

/** Android 12+ uses the native theme splash; older versions use this Compose fallback. */
@Composable
private fun VoiceContactRoot() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        var showSplash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(1100)
            showSplash = false
        }
        if (showSplash) VoiceContactSplashScreen() else VoiceContactApp()
    } else {
        VoiceContactApp()
    }
}

@Composable
private fun VoiceContactSplashScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = PageBackground) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.voice_contact_logo),
                contentDescription = "Voice Contact logo",
                modifier = Modifier.size(184.dp)
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Voice Contact",
                color = DeepBlue,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Speak  •  Search  •  Call",
                color = Color(0xFF315D9B),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceContactApp() {
    val context = LocalContext.current

    var contactsGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    var audioGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var callPhoneGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
    }
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var recognizedText by remember { mutableStateOf("") }
    var manualQuery by remember { mutableStateOf("") }
    var detectedLanguage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Tap the microphone or type a contact name.") }
    var isListening by remember { mutableStateOf(false) }
    var permissionAsked by remember { mutableStateOf(false) }
    var selectedContactForCall by remember { mutableStateOf<Contact?>(null) }
    var pendingCallNumber by remember { mutableStateOf<String?>(null) }

    val effectiveQuery = manualQuery.ifBlank { recognizedText }

    fun launchDirectCall(number: String) {
        if (number.isBlank()) {
            status = "This contact does not have a valid phone number."
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
        } catch (e: SecurityException) {
            status = "Phone permission is required to make calls."
        } catch (e: ActivityNotFoundException) {
            status = "Unable to start a phone call on this device."
        } catch (e: Exception) {
            status = "Unable to make the call: ${e.localizedMessage ?: "Please try again."}"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        contactsGranted = result[Manifest.permission.READ_CONTACTS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        audioGranted = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        callPhoneGranted = result[Manifest.permission.CALL_PHONE] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

        val numberToCall = pendingCallNumber
        if (callPhoneGranted && !numberToCall.isNullOrBlank()) {
            pendingCallNumber = null
            launchDirectCall(numberToCall)
        } else if (!callPhoneGranted && !numberToCall.isNullOrBlank()) {
            pendingCallNumber = null
            status = "Phone permission denied. Please allow it in app settings."
        }
    }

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

    val repository = remember { AndroidContactsRepository(context) }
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

    val languageProviders = remember { LanguageRegistry.defaultProviders() }
    val matcher = remember(languageProviders) { ContactMatcher(languageProviders) }
    val hindiProvider = remember(languageProviders) {
        languageProviders.firstOrNull { it.languageTag.startsWith("hi") }
    }
    val results = remember(contacts, effectiveQuery) {
        if (effectiveQuery.isBlank()) emptyList()
        else matcher.search(rawQuery = effectiveQuery, contacts = contacts, limit = 10)
    }

    val containsHindi = effectiveQuery.any { it in '\u0900'..'\u097F' }
    val romanSearchText = if (containsHindi) hindiProvider?.toLatin(effectiveQuery).orEmpty() else effectiveQuery
    val hindiSearchText = if (containsHindi) effectiveQuery else hindiProvider?.fromLatin(effectiveQuery).orEmpty()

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
                status = if (text.isBlank()) "I couldn't understand. Please try again." else "Select the correct contact."
            },
            onError = { message ->
                isListening = false
                status = message
            }
        )
    }

    DisposableEffect(speechManager) {
        onDispose { speechManager.destroy() }
    }

    fun placeCall(number: String) {
        callPhoneGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (callPhoneGranted) {
            launchDirectCall(number)
        } else {
            pendingCallNumber = number
            permissionLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
        }
    }

    val fontScale = LocalDensity.current.fontScale
    val largeTextMode = fontScale >= 1.25f

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = BrandBlue,
            onPrimary = Color.White,
            secondary = Color(0xFF315D9B),
            tertiary = CallGreen,
            background = PageBackground,
            surface = Color.White,
            primaryContainer = PaleBlue,
            secondaryContainer = Color(0xFFEFF5FF)
        )
    ) {
        Scaffold(containerColor = PageBackground) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = if (largeTextMode) 14.dp else 18.dp,
                    end = if (largeTextMode) 14.dp else 18.dp,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (largeTextMode) 14.dp else 12.dp)
            ) {
                item(key = "brand_header") {
                    BrandHeader(largeTextMode = largeTextMode)
                }

                item(key = "voice_search_card") {
                    VoiceSearchCard(
                        isListening = isListening,
                        largeTextMode = largeTextMode,
                        onStartListening = {
                            recognizedText = ""
                            manualQuery = ""
                            detectedLanguage = ""
                            if (!contactsGranted || !audioGranted) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.RECORD_AUDIO)
                                )
                            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                                speechManager.startListening()
                            } else {
                                status = "Speech recognition is not available on this phone."
                            }
                        }
                    )
                }

                item(key = "manual_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeading(title = "Search by name", subtitle = "नाम से खोजें")
                        OutlinedTextField(
                            value = manualQuery,
                            onValueChange = {
                                manualQuery = it
                                recognizedText = ""
                                detectedLanguage = ""
                                status = if (it.isBlank()) {
                                    "Tap the microphone or type a contact name."
                                } else {
                                    "Searching contacts..."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            minLines = 1,
                            maxLines = 2,
                            shape = RoundedCornerShape(18.dp),
                            placeholder = { Text("Type contact name / नाम लिखें") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = "Search contacts")
                            },
                            trailingIcon = {
                                if (manualQuery.isNotEmpty()) {
                                    IconButton(onClick = {
                                        manualQuery = ""
                                        recognizedText = ""
                                        detectedLanguage = ""
                                        status = "Tap the microphone or type a contact name."
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                item(key = "summary_chips") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InfoPill(text = "${contacts.size} contacts", modifier = Modifier.weight(1f))
                        InfoPill(text = "${results.size} matches", modifier = Modifier.weight(1f))
                    }
                }

                if (effectiveQuery.isNotBlank()) {
                    item(key = "bilingual_search") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2FF)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD5E4FF))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    "Searching contacts / संपर्क खोज रहे हैं",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepBlue
                                )
                                Text("Romanized: $romanSearchText", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("हिंदी: $hindiSearchText", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                if (detectedLanguage.isNotBlank()) {
                                    Text("Detected language: $detectedLanguage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item(key = "matching_heading") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your contacts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("सही संपर्क चुनें", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (effectiveQuery.isNotBlank()) {
                            Surface(color = PaleBlue, shape = CircleShape) {
                                Text(
                                    "${results.size}",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    color = DeepBlue,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }

                if (!contactsGranted) {
                    item(key = "permission_message") {
                        PermissionMessage(
                            message = "Please allow access to contacts so Voice Contact can find people to call.",
                            onGrant = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS)) }
                        )
                    }
                } else if (effectiveQuery.isBlank()) {
                    item(key = "empty_search") {
                        EmptyState(
                            title = "Ready when you are",
                            message = "Tap the microphone and say a name, or type in the search box above.",
                            hindiMessage = "माइक दबाएँ और नाम बोलें।"
                        )
                    }
                } else if (results.isEmpty()) {
                    item(key = "no_results") {
                        EmptyState(
                            title = "No matching contacts found",
                            message = "Try another spelling, speak the name again, or search using a shorter name.",
                            hindiMessage = "कृपया दूसरा नाम आज़माएँ।"
                        )
                    }
                } else {
                    items(items = results, key = { it.contact.id }) { result ->
                        ContactRow(
                            contact = result.contact,
                            onCall = {
                                val contact = result.contact
                                if (contact.numbers.size == 1) placeCall(contact.numbers.first())
                                else selectedContactForCall = contact
                            }
                        )
                    }
                }

                item(key = "status_privacy") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE3EAF5))
                        ) {
                            Text(
                                status,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            "Your contacts stay on this device. / आपके संपर्क इसी फोन में रहते हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        selectedContactForCall?.let { contact ->
            AlertDialog(
                onDismissRequest = { selectedContactForCall = null },
                title = {
                    Text(
                        text = "Choose number for ${contact.displayName}",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        contact.numbers.forEach { number ->
                            OutlinedButton(
                                onClick = {
                                    selectedContactForCall = null
                                    placeCall(number)
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(number, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selectedContactForCall = null }) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                }
            )
        }
    }
}

@Composable
private fun BrandHeader(largeTextMode: Boolean) {
    val fontScale = LocalDensity.current.fontScale
    val verticalHeader = largeTextMode || fontScale >= 1.45f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = BrandBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        if (verticalHeader) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.voice_contact_logo),
                    contentDescription = "Voice Contact logo",
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    "Voice Contact",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Speak  •  Search  •  Call",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.voice_contact_logo),
                    contentDescription = "Voice Contact logo",
                    modifier = Modifier.size(58.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Voice Contact",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "Speak  •  Search  •  Call",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceSearchCard(
    isListening: Boolean,
    largeTextMode: Boolean,
    onStartListening: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "mic-pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(animation = tween(850), repeatMode = RepeatMode.Reverse),
        label = "mic-pulse-scale"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (isListening) pulseScale else 1f,
        animationSpec = tween(250),
        label = "mic-button-scale"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE3ECFA))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (largeTextMode) 16.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Who would you like to call?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = DeepBlue
            )
            Text(
                "किससे बात करनी है?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier.padding(vertical = 6.dp).size(if (largeTextMode) 116.dp else 124.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isListening) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0x1F0754D8))
                    )
                }
                FilledIconButton(
                    onClick = onStartListening,
                    modifier = Modifier
                        .size(if (largeTextMode) 100.dp else 108.dp)
                        .graphicsLayer(scaleX = buttonScale, scaleY = buttonScale),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) Color(0xFFD93636) else BrandBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = if (isListening) "Listening" else "Start voice search",
                        modifier = Modifier.size(if (largeTextMode) 48.dp else 52.dp)
                    )
                }
            }
            Text(
                if (isListening) "Listening… बोलिए" else "Tap to Speak  •  बोलने के लिए दबाएँ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isListening) Color(0xFFC62828) else BrandBlue,
                textAlign = TextAlign.Center
            )
            Text(
                if (isListening) "Say the contact name clearly" else "You can also type the name below",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = PaleBlue,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD9E7FF))
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            color = DeepBlue,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyState(title: String, message: String, hindiMessage: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE3EAF5))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(color = PaleBlue, shape = CircleShape, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(27.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(hindiMessage, style = MaterialTheme.typography.bodyMedium, color = DeepBlue, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PermissionMessage(message: String, onGrant: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Button(onClick = onGrant, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Grant permissions", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ContactRow(contact: Contact, onCall: () -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stacked = fontScale >= 1.25f || maxWidth < 340.dp
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5ECF6))
        ) {
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ContactAvatar(contact.displayName, size = 56.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                contact.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                contact.numbers.firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (contact.numbers.size > 1) {
                                Text(
                                    "+${contact.numbers.size - 1} more number(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onCall,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CallGreen)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null)
                        Spacer(Modifier.width(9.dp))
                        Text("Call ${contact.displayName}", style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ContactAvatar(contact.displayName, size = 52.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            contact.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            contact.numbers.firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (contact.numbers.size > 1) {
                            Text(
                                "+${contact.numbers.size - 1} more number(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FilledIconButton(
                        onClick = onCall,
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = CallGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call ${contact.displayName}", modifier = Modifier.size(27.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactAvatar(name: String, size: androidx.compose.ui.unit.Dp) {
    Surface(
        shape = CircleShape,
        color = PaleBlue,
        modifier = Modifier.size(size).border(1.dp, Color(0xFFD7E5FF), CircleShape)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = DeepBlue
            )
        }
    }
}
