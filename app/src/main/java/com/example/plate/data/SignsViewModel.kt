package com.example.plate.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SignsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CollectionRepository(AppDatabase.get(app))

    val query = MutableStateFlow("")
    val results = query.debounce(200).flatMapLatest { repo.search(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pickedIds = repo.pickedIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val pickedSigns = repo.pickedSigns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val likelyDeficiencies = repo.likelyDeficiencies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val history = repo.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggle(signId: String) = viewModelScope.launch {
        if (signId in pickedIds.value) repo.unpick(signId) else repo.pick(signId)
    }

    fun submit() = viewModelScope.launch { repo.submit() }
}
