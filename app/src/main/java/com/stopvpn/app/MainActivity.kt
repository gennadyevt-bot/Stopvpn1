package com.stopvpn.app

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var vpnManager: VpnManager
    private lateinit var serverAdapter: ServerAdapter
    private lateinit var btnToggle: Button
    private lateinit var tvStatus: TextView
    private lateinit var ivPower: ImageView
    private lateinit var rvServers: RecyclerView
    private lateinit var tvCurrentServer: TextView

    private var selectedServer: ServerInfo? = null

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selectedServer?.let { connectToServer(it) }
        } else {
            Toast.makeText(this, "Разрешение VPN отклонено", Toast.LENGTH_SHORT).show()
        }
    }

    private val demoServers = listOf(
        ServerInfo(
            id = "nl-ams-01",
            name = "NL-AMS-01",
            country = "Нидерланды, Амстердам",
            flagEmoji = "🇳🇱",
            interfaceAddress = "10.64.0.2/32",
            interfaceDns = "1.1.1.1, 8.8.8.8",
            interfacePrivateKey = "YOUR_PRIVATE_KEY_HERE",
            peerPublicKey = "YOUR_SERVER_PUBLIC_KEY_HERE",
            peerEndpoint = "nl-ams-01.stopvpn.example:51820"
        ),
        ServerInfo(
            id = "de-fra-01",
            name = "DE-FRA-01",
            country = "Германия, Франкфурт",
            flagEmoji = "🇩🇪",
            interfaceAddress = "10.64.0.3/32",
            interfaceDns = "1.1.1.1, 8.8.8.8",
            interfacePrivateKey = "YOUR_PRIVATE_KEY_HERE",
            peerPublicKey = "YOUR_SERVER_PUBLIC_KEY_HERE",
            peerEndpoint = "de-fra-01.stopvpn.example:51820"
        ),
        ServerInfo(
            id = "us-nyc-01",
            name = "US-NYC-01",
            country = "США, Нью-Йорк",
            flagEmoji = "🇺🇸",
            interfaceAddress = "10.64.0.4/32",
            interfaceDns = "1.1.1.1, 8.8.8.8",
            interfacePrivateKey = "YOUR_PRIVATE_KEY_HERE",
            peerPublicKey = "YOUR_SERVER_PUBLIC_KEY_HERE",
            peerEndpoint = "us-nyc-01.stopvpn.example:51820"
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        vpnManager = VpnManager(this)

        btnToggle = findViewById(R.id.btnToggle)
        tvStatus = findViewById(R.id.tvStatus)
        ivPower = findViewById(R.id.ivPower)
        rvServers = findViewById(R.id.rvServers)
        tvCurrentServer = findViewById(R.id.tvCurrentServer)

        setupRecyclerView()
        setupVpnCallbacks()
        updateUiState(VpnStatus.DISCONNECTED)

        btnToggle.setOnClickListener {
            when (vpnManager.getStatus()) {
                VpnStatus.CONNECTED, VpnStatus.CONNECTING -> vpnManager.disconnect()
                else -> {
                    selectedServer?.let { requestVpnPermissionAndConnect(it) }
                        ?: Toast.makeText(this, "Сначала выберите сервер", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupRecyclerView() {
        serverAdapter = ServerAdapter(demoServers) { server ->
            when (vpnManager.getStatus()) {
                VpnStatus.CONNECTED -> {
                    if (vpnManager.getCurrentServer()?.id != server.id) {
                        vpnManager.switchServer(server)
                    }
                }
                VpnStatus.CONNECTING, VpnStatus.SWITCHING -> { }
                else -> {
                    selectedServer = server
                    serverAdapter.setSelectedServer(server.id)
                    requestVpnPermissionAndConnect(server)
                }
            }
        }
        rvServers.layoutManager = LinearLayoutManager(this)
        rvServers.adapter = serverAdapter
    }

    private fun setupVpnCallbacks() {
        vpnManager.onStatusChanged = { status ->
            updateUiState(status)
            serverAdapter.setStatus(status)
        }
        vpnManager.onServerChanged = { server ->
            server?.let {
                tvCurrentServer.text = "Сервер: ${it.flagEmoji} ${it.name}"
                serverAdapter.setSelectedServer(it.id)
            } ?: run {
                tvCurrentServer.text = "Сервер: не выбран"
                serverAdapter.setSelectedServer(null)
            }
        }
    }

    private fun requestVpnPermissionAndConnect(server: ServerInfo) {
        val intent = vpnManager.getPrepareIntent(this)
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            connectToServer(server)
        }
    }

    private fun connectToServer(server: ServerInfo) {
        if (server.interfacePrivateKey == "YOUR_PRIVATE_KEY_HERE" ||
            server.peerPublicKey == "YOUR_SERVER_PUBLIC_KEY_HERE") {
            Toast.makeText(this, "Замени демо-ключи на реальные в MainActivity!", Toast.LENGTH_LONG).show()
            return
        }
        vpnManager.connect(server)
    }

    private fun updateUiState(status: VpnStatus) {
        when (status) {
            VpnStatus.CONNECTED -> {
                btnToggle.text = "ОТКЛЮЧИТЬ"
                btnToggle.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_red_dark))
                tvStatus.text = "VPN активен"
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))
                ivPower.setColorFilter(ContextCompat.getColor(this, android.R.color.holo_green_dark))
            }
            VpnStatus.CONNECTING -> {
                btnToggle.text = "ПОДКЛЮЧЕНИЕ..."
                btnToggle.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
                tvStatus.text = "Подключение к серверу..."
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
            }
            VpnStatus.SWITCHING -> {
                btnToggle.text = "СМЕНА СЕРВЕРА..."
                btnToggle.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
                tvStatus.text = "Смена сервера..."
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
            }
            VpnStatus.DISCONNECTING -> {
                btnToggle.text = "ОТКЛЮЧЕНИЕ..."
                btnToggle.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
                tvStatus.text = "Отключение..."
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark))
            }
            else -> {
                btnToggle.text = "ПОДКЛЮЧИТЬСЯ"
                btnToggle.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_red_dark))
                tvStatus.text = "VPN отключен"
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.darker_gray))
                ivPower.setColorFilter(ContextCompat.getColor(this, android.R.color.darker_gray))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (vpnManager.getStatus() == VpnStatus.CONNECTED) {
            vpnManager.disconnect()
        }
    }
}
