package com.easatsara.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable

class MainActivity : ComponentActivity() {
    private val vm: AppVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EasaTheme { Root(vm) } }
    }
}

@Composable
fun Root(vm: AppVM) {
    if (vm.uid == null) {
        AuthScreen(vm)
        return
    }
    BackHandler(enabled = vm.stack.isNotEmpty()) { vm.pop() }
    when (val s = vm.stack.lastOrNull()) {
        null -> TabsScreen(vm)
        is Screen.ModuleList -> ListScreen(vm, s.moduleId)
        is Screen.Form -> FormScreen(vm, s)
        is Screen.Chart -> ChartScreen(vm, s.moduleId)
    }
}
