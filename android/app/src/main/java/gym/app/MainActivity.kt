package gym.app

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: AppVm by viewModels()
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private var locked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The rest timer's lock-screen countdown is a notification, so it needs this once.
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (savedInstanceState == null) vm.handleIntent(intent)
        val km = getSystemService(KeyguardManager::class.java)
        setContent {
            vm.tick
            // Mid-workout the app shows over the lock screen (a big countdown only); logging waits for unlock.
            val active = vm.workout?.let { it.phase != Phase.DONE } == true
            LaunchedEffect(active) { setShowWhenLocked(active) }
            LaunchedEffect(Unit) { while (true) { locked = km.isKeyguardLocked; delay(300) } }
            App(vm, locked) { km.requestDismissKeyguard(this@MainActivity, null) }
        }
    }

    override fun onResume() {
        super.onResume()
        locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.handleIntent(intent)
    }
}
