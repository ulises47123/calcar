package com.calcar.app

import android.os.Bundle
import android.os.Process
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // La pantalla no entra en reposo mientras la app está abierta
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = salir()
        })
        setContent {
            CalcarTheme {
                CalcarApp(onSalir = ::salir)
            }
        }
    }

    /** Cierra la app y la quita de recientes. */
    private fun salir() = finishAndRemoveTask()

    override fun onDestroy() {
        super.onDestroy()
        // Al cerrar, el proceso muere: no queda nada corriendo en segundo plano
        if (isFinishing) Process.killProcess(Process.myPid())
    }
}
