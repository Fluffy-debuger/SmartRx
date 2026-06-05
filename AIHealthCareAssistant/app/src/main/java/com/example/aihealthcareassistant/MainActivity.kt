package com.example.aihealthcareassistant
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF6200EA),
                secondary = Color(0xFF03DAC5),
                background = Color(0xFFF3F4F6)
            )) {
                AppNavigator()
            }
        }
    }
}



@Composable
fun AppNavigator() {
    val auth = FirebaseAuth.getInstance()
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    if (currentUser == null) {
        LoginScreen(onLoginSuccess = { currentUser = auth.currentUser })
    } else {
        MainScreen(userId = currentUser!!.uid, onSignOut = {
            auth.signOut()
            currentUser = null
        })
    }
}

@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(Exception::class.java)!!
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)
            auth.signInWithCredential(credential).addOnCompleteListener {
                if (it.isSuccessful) onLoginSuccess()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Sign in failed.", Toast.LENGTH_SHORT).show()
            Toast.makeText(context, "ERROR : ${e.localizedMessage}", Toast.LENGTH_SHORT).show()

        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Favorite, contentDescription = "Logo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(80.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("AI Health Assistant", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Your smart, personal medical companion.", style = MaterialTheme.typography.bodyLarge, color = Color.Gray, textAlign = TextAlign.Center)

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = {
                val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken("984878213123-kekdqc7jh74j6ikeaer4dum42v02ql1i.apps.googleusercontent.com")
                    .requestEmail()
                    .build()
                val client = GoogleSignIn.getClient(context, gso)
                launcher.launch(client.signInIntent)
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = "Google", modifier = Modifier.padding(end = 8.dp))
            Text("Sign in with Google", fontSize = MaterialTheme.typography.titleMedium.fontSize)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(userId: String, onSignOut: () -> Unit) {
    var currentTab by remember { mutableStateOf("Home") }
    var sharedPrescriptionData by remember { mutableStateOf<PrescriptionData?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Health", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onSignOut) { Icon(Icons.Default.ExitToApp, contentDescription = "Sign Out") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary, titleContentColor = Color.White, actionIconContentColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(icon = { Icon(Icons.Default.Home, "Home") }, label = { Text("Home") }, selected = currentTab == "Home", onClick = { currentTab = "Home" })
                NavigationBarItem(icon = { Icon(Icons.Default.Notifications, "Alarms") }, label = { Text("Alarms") }, selected = currentTab == "Alarms", onClick = { currentTab = "Alarms" })
                NavigationBarItem(icon = { Icon(Icons.Default.Info, "Info") }, label = { Text("Info") }, selected = currentTab == "Info", onClick = { currentTab = "Info" })
                NavigationBarItem(icon = { Icon(Icons.Default.List, "History") }, label = { Text("History") }, selected = currentTab == "History", onClick = { currentTab = "History" })
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (currentTab) {
                "Home" -> HomeScreen(userId, sharedPrescriptionData) { sharedPrescriptionData = it }
                "Alarms" -> AlarmsScreen(sharedPrescriptionData)
                "Info" -> InfoScreen(sharedPrescriptionData)
                "History" -> HistoryScreen(userId)
            }
        }
    }
}

@Composable
fun HomeScreen(userId: String, sharedData: PrescriptionData?, onDataUpdated: (PrescriptionData?) -> Unit) {
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var displayedText by remember { mutableStateOf("No active data. Upload a prescription.") }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var tts: TextToSpeech? by remember { mutableStateOf(null) }
    DisposableEffect(context) {
        tts = TextToSpeech(context) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale.US }
        onDispose { tts?.shutdown() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        if (uri != null) {
            isLoading = true
            displayedText = "Analyzing with Gemini AI..."
            coroutineScope.launch {
                try {
                    val file = FileUtil.getFileFromUri(context, uri)
                    if (file != null) {
                        val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                        val filePart = MultipartBody.Part.createFormData("file", file.name, requestFile)
                        val userIdPart = MultipartBody.Part.createFormData("user_id", null, userId.toRequestBody(MultipartBody.FORM))

                        val response = RetrofitClient.instance.uploadPrescription(filePart, userIdPart)
                        if (response.status == "success" && response.data != null) {
                            onDataUpdated(response.data)
                            displayedText = "Success! Extracted ${response.data.medicines?.size ?: 0} medicines."
                        } else displayedText = "Could not parse data."
                    }
                } catch (e: Exception) { displayedText = "Error: ${e.message}" } finally { isLoading = false }
            }
        }
    }

    Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), elevation = CardDefaults.cardElevation(8.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AddCircle, contentDescription = "Upload", modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = { launcher.launch("image/*") }, shape = RoundedCornerShape(8.dp)) { Text("Upload Prescription Image") }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (isLoading) CircularProgressIndicator()

        if (sharedData != null && !isLoading) {
            Card(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), elevation = CardDefaults.cardElevation(4.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Diagnosis: ${sharedData.diagnosis ?: "N/A"}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))

                    Button(onClick = { tts?.speak(generateFriendlySpeechText(sharedData), TextToSpeech.QUEUE_FLUSH, null, "TTS") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Speak")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Speak Insights")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            coroutineScope.launch {
                                try {
                                    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                                    sharedData.medicines?.forEach { med ->
                                        val res = RetrofitClient.instance.calculateSchedule(ScheduleRequest(med.dosage, med.duration_days ?: 1))
                                        res.timestamps.forEach { timeStr ->
                                            val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).parse(timeStr)
                                            val timeInMillis = date?.time ?: return@forEach
                                            if (timeInMillis > System.currentTimeMillis()) {
                                                val intent = Intent(context, AlarmReceiver::class.java).apply { putExtra("MED_NAME", med.name) }
                                                val reqCode = (timeInMillis % Int.MAX_VALUE).toInt()
                                                val pendingIntent = PendingIntent.getBroadcast(context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                                                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
                                            }
                                        }
                                    }
                                    Toast.makeText(context, "Alarms set!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) { Toast.makeText(context, "Failed: ${e.message}", Toast.LENGTH_SHORT).show() }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = "Alarms")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set Smart Alarms")
                    }
                }
            }
        }
    }
}


