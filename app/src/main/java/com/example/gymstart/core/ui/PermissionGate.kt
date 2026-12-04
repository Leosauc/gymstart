package com.example.gymstart.core.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Muestra [content] solo si [permission] está concedido.
 * - Lo pide al entrar.
 * - Si el usuario lo niega, explica para qué sirve ([rationale]) y deja volver a pedirlo.
 * - Si lo negó de forma permanente (Android ya no muestra el diálogo), ofrece abrir los ajustes de la app.
 * - Al volver de los ajustes lo revisa de nuevo, sin reiniciar la pantalla.
 */
@Composable
fun PermissionGate(
    permission: String,
    rationale: String,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun granted() = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var hasPermission by rememberSaveable { mutableStateOf(granted()) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasPermission = ok
        // Tras negar, si Android ya no mostraría la explicación es que marcó "No volver a preguntar"
        // (o lo negó dos veces): el diálogo ya no aparecerá y solo queda ir a Ajustes.
        permanentlyDenied = !ok && activity?.shouldShowRequestPermissionRationale(permission) == false
    }

    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(permission) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (granted()) {
            hasPermission = true
            permanentlyDenied = false
        }
    }

    if (hasPermission) {
        content()
        return
    }

    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(rationale, textAlign = TextAlign.Center)
            if (permanentlyDenied) {
                Text(
                    "Negaste el permiso. Para activarlo entra a Ajustes > Permisos.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text("Abrir ajustes") }
            } else {
                Button(onClick = { launcher.launch(permission) }) { Text("Dar permiso") }
            }
        }
    }
}
