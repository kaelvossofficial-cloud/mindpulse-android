package com.mindpulse.app.ui.screens.permissions

import android.content.Context
import androidx.lifecycle.ViewModel
import com.mindpulse.app.service.PermissionSnapshot
import com.mindpulse.app.service.PermissionStatusChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _permissions = MutableStateFlow(PermissionStatusChecker.inspect(context))
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    fun refresh() {
        _permissions.value = PermissionStatusChecker.inspect(context)
    }
}
