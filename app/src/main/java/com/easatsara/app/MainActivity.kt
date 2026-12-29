package com.easatsara.app

import android.graphics.Color as AColor
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

class MainActivity : ComponentActivity() {
    private val vm: AppVM by viewModels()
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                getSharedPreferences("easa", MODE_PRIVATE).edit().putString("crash", (todayStr() + " " + t.name + "\n" + sw).take(7000)).commit()
            } catch (x: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }
        if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT))
        setContent {
            val dark = when (vm.themeMode) {
                1 -> false
                2 -> true
                3 -> true
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(dark) {
                this@MainActivity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT)
                    else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                )
                onDispose { }
            }
            EasaTheme(dark, vm.themeMode == 3) { Root(vm) }
        }
    }
}

@Composable
fun Root(vm: AppVM) {
    if (vm.uid == null) {
        AuthScreen(vm)
        return
    }
    BackHandler(enabled = vm.stack.isNotEmpty()) { vm.pop() }
    BackHandler(enabled = vm.stack.isEmpty() && vm.tab != 0) { vm.tab = 0 }
    when (val s = vm.stack.lastOrNull()) {
        null -> TabsScreen(vm)
        is Screen.ModuleList -> when (MODS[s.moduleId]?.special) {
            "recap_eds" -> RecapEdsScreen(vm)
            "komandy" -> KomHomeScreen(vm)
            "eval_eds" -> EvalEdsScreen(vm)
            "finance_dash" -> FinanceDashScreen(vm)
            else -> ListScreen(vm, s.moduleId)
        }
        is Screen.Form -> FormScreen(vm, s)
        is Screen.Chart -> ChartScreen(vm, s.moduleId)
        is Screen.Kom -> KomRouter(vm, s)
        is Screen.Recap -> when (s.kind) {
            "eds" -> RecapEdsScreen(vm)
            "tour" -> RecapTourScreen(vm)
            else -> RecapBapScreen(vm)
        }
    }
}
