package com.example.transport

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.model.CompatibilityCategory
import com.example.data.model.CompatibilityCheckItem
import com.example.data.model.CompatibilityStatus
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.transport.bluetooth.BluetoothHardwareStatus
import java.net.Inet4Address
import java.net.NetworkInterface

object DeviceCapabilityChecker {

    fun getLocalWifiIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank() && !host.startsWith("169.254.")) {
                            return host
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasLanTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return hasLanTransport && getLocalWifiIpv4Address() != null
    }

    fun buildCompatibilityReport(
        context: Context,
        btStatus: BluetoothHardwareStatus,
        btState: TransportConnectionState,
        wifiState: TransportConnectionState
    ): List<CompatibilityCheckItem> {
        val wifiConnected = isWifiConnected(context)
        val localIp = getLocalWifiIpv4Address()

        val androidVersionStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            CompatibilityStatus.SUPPORTED
        } else {
            CompatibilityStatus.PARTIALLY_SUPPORTED
        }

        val btHardwareStatus = when {
            !btStatus.hasHardware -> CompatibilityStatus.NOT_SUPPORTED
            !btStatus.isEnabled -> CompatibilityStatus.PARTIALLY_SUPPORTED
            else -> CompatibilityStatus.SUPPORTED
        }

        val btPermStatus = if (btStatus.hasPermissions) {
            CompatibilityStatus.SUPPORTED
        } else {
            CompatibilityStatus.NEEDS_MANUAL_TESTING
        }

        val hidStatus = when {
            !btStatus.isApiSupported || !btStatus.hasHardware -> CompatibilityStatus.NOT_SUPPORTED
            btStatus.hidProxyAvailable == true -> CompatibilityStatus.SUPPORTED
            btStatus.hidProxyAvailable == false -> CompatibilityStatus.NOT_SUPPORTED
            else -> CompatibilityStatus.NEEDS_MANUAL_TESTING
        }

        val wifiStatus = if (wifiConnected && localIp != null) {
            CompatibilityStatus.SUPPORTED
        } else {
            CompatibilityStatus.NOT_SUPPORTED
        }

        val btConnected = btState is TransportConnectionState.Connected &&
            btState.transport == TransportType.BLUETOOTH_HID

        val tvRecognitionStatus = when {
            btConnected -> CompatibilityStatus.NEEDS_MANUAL_TESTING
            hidStatus == CompatibilityStatus.NOT_SUPPORTED -> CompatibilityStatus.NOT_SUPPORTED
            else -> CompatibilityStatus.UNKNOWN
        }

        val wifiReceiverStatus = when (wifiState) {
            is TransportConnectionState.Connected -> CompatibilityStatus.SUPPORTED
            is TransportConnectionState.WaitingForPeer -> CompatibilityStatus.PARTIALLY_SUPPORTED
            else -> CompatibilityStatus.UNKNOWN
        }

        return listOf(
            // Phone Checks
            CompatibilityCheckItem(
                id = "phone_android_version",
                category = CompatibilityCategory.PHONE,
                title = "Android Version (API ${Build.VERSION.SDK_INT})",
                status = androidVersionStatus,
                summary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    "Android ${Build.VERSION.RELEASE} supports the Bluetooth HID Device API."
                } else {
                    "Android ${Build.VERSION.RELEASE} predates Android 9 Bluetooth HID Device API. Wi-Fi modes remain available."
                }
            ),
            CompatibilityCheckItem(
                id = "phone_bluetooth_hw",
                category = CompatibilityCategory.PHONE,
                title = "Bluetooth Adapter",
                status = btHardwareStatus,
                summary = when {
                    !btStatus.hasHardware -> "No Bluetooth radio detected on this device."
                    !btStatus.isEnabled -> "Bluetooth hardware present, but currently turned off."
                    else -> "Bluetooth radio is turned on and ready."
                },
                recoveryAction = if (btStatus.hasHardware && !btStatus.isEnabled) "Turn on Bluetooth in system settings." else null
            ),
            CompatibilityCheckItem(
                id = "phone_bluetooth_perm",
                category = CompatibilityCategory.PHONE,
                title = "Bluetooth Permissions",
                status = btPermStatus,
                summary = if (btStatus.hasPermissions) {
                    "Bluetooth Connect and Advertise permissions are granted."
                } else {
                    "Bluetooth permissions have not been granted yet."
                },
                recoveryAction = if (!btStatus.hasPermissions) "Grant Bluetooth permissions when starting Bluetooth Controller mode." else null
            ),
            CompatibilityCheckItem(
                id = "phone_hid_profile",
                category = CompatibilityCategory.PHONE,
                title = "Bluetooth HID Device Profile",
                status = hidStatus,
                summary = when (btStatus.hidProxyAvailable) {
                    true -> if (btStatus.hidRegistered) {
                        "Verified: This phone registered as a standard Bluetooth HID Gamepad."
                    } else {
                        "HID Device proxy is present on this phone."
                    }
                    false -> "Your phone does not support Bluetooth HID Device mode."
                    null -> "Tap 'Run HID Probe' in Diagnostics or Bluetooth Controller to verify firmware support."
                },
                recoveryAction = if (btStatus.hidProxyAvailable == false) {
                    "Your TV may support Bluetooth controllers, but this phone cannot act as one. Use compatible Wi-Fi modes."
                } else null
            ),
            CompatibilityCheckItem(
                id = "phone_wifi",
                category = CompatibilityCategory.PHONE,
                title = "Local Wi-Fi Network",
                status = wifiStatus,
                summary = if (wifiConnected && localIp != null) {
                    "Connected to Wi-Fi ($localIp). Local socket and mDNS discovery available."
                } else {
                    "Phone is not connected to a Wi-Fi LAN."
                },
                recoveryAction = if (!wifiConnected) "Connect your phone and TV to the same Wi-Fi network." else null
            ),

            // TV Checks
            CompatibilityCheckItem(
                id = "tv_os",
                category = CompatibilityCategory.TV,
                title = "Android TV / Google TV Target",
                status = CompatibilityStatus.UNKNOWN,
                summary = "PlayTogether runs only on your phone and cannot inspect TV firmware prior to connection."
            ),
            CompatibilityCheckItem(
                id = "tv_bt_pairing",
                category = CompatibilityCategory.TV,
                title = "TV Bluetooth Gamepad Pairing",
                status = if (hidStatus == CompatibilityStatus.NOT_SUPPORTED) {
                    CompatibilityStatus.NOT_SUPPORTED
                } else if (btConnected) {
                    CompatibilityStatus.SUPPORTED
                } else {
                    CompatibilityStatus.NEEDS_MANUAL_TESTING
                },
                summary = if (btConnected) {
                    "Bluetooth HID link established with TV host."
                } else {
                    "Requires pairing this phone in your TV's Bluetooth Settings -> Pair Accessory."
                }
            ),
            CompatibilityCheckItem(
                id = "tv_recognizes_gamepad",
                category = CompatibilityCategory.TV,
                title = "TV Recognizes Phone as Gamepad",
                status = tvRecognitionStatus,
                summary = if (btConnected) {
                    "Connected over Bluetooth HID. Use D-Pad/A button on TV home screen or Diagnostics Input Tester to confirm TV response."
                } else {
                    "Cannot verify until Bluetooth HID connection is established."
                }
            ),
            CompatibilityCheckItem(
                id = "tv_wifi_interface",
                category = CompatibilityCategory.TV,
                title = "Compatible Wi-Fi Receiving Interface",
                status = wifiReceiverStatus,
                summary = when (wifiState) {
                    is TransportConnectionState.Connected -> wifiState.detail
                    is TransportConnectionState.WaitingForPeer -> "Browser Bridge hosted; waiting for TV browser to open the page."
                    else -> "Wi-Fi controller mode requires a compatible existing TV interface (game network server, TV browser page, or Android TV Remote v2)."
                }
            ),

            // Game Checks
            CompatibilityCheckItem(
                id = "game_gamepad_input",
                category = CompatibilityCategory.GAME,
                title = "Standard Gamepad Input Support",
                status = CompatibilityStatus.NEEDS_MANUAL_TESTING,
                summary = "Even when your TV is connected, each individual game decides whether it accepts standard HID gamepad input."
            ),
            CompatibilityCheckItem(
                id = "game_multiplayer",
                category = CompatibilityCategory.GAME,
                title = "Multiple Controller Support",
                status = CompatibilityStatus.UNKNOWN,
                summary = "Local multiplayer requires both the TV Bluetooth stack and the specific game to support multiple simultaneous controllers."
            ),
            CompatibilityCheckItem(
                id = "game_button_mapping",
                category = CompatibilityCategory.GAME,
                title = "ABXY / Analog Stick Recognition",
                status = CompatibilityStatus.NEEDS_MANUAL_TESTING,
                summary = "Some TV games use only D-Pad + A/Select, while console-style games use dual analog sticks and triggers."
            )
        )
    }
}
