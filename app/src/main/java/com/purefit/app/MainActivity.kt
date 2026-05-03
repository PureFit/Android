package com.purefit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.purefit.app.data.api.ApiClient
import com.purefit.app.navigation.NavGraph
import com.purefit.app.ui.theme.PureFitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            PureFitTheme {
                NavGraph()
            }
        }
    }
}
