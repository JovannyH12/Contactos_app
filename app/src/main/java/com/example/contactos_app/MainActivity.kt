package com.example.contactos_app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.contactos_app.ui.screens.ContactDetailScreen
import com.example.contactos_app.ui.screens.ContactFormScreen
import com.example.contactos_app.ui.screens.ContactListScreen
import com.example.contactos_app.ui.theme.Contactos_appTheme
import com.example.contactos_app.viewmodel.ContactViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Contactos_appTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val viewModel: ContactViewModel = viewModel()

                    NavHost(
                        navController = navController,
                        startDestination = "list"
                    ) {
                        composable("list") {
                            ContactListScreen(navController, viewModel)
                        }

                        composable(
                            route = "detail/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.IntType })
                        ) { backStack ->
                            val id = backStack.arguments?.getInt("id") ?: 0
                            ContactDetailScreen(navController, viewModel, id)
                        }

                        composable(
                            route = "form?id={id}",
                            arguments = listOf(navArgument("id") { 
                                type = NavType.IntType
                                defaultValue = -1 
                            })
                        ) { backStack ->
                            val id = backStack.arguments?.getInt("id").takeIf { it != -1 }
                            ContactFormScreen(navController, viewModel, id)
                        }
                    }
                }
            }
        }
    }
}
