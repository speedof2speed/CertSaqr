package com.certsaqr.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class Screen(val label: String, val art: Art) {
    Login("Login", Art.Cert), Signup("Sign up", Art.Company),
    Home("Home", Art.Home), Staff("Staff", Art.People), Certs("Certificates", Art.Cert),
    Plans("Plans", Art.Plans), Support("Support", Art.Chat), Profile("Profile", Art.Company)
}

private val Tabs = listOf(Screen.Home, Screen.Staff, Screen.Certs, Screen.Plans, Screen.Support)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Reminder.schedule(this)
        setContent { AppTheme { App(store) } }
    }

    fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    fun openChat() {
        if (CHAT_URL.isEmpty()) toast("Live chat is not set up yet. Please send an email.")
        else startActivity(Intent(this, ChatActivity::class.java).putExtra("url", CHAT_URL))
    }

    fun sendEmail(subject: String) {
        val uri = Uri.parse("mailto:$SUPPORT_EMAIL?subject=" + Uri.encode(subject))
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, uri))
        } catch (e: ActivityNotFoundException) {
            toast("No email app found")
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF5EEAD4), secondaryContainer = Color(0xFF134E4A))
    } else {
        lightColorScheme(primary = Color(0xFF0F766E), secondaryContainer = Color(0xFFCCEFE9), background = Color(0xFFF1F7F6))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainActivity.App(store: Store) {
    var account by remember { mutableStateOf(store.current()) }
    var screen by rememberSaveable { mutableStateOf(if (account == null) Screen.Login else Screen.Home) }
    val update: (Account) -> Unit = { store.save(it); account = it }
    val go: (Screen) -> Unit = { screen = it }
    val me = account

    BackHandler(enabled = screen != Screen.Home && screen != Screen.Login) {
        screen = if (me == null) Screen.Login else Screen.Home
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(me?.company ?: "CertSaqr") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            )
        },
        bottomBar = {
            if (me != null) NavigationBar {
                Tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = screen == tab, onClick = { go(tab) },
                        icon = { Icon3d(tab.art, 30.dp) },
                        label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        },
        floatingActionButton = { Icon3d(Art.Chat, 60.dp, Modifier.clickable(onClickLabel = "Chat with support") { openChat() }) }
    ) { padding ->
        key(screen) {
            Column(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                    .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    screen == Screen.Support -> SupportScreen(me)
                    me == null && screen == Screen.Signup -> SignupScreen(store, { update(it); go(Screen.Home) }, go)
                    me == null -> LoginScreen(store, { update(it); go(Screen.Home) }, go)
                    screen == Screen.Staff -> StaffScreen(me, update)
                    screen == Screen.Certs -> CertsScreen(me, update)
                    screen == Screen.Plans -> PlansScreen(me, update)
                    screen == Screen.Profile -> ProfileScreen(me, update) { store.logout(); account = null; go(Screen.Login) }
                    else -> HomeScreen(me, go)
                }
            }
        }
    }
}
