package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment

import com.google.firebase.FirebaseOptions

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    
    var isFirebaseInitialized = false
    try {
        if (FirebaseApp.getApps(this).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApiKey("AIzaSyDCmJLzBeAwY9RkKO7jTHo3BHxsPGvfmAU")
                .setApplicationId("1:632902081606:web:84c78f0bb2911683e3be47")
                .setProjectId("whatsapp-6649f")
                .setStorageBucket("whatsapp-6649f.firebasestorage.app")
                .build()
            FirebaseApp.initializeApp(this, options)
        }
        isFirebaseInitialized = true
    } catch (e: Exception) {
        e.printStackTrace()
        isFirebaseInitialized = false
    }

    val sharedPrefs = getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)

    setContent {
      var isDarkMode by remember { mutableStateOf(sharedPrefs.getBoolean("dark_mode", false)) }

      MyApplicationTheme(darkTheme = isDarkMode) {
        if (!isFirebaseInitialized) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Firebase not initialized. Please add google-services.json to the app/ folder.",
                    modifier = Modifier.padding(16.dp)
                )
            }
            return@MyApplicationTheme
        }

        val navController = rememberNavController()
        val auth = FirebaseAuth.getInstance()
        val startDest = if (auth.currentUser != null) "home" else "login"
        
        NavHost(navController = navController, startDestination = startDest) {
            composable("login") {
                LoginScreen(
                    onLoginSuccess = {
                        navController.navigate("home") {
                            popUpTo("login") { inclusive = true }
                        }
                    },
                    onNavigateToSignUp = {
                        navController.navigate("signup")
                    }
                )
            }
            composable("signup") {
                SignUpScreen(
                    onSignUpSuccess = {
                        navController.navigate("home") {
                            popUpTo("signup") { inclusive = true }
                            popUpTo("login") { inclusive = true }
                        }
                    },
                    onNavigateToLogin = {
                        navController.navigateUp()
                    }
                )
            }
            composable("home") {
                HomeScreen(
                    isDarkMode = isDarkMode,
                    onThemeChanged = {
                        isDarkMode = it
                        sharedPrefs.edit().putBoolean("dark_mode", it).apply()
                    },
                    onLogout = {
                        auth.signOut()
                        navController.navigate("login") {
                            popUpTo("home") { inclusive = true }
                        }
                    },
                    onNavigateToChat = { chatId, isGroup ->
                        navController.navigate("chat/$chatId/$isGroup")
                    }
                )
            }
            composable("chat/{chatId}/{isGroup}") { backStackEntry ->
                val chatId = backStackEntry.arguments?.getString("chatId") ?: return@composable
                val isGroup = backStackEntry.arguments?.getString("isGroup")?.toBoolean() ?: false
                com.example.ui.screens.ChatScreen(
                    chatId = chatId,
                    isGroup = isGroup,
                    onNavigateBack = {
                        navController.navigateUp()
                    }
                )
            }
        }
      }
    }
  }
}
