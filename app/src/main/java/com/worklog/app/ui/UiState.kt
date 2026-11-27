package com.worklog.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

data class LoadState<T>(val value: T? = null, val loading: Boolean = true, val error: String? = null)

fun <T> Flow<T>.asLoadState(message: String): Flow<LoadState<T>> = map { LoadState(value = it, loading = false) }
    .onStart { emit(LoadState()) }
    .catch { emit(LoadState(loading = false, error = message)) }

inline fun <reified T : ViewModel> modelFactory(crossinline create: (SavedStateHandle) -> T) = viewModelFactory {
    initializer { create(createSavedStateHandle()) }
}