@Composable
fun InfoScreen(sharedData: PrescriptionData?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Medical Details", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        if (sharedData == null) {
            Text("No active prescription. Please upload one on the Home tab.", color = Color.Gray)
            return@Column
        }

        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Diagnosis", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(sharedData.diagnosis ?: "Not specified", modifier = Modifier.padding(top = 4.dp))
            }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Prescribed Medicines", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                sharedData.medicines?.forEach { med ->
                    Text("• ${med.name}", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                    Text("  Dosage: ${med.dosage}", color = Color.DarkGray)
                    Text("  Duration: ${med.duration_days ?: "N/A"} days", color = Color.DarkGray)
                    if (med.instructions != null) Text("  Note: ${med.instructions}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium)
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(4.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Doctor's Advice", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                sharedData.advice?.forEach { Text("• $it", modifier = Modifier.padding(bottom = 4.dp)) } ?: Text("No specific advice.")
            }
        }

        if (sharedData.follow_up_date != null) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("" +
                            "Next Appointment", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(sharedData.follow_up_date, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}


@Composable
fun AlarmsScreen(sharedData: PrescriptionData?) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Active Alarms", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))

        if (sharedData == null || sharedData.medicines.isNullOrEmpty()) {
            Text("No alarms scheduled. Upload a prescription and click 'Set Smart Alarms' on the Home screen.", color = Color.Gray)
            return@Column
        }

        Text("The following schedules are active in the background:", style = MaterialTheme.typography.bodyLarge, color = Color.DarkGray)
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn {
            items(sharedData.medicines) { med ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(med.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Schedule: ${med.dosage}", style = MaterialTheme.typography.bodyMedium)
                            Text("Continues for ${med.duration_days ?: "unknown"} days", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Active",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}

fun generateFriendlySpeechText(data: PrescriptionData): String {
    val diagnosis = data.diagnosis ?: "a minor issue"
    var speech = "Hello! I am your AI health assistant. It looks like the doctor has diagnosed you with $diagnosis. Don't worry, I'm here to help you track your recovery. "

    if (data.medicines.isNullOrEmpty()) {
        speech += "There are no specific medicines listed."
    } else {
        speech += "You have ${data.medicines.size} medicines prescribed. "
        data.medicines.forEach { med ->
            speech += "For ${med.name}, you need to take ${med.dosage}. "
            if (med.instructions != null) speech += "Make sure to take it ${med.instructions}. "
        }
    }

    if (!data.advice.isNullOrEmpty()) {
        speech += " Also, the doctor advises: ${data.advice[0]}. "
    }

    speech += "I can set up alarms for all of these if you click the Set Alarms button. Get well soon!"
    return speech
}

@Composable
fun HistoryScreen(userId: String) {
    var historyList by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            try {
                val response = RetrofitClient.instance.getHistory("test_user")
                historyList = response.data
            } catch (e: Exception) {

            } finally {
                isLoading = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Your Medical History", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (historyList.isEmpty()) {
            Text("No past prescriptions found.")
        } else {
            LazyColumn {
                items(historyList) { item ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Date: ${item.timestamp.take(10)}", fontWeight = FontWeight.Bold)
                            Text("Diagnosis: ${item.prescription_data.diagnosis ?: "Unknown"}")
                            Text("Medicines: ${item.prescription_data.medicines?.size ?: 0} prescribed")
                        }
                    }
                }
            }
        }
    }
}


fun formatPrescriptionText(data: PrescriptionData): String {
    val medsString = data.medicines?.joinToString("\n") { med ->
        "${med.name} - ${med.dosage} (${med.duration_days ?: "N/A"} days)"
    } ?: "No medicines detected."

    val adviceString = data.advice?.joinToString("\n") { "• $it" } ?: "No advice."

    return "Diagnosis: ${data.diagnosis ?: "N/A"}\n\nMedicines:\n$medsString\n\nAdvice:\n$adviceString"
}