package com.cursokotlin.contactos_app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cursokotlin.contactos_app.data.local.AppDatabase
import com.cursokotlin.contactos_app.data.repository.ContactRepository
import com.cursokotlin.contactos_app.ui.ContactViewModel
import com.cursokotlin.contactos_app.ui.ContactViewModelFactory
import com.cursokotlin.contactos_app.ui.screens.PantallaDetalleContacto
import com.cursokotlin.contactos_app.ui.screens.PantallaRegistroContacto
import com.cursokotlin.contactos_app.ui.screens.PantallaDeContactos
import com.cursokotlin.contactos_app.ui.screens.PantallaFavoritos
import com.cursokotlin.contactos_app.ui.screens.PantallaDeBienvenida
import com.cursokotlin.contactos_app.ui.theme.Contactos_appTheme

class MainActivity : ComponentActivity() {

    // Base de datos Room local
    private val database by lazy { AppDatabase.getDatabase(this) }

    // Repositorio — ahora recibe también syncActionDao para la cola
    private val repository by lazy {
        ContactRepository(
            contactDao     = database.contactDao(),
            syncActionDao  = database.syncActionDao(),
            context        = applicationContext
        )
    }

    // ViewModel — ahora recibe context para el NetworkMonitor y SyncScheduler
    private val viewModel: ContactViewModel by viewModels {
        ContactViewModelFactory(repository, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Contactos_appTheme {
                ContactAppNavigation(viewModel)
            }
        }
    }
}

/**
 * Mapa de navegación de la app.
 * Define las rutas y a qué pantalla ir cuando el usuario navega.
 */
@Composable
fun ContactAppNavigation(viewModel: ContactViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "splash") {

        // Pantalla de bienvenida / splash
        composable("splash") {
            PantallaDeBienvenida(onAnimationFinished = {
                navController.navigate("contact_list") {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }

        // Lista principal de contactos
        composable("contact_list") {
            PantallaDeContactos(
                viewModel        = viewModel,
                onContactClick   = { id -> navController.navigate("contact_detail/$id") },
                onAddContactClick = { navController.navigate("contact_form/-1") },
                onFavoritesClick  = { navController.navigate("favorites") }
            )
        }

        // Contactos favoritos
        composable("favorites") {
            PantallaFavoritos(
                viewModel      = viewModel,
                onContactClick = { id -> navController.navigate("contact_detail/$id") },
                onBack         = { navController.popBackStack() },
                onContactsClick = {
                    navController.navigate("contact_list") {
                        popUpTo("contact_list") { inclusive = true }
                    }
                }
            )
        }

        // Detalle de un contacto
        composable(
            route     = "contact_detail/{contactId}",
            arguments = listOf(navArgument("contactId") { type = NavType.LongType })
        ) { backStackEntry ->
            val contactId = backStackEntry.arguments?.getLong("contactId") ?: return@composable
            PantallaDetalleContacto(
                viewModel = viewModel,
                contactId = contactId,
                onBack    = { navController.popBackStack() },
                onEdit    = { id -> navController.navigate("contact_form/$id") }
            )
        }

        // Formulario de registro o edición de contacto
        composable(
            route     = "contact_form/{contactId}",
            arguments = listOf(navArgument("contactId") { type = NavType.LongType })
        ) { backStackEntry ->
            val contactId = backStackEntry.arguments?.getLong("contactId") ?: -1L
            PantallaRegistroContacto(
                viewModel = viewModel,
                contactId = if (contactId == -1L) null else contactId,
                onBack    = { navController.popBackStack() }
            )
        }
    }
}
