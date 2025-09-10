package com.example.trtelas

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val ContextDataStore = preferencesDataStore(name = "app_prefs")
val android.content.Context.dataStore: DataStore<Preferences> by ContextDataStore

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = application.applicationContext.dataStore

    private object Keys {
        val NAME = stringPreferencesKey("user_name")
        val DARK = booleanPreferencesKey("dark_mode")
    }

    val userNameFlow: Flow<String> = dataStore.data.map { it[Keys.NAME] ?: "" }
    val darkModeFlow: Flow<Boolean> = dataStore.data.map { it[Keys.DARK] ?: false }

    suspend fun setUserName(name: String) {
        dataStore.edit { it[Keys.NAME] = name.trim() }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[Keys.DARK] = enabled }
    }

    suspend fun logout() {
        dataStore.edit { it[Keys.NAME] = "" }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: AppViewModel = viewModel()
            val name by vm.userNameFlow.collectAsState(initial = "")
            val dark by vm.darkModeFlow.collectAsState(initial = false)

            MaterialTheme(
                colorScheme = if (dark) darkColorScheme() else lightColorScheme()
            ) {
                Surface(Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    AppNavHost(nav, vm, name)
                }
            }
        }
    }
}

@Composable
fun AppNavHost(nav: NavHostController, vm: AppViewModel, currentName: String) {
    NavHost(navController = nav, startDestination = "splash") {
        composable("splash") {
            LaunchedEffect(currentName) {
                if (currentName.isBlank()) {
                    nav.navigate("login") {
                        popUpTo("splash") { inclusive = true }
                    }
                } else {
                    nav.navigate("welcome") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        composable("login") {
            LoginScreen(
                onLogin = { typedName ->
                    val scope = rememberCoroutineScope()
                    scope.launch {
                        vm.setUserName(typedName)
                    }
                    nav.navigate("welcome") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }
        composable("welcome") {
            val name by vm.userNameFlow.collectAsState(initial = "")
            WelcomeScreen(
                name = name,
                onOpenSettings = { nav.navigate("settings") },
                onLogout = {
                    val scope = rememberCoroutineScope()
                    scope.launch {
                        vm.logout()
                    }
                    nav.navigate("login") {
                        popUpTo("welcome") { inclusive = true }
                    }
                }
            )
        }
        composable("settings") {
            val name by vm.userNameFlow.collectAsState(initial = "")
            val dark by vm.darkModeFlow.collectAsState(initial = false)

            SettingsScreen(
                currentName = name,
                isDarkMode = dark,
                onSaveName = { newName ->
                    val scope = rememberCoroutineScope()
                    scope.launch { vm.setUserName(newName) }
                },
                onToggleDark = { enabled ->
                    val scope = rememberCoroutineScope()
                    scope.launch { vm.setDarkMode(enabled) }
                },
                onBack = { nav.popBackStack() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLogin: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("Login") }) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Seu nome") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (name.isNotBlank()) onLogin(name)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (name.isNotBlank()) onLogin(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Entrar")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeScreen(
    name: String,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Boas-vindas") },
                actions = {
                    TextButton(onClick = onOpenSettings) { Text("Config.") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Olá, $name!", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onOpenSettings) { Text("Abrir Configurações") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onLogout) { Text("Sair") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentName: String,
    isDarkMode: Boolean,
    onSaveName: (String) -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    var dark by remember(isDarkMode) { mutableStateOf(isDarkMode) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Configurações") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Voltar") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            Text("Preferências", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Seu nome") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Modo escuro", modifier = Modifier.weight(1f))
                Switch(checked = dark, onCheckedChange = { dark = it; onToggleDark(it) })
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onSaveName(name); onBack() },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Salvar")
            }
        }
    }
}
