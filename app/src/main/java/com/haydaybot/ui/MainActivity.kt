package com.haydaybot.ui

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.method.ScrollingMovementMethod
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.switchmaterial.SwitchMaterial
import com.haydaybot.R
import com.haydaybot.databinding.ActivityMainBinding
import com.haydaybot.service.BotAccessibilityService
import com.haydaybot.service.BotForegroundService
import com.haydaybot.service.ScreenshotService
import com.haydaybot.utils.BotConfig
import com.haydaybot.utils.BotLogger
import com.haydaybot.utils.BotStats
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var screenshotResultCode: Int = -1
    private var screenshotData: Intent? = null
    private var screenshotServiceStarted = false
    private lateinit var switchCrops: SwitchMaterial
    private lateinit var switchAnimals: SwitchMaterial
    private lateinit var switchFactory: SwitchMaterial
    private lateinit var switchOrders: SwitchMaterial
    private lateinit var switchFishing: SwitchMaterial
    private lateinit var switchBoat: SwitchMaterial
    private lateinit var switchSanctuary: SwitchMaterial
    private lateinit var switchMastery: SwitchMaterial
    private lateinit var switchFarmTogether: SwitchMaterial
    private lateinit var switchFarmPass: SwitchMaterial
    private lateinit var switchValleyEvents: SwitchMaterial

    private val screenshotPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            screenshotResultCode = result.resultCode
            screenshotData = result.data
            b.btnScreenshot.backgroundTintList = getColorStateList(android.R.color.holo_green_dark)
            b.btnScreenshot.text = getString(R.string.perm_screenshot_granted)
            addLog(getString(R.string.log_screenshot_granted))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        switchCrops   = b.toggleCrops.switchTask
        switchAnimals = b.toggleAnimals.switchTask
        switchFactory = b.toggleFactory.switchTask
        switchOrders  = b.toggleOrders.switchTask
        switchFishing = b.toggleFishing.switchTask
        switchBoat = b.toggleBoat.switchTask
        switchSanctuary = b.toggleSanctuary.switchTask
        switchMastery = b.toggleMastery.switchTask
        switchFarmTogether = b.toggleFarmTogether.switchTask
        switchFarmPass = b.toggleFarmPass.switchTask
        switchValleyEvents = b.toggleValleyEvents.switchTask

        b.toggleCrops.tvTaskName.setText(R.string.task_crops)
        b.toggleAnimals.tvTaskName.setText(R.string.task_animals)
        b.toggleFactory.tvTaskName.setText(R.string.task_factory)
        b.toggleOrders.tvTaskName.setText(R.string.task_orders)
        b.toggleFishing.tvTaskName.setText(R.string.task_fishing)
        b.toggleBoat.tvTaskName.setText(R.string.task_boat)
        b.toggleSanctuary.tvTaskName.setText(R.string.task_sanctuary)
        b.toggleMastery.tvTaskName.setText(R.string.task_mastery)
        b.toggleFarmTogether.tvTaskName.setText(R.string.task_farm_together)
        b.toggleFarmPass.tvTaskName.setText(R.string.task_farm_pass)
        b.toggleValleyEvents.tvTaskName.setText(R.string.task_valley_events)
        listOf(
            switchFishing, switchBoat, switchSanctuary, switchMastery,
            switchFarmTogether, switchFarmPass, switchValleyEvents
        ).forEach { it.isChecked = false }

        setupButtons()
        observeStats()
        observeLogs()
        b.tvLog.movementMethod = ScrollingMovementMethod()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionButtons()
        refreshStartStopButton()
    }

    private fun setupButtons() {
        b.btnAccessibility.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        b.btnOverlay.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        b.btnScreenshot.setOnClickListener {
            val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenshotPermLauncher.launch(mpm.createScreenCaptureIntent())
        }
        b.btnStartStop.setOnClickListener {
            if (BotAccessibilityService.isRunning) stopBot() else startBot()
        }
    }

    private fun startBot() {
        val svc = BotAccessibilityService.instance ?: run {
            addLog(getString(R.string.error_accessibility_required))
            return
        }
        if (screenshotData == null) {
            addLog(getString(R.string.error_screenshot_required))
            return
        }
        startForegroundService(Intent(this, ScreenshotService::class.java).apply {
            putExtra(ScreenshotService.EXTRA_CODE, screenshotResultCode)
            putExtra(ScreenshotService.EXTRA_DATA, screenshotData)
        })
        screenshotServiceStarted = true
        startForegroundService(Intent(this, BotForegroundService::class.java))
        svc.startBot(BotConfig(
            cropsEnabled = switchCrops.isChecked, animalsEnabled = switchAnimals.isChecked,
            factoryEnabled = switchFactory.isChecked, ordersEnabled = switchOrders.isChecked,
            fishingEnabled = switchFishing.isChecked, boatEnabled = switchBoat.isChecked,
            sanctuaryEnabled = switchSanctuary.isChecked, masteryEnabled = switchMastery.isChecked,
            farmTogetherEnabled = switchFarmTogether.isChecked, farmPassEnabled = switchFarmPass.isChecked,
            valleyEventsEnabled = switchValleyEvents.isChecked
        ))
        refreshStartStopButton(); addLog(getString(R.string.log_bot_started))
    }

    private fun stopBot() {
        BotAccessibilityService.instance?.stopBot()
        stopService(Intent(this, BotForegroundService::class.java))
        stopService(Intent(this, ScreenshotService::class.java))
        screenshotServiceStarted = false
        screenshotData = null
        screenshotResultCode = -1
        b.btnScreenshot.backgroundTintList = getColorStateList(android.R.color.holo_orange_dark)
        b.btnScreenshot.setText(R.string.perm_screenshot)
        refreshStartStopButton(); addLog(getString(R.string.log_bot_stopped))
    }

    private fun observeStats() {
        lifecycleScope.launch { BotStats.harvests.collectLatest { b.tvHarvests.text = it.toString() } }
        lifecycleScope.launch { BotStats.orders.collectLatest { b.tvOrders.text = it.toString() } }
        lifecycleScope.launch { BotStats.produced.collectLatest { b.tvProduced.text = it.toString() } }
        lifecycleScope.launch { BotStats.taskLabel.collectLatest {
            b.tvCurrentTask.text = it
            b.tvStatus.text = if (BotAccessibilityService.isRunning) {
                getString(R.string.status_running_task, it)
            } else {
                getString(R.string.status_idle)
            }
        }}
    }

    private fun observeLogs() {
        lifecycleScope.launch { BotLogger.logFlow.collectLatest { addLog(it) } }
    }

    private fun addLog(line: String) {
        runOnUiThread {
            val lines = b.tvLog.text.toString().split("\n").takeLast(60)
            b.tvLog.text = (lines + line).joinToString("\n")
            val layout = b.tvLog.layout ?: return@runOnUiThread
            val scrollY = layout.getLineTop(b.tvLog.lineCount) - b.tvLog.height
            if (scrollY > 0) b.tvLog.scrollTo(0, scrollY)
        }
    }

    private fun refreshPermissionButtons() {
        if (screenshotServiceStarted &&
            !ScreenshotService.isRunning &&
            !BotAccessibilityService.isRunning
        ) {
            screenshotServiceStarted = false
            screenshotData = null
            screenshotResultCode = -1
        }
        val a = BotAccessibilityService.instance != null
        b.btnAccessibility.backgroundTintList = getColorStateList(if (a) android.R.color.holo_green_dark else android.R.color.holo_orange_dark)
        b.btnAccessibility.setText(if (a) R.string.perm_accessibility_granted else R.string.perm_accessibility)
        val o = Settings.canDrawOverlays(this)
        b.btnOverlay.backgroundTintList = getColorStateList(if (o) android.R.color.holo_green_dark else android.R.color.holo_orange_dark)
        b.btnOverlay.setText(if (o) R.string.perm_overlay_granted else R.string.perm_overlay)
        val s = screenshotData != null
        b.btnScreenshot.backgroundTintList = getColorStateList(if (s) android.R.color.holo_green_dark else android.R.color.holo_orange_dark)
        b.btnScreenshot.setText(if (s) R.string.perm_screenshot_granted else R.string.perm_screenshot)
    }

    private fun refreshStartStopButton() {
        val r = BotAccessibilityService.isRunning
        b.btnStartStop.text = if (r) getString(R.string.btn_stop) else getString(R.string.btn_start)
        b.btnStartStop.backgroundTintList = getColorStateList(if (r) android.R.color.holo_red_dark else android.R.color.holo_green_dark)
        b.tvStatus.text = if (r) getString(R.string.status_running) else getString(R.string.status_idle)
    }
}
