package kr.stonecold.clonemanager

import androidx.compose.runtime.Composable

@Composable
fun AppUpdateEffect() = Unit

@Composable
fun AppUpdateCard(autoCheck: Boolean = true) = Unit

@Composable
fun AppUpdateMenuDialog(visible: Boolean, onDismiss: () -> Unit) = Unit
