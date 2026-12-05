package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppUserPreferences
import com.example.data.local.ControlElementEntity
import com.example.data.local.ControllerProfileEntity
import com.example.data.local.ControllerRepository
import com.example.data.local.DefaultProfilePresets
import com.example.data.local.PlayTogetherDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProfileWithElements
import com.example.data.model.CompatibilityCheckItem
import com.example.data.model.ConnectionAvailability
import com.example.data.model.ControllerInputState
import com.example.data.model.DiagnosticLogEntry
import com.example.data.model.DiscoveredNetworkEndpoint
import com.example.data.model.TransportConnectionState
import com.example.data.model.WifiCompanionProtocol
import com.example.transport.TransportCoordinator
import com.example.transport.bluetooth.BluetoothHardwareStatus
import com.example.transport.bluetooth.BondedBluetoothPeer
import com.example.transport.wifi.TvRemoteKey
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayTogetherViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PlayTogetherDatabase.getInstance(application)
    private val controllerRepository = ControllerRepository(database.controllerProfileDao())
    private val preferencesRepository = PreferencesRepository(application)
    val transport = TransportCoordinator(application)

    val userPreferences: StateFlow<AppUserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppUserPreferences())

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    val allProfiles: StateFlow<List<ProfileWithElements>> = controllerRepository.allProfiles
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeProfile: StateFlow<ProfileWithElements?> = controllerRepository.activeProfile
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val bluetoothHardware: StateFlow<BluetoothHardwareStatus> = transport.bluetoothHardware
    val bluetoothState: StateFlow<TransportConnectionState> = transport.bluetoothState
    val companionState: StateFlow<TransportConnectionState> = transport.companionState
    val bridgeState: StateFlow<TransportConnectionState> = transport.bridgeState
    val tvRemoteState: StateFlow<TransportConnectionState> = transport.tvRemoteState
    val activeWifiState: StateFlow<TransportConnectionState> = transport.activeWifiState
    val activeTransportState: StateFlow<TransportConnectionState> = transport.activeTransportState

    val discoveredCompanionEndpoints: StateFlow<List<DiscoveredNetworkEndpoint>> =
        transport.wifiCompanion.discoveredEndpoints
    val isCompanionScanning: StateFlow<Boolean> = transport.wifiCompanion.isScanning

    val browserBridgeUrl: StateFlow<String?> = transport.browserBridge.hostedUrl
    val browserBridgeClients: StateFlow<Int> = transport.browserBridge.connectedClients

    val discoveredTvRemotes: StateFlow<List<DiscoveredNetworkEndpoint>> =
        transport.tvRemote.discoveredTvs
    val isTvRemoteScanning: StateFlow<Boolean> = transport.tvRemote.isScanning

    val diagnosticLogs: StateFlow<List<DiagnosticLogEntry>> = transport.diagnosticLogs
    val lastEncodedHex: StateFlow<String> = transport.lastEncodedHex
    val lastInputState: StateFlow<ControllerInputState> = transport.lastInputState

    private val _compatibilityReport = MutableStateFlow<List<CompatibilityCheckItem>>(emptyList())
    val compatibilityReport: StateFlow<List<CompatibilityCheckItem>> = _compatibilityReport.asStateFlow()

    val bluetoothAvailability: StateFlow<ConnectionAvailability> = combine(
        bluetoothHardware,
        bluetoothState
    ) { _, _ ->
        transport.bluetoothAvailability()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ConnectionAvailability.CHECKING)

    val wifiAvailability: StateFlow<ConnectionAvailability> = activeWifiState.combine(
        bluetoothHardware
    ) { _, _ ->
        transport.wifiAvailability()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ConnectionAvailability.NOT_CONNECTED)

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect {
                if (!_preferencesLoaded.value) {
                    _preferencesLoaded.value = true
                }
            }
        }
        viewModelScope.launch {
            controllerRepository.ensureSeeded()
            refreshCompatibility()
            val hw = bluetoothHardware.value
            if (hw.isApiSupported && hw.hasHardware && hw.hasPermissions && hw.isEnabled) {
                transport.bluetoothEngine.probeAndEnableHidProfile()
                refreshCompatibility()
            }
        }
    }

    fun refreshCompatibility() {
        _compatibilityReport.value = transport.refreshEnvironment()
    }

    fun probeBluetoothHid() {
        transport.bluetoothEngine.probeAndEnableHidProfile()
        refreshCompatibility()
    }

    fun connectBondedBluetooth(peer: BondedBluetoothPeer) {
        transport.connectBondedBluetooth(peer)
    }

    fun disconnectBluetooth() {
        transport.bluetoothEngine.disconnect()
        refreshCompatibility()
    }

    fun scanWifiCompanion() = transport.wifiCompanion.startDiscovery()
    fun stopWifiCompanionScan() = transport.wifiCompanion.stopDiscovery()

    fun connectWifiCompanion(host: String, port: Int, protocol: WifiCompanionProtocol) {
        viewModelScope.launch {
            preferencesRepository.saveCompanionEndpoint(host, port, protocol)
        }
        transport.connectCompanion(host, port, protocol)
    }

    fun disconnectWifiCompanion() {
        transport.wifiCompanion.disconnect()
        refreshCompatibility()
    }

    fun startBrowserBridge() {
        transport.startBrowserBridge()
        refreshCompatibility()
    }

    fun stopBrowserBridge() {
        transport.browserBridge.stopServer()
        refreshCompatibility()
    }

    fun scanTvRemotes() = transport.tvRemote.startDiscovery()
    fun stopTvRemoteScan() = transport.tvRemote.stopDiscovery()

    fun connectTvRemote(host: String, name: String) {
        viewModelScope.launch {
            preferencesRepository.saveLastTvRemoteHost(host)
        }
        transport.connectTvRemote(host, name)
    }

    fun submitTvRemotePin(pin: String) {
        transport.tvRemote.submitPairingPin(pin)
    }

    fun sendTvRemoteKey(key: TvRemoteKey) {
        transport.tvRemote.sendKey(key)
    }

    fun disconnectTvRemote() {
        transport.tvRemote.disconnect()
        refreshCompatibility()
    }

    fun disconnectAll() {
        transport.disconnectAll(userPreferences.value.preferredPlayerSlot)
        refreshCompatibility()
    }

    fun submitControllerInput(input: ControllerInputState) {
        val profile = activeProfile.value?.profile ?: DefaultProfilePresets.defaultDualStickProfile()
        transport.submitInput(
            input = input,
            playerSlot = userPreferences.value.preferredPlayerSlot,
            deadZonePercent = profile.deadZonePercent,
            sensitivity = profile.joystickSensitivity
        )
    }

    fun flushNeutralControllerState() {
        transport.flushNeutralState(userPreferences.value.preferredPlayerSlot)
    }

    fun setActiveProfile(profileId: Long) {
        viewModelScope.launch {
            controllerRepository.setActiveProfile(profileId)
        }
    }

    fun saveCustomLayout(profile: ControllerProfileEntity, elements: List<ControlElementEntity>) {
        viewModelScope.launch {
            controllerRepository.saveProfile(profile, elements)
        }
    }

    fun createProfileCopy(name: String, source: ProfileWithElements) {
        viewModelScope.launch {
            controllerRepository.createCustomProfileFrom(name, source)
        }
    }

    fun restoreDefaultLayout(profile: ControllerProfileEntity) {
        viewModelScope.launch {
            controllerRepository.restoreDefaultLayout(profile)
        }
    }

    fun deleteCustomProfile(profileId: Long) {
        viewModelScope.launch {
            controllerRepository.deleteCustomProfile(profileId)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoReconnect(enabled) }
    }

    fun setLockLandscapeInController(locked: Boolean) {
        viewModelScope.launch { preferencesRepository.setLockLandscapeInController(locked) }
    }

    fun setPreferredPlayerSlot(slot: Int) {
        viewModelScope.launch { preferencesRepository.setPreferredPlayerSlot(slot) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingCompleted(true) }
    }

    override fun onCleared() {
        transport.release()
        super.onCleared()
    }
}
