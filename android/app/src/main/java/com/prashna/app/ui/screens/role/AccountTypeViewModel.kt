package com.prashna.app.ui.screens.role

import androidx.lifecycle.ViewModel
import com.prashna.app.domain.model.AccountType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class AccountTypeViewModel @Inject constructor() : ViewModel() {
    private val _selectedType = MutableStateFlow(AccountType.STUDENT)
    val selectedType: StateFlow<AccountType> = _selectedType.asStateFlow()

    fun selectType(type: AccountType) {
        _selectedType.value = type
    }
}
