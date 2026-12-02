package com.example.gymstart.auth.data

import android.content.Context
import android.annotation.SuppressLint
import androidx.core.content.edit
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.GoogleAuthProvider
import com.example.gymstart.core.util.Result
import com.example.gymstart.core.util.resultOf
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Usuario actual. En modo invitado todo queda solo en el teléfono y no se sincroniza. */
data class AppUser(val uid: String, val email: String?, val isGuest: Boolean)

@Singleton
class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    @ApplicationContext private val appContext: Context,
) {
    private val prefs = appContext.getSharedPreferences("auth", Context.MODE_PRIVATE)
    private val credentialManager = CredentialManager.create(appContext)
    private val guestMode = MutableStateFlow(prefs.getBoolean(KEY_GUEST, false))

    private val firebaseUser: Flow<AppUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.let { AppUser(it.uid, it.email, isGuest = false) })
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val currentUser: Flow<AppUser?> = combine(firebaseUser, guestMode) { user, guest ->
        user ?: if (guest) GUEST else null
    }

    fun currentUserNow(): AppUser? =
        auth.currentUser?.let { AppUser(it.uid, it.email, false) } ?: if (guestMode.value) GUEST else null

    suspend fun signIn(email: String, password: String): Result<Unit> = resultOf {
        auth.signInWithEmailAndPassword(email, password).await()
        setGuest(false)
    }

    suspend fun register(email: String, password: String): Result<Unit> = resultOf {
        auth.createUserWithEmailAndPassword(email, password).await()
        setGuest(false)
    }

    /**
     * Inicio de sesión con Google usando Credential Manager.
     *
     * @param activityContext debe ser el contexto de una Activity: Credential Manager muestra
     *  la hoja de selección de cuenta encima de ella.
     * @return Success, Error con mensaje, o Success también si el usuario cancela (no es un error).
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<Unit> {
        val clientId = webClientId()
            ?: return Result.Error(
                "Falta configurar Google en Firebase: activa el proveedor Google, agrega la huella SHA-1 " +
                    "y vuelve a descargar google-services.json."
            )
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()

        return try {
            val credential = credentialManager.getCredential(activityContext, request).credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.Error("Tipo de credencial no reconocido")
            }
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            setGuest(false)
            Result.Success(Unit)
        } catch (e: GetCredentialCancellationException) {
            Result.Success(Unit) // El usuario cerró la hoja: no mostramos error.
        } catch (e: NoCredentialException) {
            Result.Error("No hay cuentas de Google en este teléfono.")
        } catch (e: GoogleIdTokenParsingException) {
            Result.Error("No se pudo leer la cuenta de Google.", e)
        } catch (e: GetCredentialException) {
            Result.Error(e.message ?: "Error al iniciar sesión con Google", e)
        } catch (e: Exception) {
            Result.Error(e.message ?: "Error al iniciar sesión con Google", e)
        }
    }

    /**
     * El plugin de google-services genera `R.string.default_web_client_id` solo cuando el proveedor
     * Google está activo en Firebase. Lo buscamos por nombre para que el proyecto compile aunque aún no exista.
     */
    @SuppressLint("DiscouragedApi")
    private fun webClientId(): String? {
        val id = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        return if (id == 0) null else appContext.getString(id)
    }

    fun continueAsGuest() = setGuest(true)

    suspend fun signOut() {
        auth.signOut()
        setGuest(false)
        // Olvida la cuenta elegida para que la próxima vez se pueda escoger otra.
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
    }

    private fun setGuest(value: Boolean) {
        prefs.edit { putBoolean(KEY_GUEST, value) }
        guestMode.value = value
    }

    companion object {
        private const val KEY_GUEST = "guest_mode"
        const val GUEST_UID = "local_guest"
        val GUEST = AppUser(GUEST_UID, null, isGuest = true)
    }
}
