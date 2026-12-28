package com.example.media

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioRouteDevice(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val isBluetooth: Boolean,
    val isWired: Boolean,
    val isActive: Boolean,
    val supportsHiRes: Boolean,
    val batteryPercent: Int? = null
)

data class AudioOutputState(
    val devices: List<AudioRouteDevice> = emptyList(),
    val activeDevice: AudioRouteDevice? = null,
    val bluetoothConnected: Boolean = false,
    val bluetoothPermissionGranted: Boolean = true,
    val activeBluetoothBatteryPercent: Int? = null
)

class AudioOutputManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val btBatteryByAddress = mutableMapOf<String, Int>()
    private val btBatteryByName = mutableMapOf<String, Int>()
    private var a2dpProxy: BluetoothProfile? = null
    private var headsetProxy: BluetoothProfile? = null
    private var proxiesRequested = false

    private val _outputState = MutableStateFlow(AudioOutputState())
    val outputState: StateFlow<AudioOutputState> = _outputState.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null && level in 0..100) {
                        runCatching {
                            device.address?.let { btBatteryByAddress[it] = level }
                            if (hasBluetoothPermission()) {
                                @SuppressLint("MissingPermission")
                                val name = device.name?.trim()
                                if (!name.isNullOrBlank()) btBatteryByName[name] = level
                            }
                        }
                    }
                    refreshDevices()
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED -> {
                    refreshDevices()
                }
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy
                BluetoothProfile.HEADSET -> headsetProxy = proxy
            }
            refreshDevices()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            refreshDevices()
        }
    }

    init {
        runCatching {
            audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        ensureBluetoothProxiesIfPermitted()
        refreshDevices()
    }

    private fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun ensureBluetoothProxiesIfPermitted() {
        if (proxiesRequested || !hasBluetoothPermission()) return
        val adapter = bluetoothAdapter ?: return
        proxiesRequested = true
        runCatching { adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.A2DP) }
        runCatching { adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HEADSET) }
    }

    @SuppressLint("MissingPermission")
    private fun queryBluetoothBatteryMap(btPermGranted: Boolean): Pair<Map<String, Int>, Int?> {
        if (!btPermGranted) return emptyMap<String, Int>() to null
        val adapter = bluetoothAdapter ?: return emptyMap<String, Int>() to null
        ensureBluetoothProxiesIfPermitted()

        val nameToBattery = mutableMapOf<String, Int>()
        nameToBattery.putAll(btBatteryByName)

        var fallbackConnectedBattery: Int? = null
        val connectedDevices = mutableListOf<BluetoothDevice>()

        runCatching { a2dpProxy?.connectedDevices?.let { connectedDevices.addAll(it) } }
        runCatching { headsetProxy?.connectedDevices?.let { connectedDevices.addAll(it) } }
        runCatching {
            adapter.bondedDevices?.forEach { dev ->
                if (isDeviceConnected(dev)) {
                    connectedDevices.add(dev)
                }
            }
        }

        for (device in connectedDevices.distinctBy { it.address }) {
            val reflectedLevel = readBatteryLevel(device)
            val cachedLevel = btBatteryByAddress[device.address]
            val effectiveLevel = when {
                reflectedLevel in 0..100 -> reflectedLevel
                cachedLevel != null && cachedLevel in 0..100 -> cachedLevel
                else -> null
            }
            if (effectiveLevel != null) {
                btBatteryByAddress[device.address] = effectiveLevel
                val devName = runCatching { device.name?.trim() }.getOrNull()
                if (!devName.isNullOrBlank()) {
                    btBatteryByName[devName] = effectiveLevel
                    nameToBattery[devName] = effectiveLevel
                }
                if (fallbackConnectedBattery == null) {
                    fallbackConnectedBattery = effectiveLevel
                }
            }
        }

        return nameToBattery to fallbackConnectedBattery
    }

    private fun readBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("isConnected")
            (method.invoke(device) as? Boolean) ?: false
        }.getOrDefault(false)
    }

    fun refreshDevices() {
        val btPermGranted = hasBluetoothPermission()
        val (btBatteryMap, fallbackBattery) = queryBluetoothBatteryMap(btPermGranted)

        val rawOutputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: emptyArray()
        val mapped = rawOutputs.mapNotNull { info ->
            when (info.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
                    val name = safeDeviceName(info, "Bluetooth Audio (A2DP)")
                    AudioRouteDevice(
                        id = info.id,
                        name = name,
                        typeLabel = "Bluetooth A2DP",
                        isBluetooth = true,
                        isWired = false,
                        isActive = true,
                        supportsHiRes = true,
                        batteryPercent = matchBattery(name, btBatteryMap, fallbackBattery)
                    )
                }
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                    val name = safeDeviceName(info, "LE Audio Headset")
                    AudioRouteDevice(
                        id = info.id,
                        name = name,
                        typeLabel = "Bluetooth LE Audio",
                        isBluetooth = true,
                        isWired = false,
                        isActive = true,
                        supportsHiRes = true,
                        batteryPercent = matchBattery(name, btBatteryMap, fallbackBattery)
                    )
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioRouteDevice(
                    id = info.id,
                    name = safeDeviceName(info, "Wired Headphones"),
                    typeLabel = "3.5mm Analog",
                    isBluetooth = false,
                    isWired = true,
                    isActive = true,
                    supportsHiRes = true
                )
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> AudioRouteDevice(
                    id = info.id,
                    name = safeDeviceName(info, "USB-C DAC Audio"),
                    typeLabel = "USB Lossless DAC",
                    isBluetooth = false,
                    isWired = true,
                    isActive = true,
                    supportsHiRes = true
                )
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioRouteDevice(
                    id = info.id,
                    name = "Phone Speaker",
                    typeLabel = "Built-in Stereo",
                    isBluetooth = false,
                    isWired = false,
                    isActive = false,
                    supportsHiRes = false
                )
                else -> null
            }
        }.distinctBy { "${it.name}_${it.typeLabel}" }

        // Determine primary active route: Bluetooth > Wired/USB > Phone Speaker
        val primary = mapped.firstOrNull { it.isBluetooth }
            ?: mapped.firstOrNull { it.isWired }
            ?: mapped.firstOrNull()

        val normalized = mapped.map { device ->
            device.copy(isActive = primary?.id == device.id)
        }

        val activeDevice = normalized.firstOrNull { it.isActive }
        val activeBtBattery = if (activeDevice?.isBluetooth == true) {
            activeDevice.batteryPercent ?: fallbackBattery
        } else {
            normalized.firstOrNull { it.isBluetooth }?.batteryPercent ?: fallbackBattery
        }

        _outputState.value = AudioOutputState(
            devices = normalized,
            activeDevice = activeDevice,
            bluetoothConnected = normalized.any { it.isBluetooth },
            bluetoothPermissionGranted = btPermGranted,
            activeBluetoothBatteryPercent = activeBtBattery
        )
    }

    private fun matchBattery(
        deviceName: String,
        btBatteryMap: Map<String, Int>,
        fallbackBattery: Int?
    ): Int? {
        btBatteryMap[deviceName]?.let { return it }
        btBatteryMap.entries.firstOrNull { (k, _) ->
            k.equals(deviceName, ignoreCase = true) ||
                deviceName.contains(k, ignoreCase = true) ||
                k.contains(deviceName, ignoreCase = true)
        }?.let { return it.value }
        return fallbackBattery
    }

    fun openBluetoothSettings(context: Context) {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openMediaOutputSwitcher(context: Context) {
        val mediaOutputIntent = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
            setPackage("com.android.systemui")
            putExtra("package_name", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(mediaOutputIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            openBluetoothSettings(context)
        }
    }

    private fun safeDeviceName(info: AudioDeviceInfo, fallback: String): String {
        val product = info.productName?.toString()?.trim()
        return if (!product.isNullOrBlank()) product else fallback
    }

    fun release() {
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        runCatching { appContext.unregisterReceiver(bluetoothReceiver) }
        runCatching { a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) } }
        runCatching { headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) } }
        a2dpProxy = null
        headsetProxy = null
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
