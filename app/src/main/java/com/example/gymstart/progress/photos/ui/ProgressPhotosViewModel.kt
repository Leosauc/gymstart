package com.example.gymstart.progress.photos.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.progress.photos.data.ProgressPhotoEntity
import com.example.gymstart.progress.photos.data.ProgressPhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** Compartido por la galería y la pantalla de la cámara. */
@HiltViewModel
class ProgressPhotosViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val repository: ProgressPhotoRepository,
) : ViewModel() {

    private val user = authRepository.currentUserNow()
    private val uid = user?.uid ?: AuthRepository.GUEST_UID
    val isGuest = user?.isGuest ?: true

    val photos: StateFlow<List<ProgressPhotoEntity>> = repository.observe(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    fun fileFor(photo: ProgressPhotoEntity): File = repository.fileFor(photo)

    fun save(bitmap: Bitmap, rotationDegrees: Int, onDone: () -> Unit) {
        _saving.value = true
        viewModelScope.launch {
            try {
                repository.save(uid, bitmap, rotationDegrees)
                onDone()
            } finally {
                _saving.value = false
            }
        }
    }

    fun delete(photo: ProgressPhotoEntity) {
        viewModelScope.launch { repository.delete(photo) }
    }
}
