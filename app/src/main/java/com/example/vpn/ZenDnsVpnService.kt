package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ZenLockApp
import com.example.data.filter.DomainBlockEngine
import com.example.data.local.ProtectionLogEntity
import com.example.data.preferences.ZenSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Split-tunnel DNS-only local VPN service.
 * Only routes virtual DNS IP (10.8.0.1/32) into the tunnel — normal HTTPS, banking app,
 * and video traffic completely bypasses the VPN tunnel for zero latency and full banking compatibility.
 */
class ZenDnsVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private val running = AtomicBoolean(false)

    @Volatile
    private var currentSettings: ZenSettings = ZenSettings()

    @Volatile
    private var currentCustomDomains: Set<String> = emptySet()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val container = (application as ZenLockApp).container
        serviceScope.launch {
            container.preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
            }
        }
        serviceScope.launch {
            container.database.zenLockDao().observeCustomDomains().collectLatest { domains ->
                currentCustomDomains = domains.filter { it.isEnabled }.map { it.domain }.toSet()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpnInternal()
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!running.get()) {
            startVpnTunnel()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopVpnInternal()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpnInternal()
        stopSelf()
        super.onRevoke()
    }

    private fun startVpnTunnel() {
        runCatching {
            val builder = Builder()
                .setSession("ZenLock DNS Shield")
                .addAddress(VIRTUAL_CLIENT_IP, 32)
                .addDnsServer(VIRTUAL_DNS_IP)
                .addRoute(VIRTUAL_DNS_IP, 32)
                .setMtu(1500)
                .addDisallowedApplication(packageName)

            val pfd = builder.establish() ?: return
            vpnInterface = pfd
            running.set(true)
            _isRunning.value = true

            val container = (application as ZenLockApp).container
            serviceScope.launch {
                container.preferences.setVpnShieldEnabled(true)
            }

            packetLoopJob = serviceScope.launch {
                runPacketLoop(pfd)
            }
        }.onFailure {
            running.set(false)
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun stopVpnInternal() {
        running.set(false)
        _isRunning.value = false
        packetLoopJob?.cancel()
        packetLoopJob = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        val app = application as? ZenLockApp
        if (app != null) {
            CoroutineScope(Dispatchers.IO).launch {
                app.container.preferences.setVpnShieldEnabled(false)
            }
        }
    }

    private fun runPacketLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)
        val outputLock = Any()

        while (running.get()) {
            val length = runCatching { input.read(buffer) }.getOrElse { -1 }
            if (length <= 0) {
                if (length < 0) break
                continue
            }
            val packet = buffer.copyOf(length)
            handleIpPacket(packet, output, outputLock)
        }
    }

    private fun handleIpPacket(
        packet: ByteArray,
        output: FileOutputStream,
        outputLock: Any
    ) {
        if (packet.size < 28) return
        val version = (packet[0].toInt() ushr 4) and 0xF
        if (version != 4) return

        val ipHeaderLen = (packet[0].toInt() and 0xF) * 4
        if (ipHeaderLen < 20 || packet.size < ipHeaderLen + 8) return

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return // UDP only

        val destPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 3].toInt() and 0xFF)
        if (destPort != 53) return // DNS only

        val udpLength = ((packet[ipHeaderLen + 4].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 5].toInt() and 0xFF)
        val dnsOffset = ipHeaderLen + 8
        val dnsLen = udpLength - 8
        if (dnsLen < 12 || dnsOffset + dnsLen > packet.size) return

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLen)
        val queriedDomain = extractDnsDomain(dnsPayload) ?: return
        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or
            (packet[ipHeaderLen + 1].toInt() and 0xFF)

        val settings = currentSettings
        val check = DomainBlockEngine.checkDomain(queriedDomain, settings, currentCustomDomains)

        if (check.isBlocked) {
            val blockedReply = buildNxDomainReply(dnsPayload)
            val ipReply = buildIpv4UdpPacket(dstIp, srcIp, 53, srcPort, blockedReply)
            synchronized(outputLock) {
                runCatching { output.write(ipReply) }
            }
            recordBlockedEvent(check.normalizedDomain, check.category)
        } else {
            serviceScope.launch {
                val responsePayload = forwardDnsUpstream(
                    dnsPayload = dnsPayload,
                    primaryIp = settings.dnsProvider.primaryIp,
                    secondaryIp = settings.dnsProvider.secondaryIp
                ) ?: return@launch
                val ipReply = buildIpv4UdpPacket(dstIp, srcIp, 53, srcPort, responsePayload)
                synchronized(outputLock) {
                    runCatching { output.write(ipReply) }
                }
            }
        }
    }

    private fun recordBlockedEvent(domain: String, category: String) {
        val container = (application as ZenLockApp).container
        serviceScope.launch {
            container.preferences.incrementWebBlockedCount()
            val catLabel = when (category) {
                "ADULT" -> "Nội dung 18+"
                "GAMBLING" -> "Cờ bạc / Cá cược"
                "MALWARE" -> "Lừa đảo / Mã độc"
                "SOCIAL" -> "Mạng xã hội"
                else -> "Danh sách tùy chỉnh"
            }
            container.database.zenLockDao().insertLog(
                ProtectionLogEntity(
                    eventType = "WEB_BLOCKED",
                    title = "Đã chặn truy cập web ($catLabel)",
                    detail = domain
                )
            )
            container.database.zenLockDao().trimOldLogs()
        }
    }

    private fun forwardDnsUpstream(
        dnsPayload: ByteArray,
        primaryIp: String,
        secondaryIp: String
    ): ByteArray? {
        for (upstream in listOf(primaryIp, secondaryIp)) {
            val result = runCatching {
                DatagramSocket().use { socket ->
                    protect(socket)
                    socket.soTimeout = 3000
                    val addr = InetAddress.getByName(upstream)
                    val outPacket = DatagramPacket(dnsPayload, dnsPayload.size, addr, 53)
                    socket.send(outPacket)
                    val recvBuf = ByteArray(1500)
                    val inPacket = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(inPacket)
                    recvBuf.copyOf(inPacket.length)
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun extractDnsDomain(dns: ByteArray): String? {
        if (dns.size < 13) return null
        val labels = mutableListOf<String>()
        var idx = 12
        var guard = 0
        while (idx < dns.size && guard < 64) {
            guard++
            val len = dns[idx].toInt() and 0xFF
            if (len == 0) break
            if (len > 63 || idx + 1 + len > dns.size) return null
            val part = String(dns, idx + 1, len, Charsets.US_ASCII)
            labels.add(part)
            idx += 1 + len
        }
        return if (labels.isEmpty()) null else labels.joinToString(".")
    }

    private fun buildNxDomainReply(query: ByteArray): ByteArray {
        val reply = query.copyOf()
        if (reply.size >= 12) {
            // QR=1 (Response), RD preserved, RA=1, RCODE=3 (NXDOMAIN)
            reply[2] = ((reply[2].toInt() and 0x01) or 0x80).toByte()
            reply[3] = 0x83.toByte()
            // ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
            reply[6] = 0; reply[7] = 0
            reply[8] = 0; reply[9] = 0
            reply[10] = 0; reply[11] = 0
        }
        return reply
    }

    private fun buildIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val totalLen = 20 + 8 + payload.size
        val out = ByteArray(totalLen)
        val bb = ByteBuffer.wrap(out)

        // IPv4 Header (20 bytes)
        bb.put(0x45.toByte()) // Version 4, IHL 5
        bb.put(0.toByte())    // DSCP/ECN
        bb.putShort(totalLen.toShort())
        bb.putShort(0.toShort()) // Identification
        bb.putShort(0x4000.toShort()) // Don't fragment
        bb.put(64.toByte())   // TTL
        bb.put(17.toByte())   // UDP
        bb.putShort(0.toShort()) // Checksum placeholder
        bb.put(srcIp)
        bb.put(dstIp)

        // IPv4 Header Checksum
        var sum = 0L
        for (i in 0 until 20 step 2) {
            val word = ((out[i].toInt() and 0xFF) shl 8) or (out[i + 1].toInt() and 0xFF)
            sum += word
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val checksum = (sum.inv() and 0xFFFF).toShort()
        out[10] = ((checksum.toInt() ushr 8) and 0xFF).toByte()
        out[11] = (checksum.toInt() and 0xFF).toByte()

        // UDP Header (8 bytes)
        bb.position(20)
        bb.putShort(srcPort.toShort())
        bb.putShort(dstPort.toShort())
        bb.putShort((8 + payload.size).toShort())
        bb.putShort(0.toShort()) // UDP checksum optional for IPv4
        bb.put(payload)

        return out
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị khi Khiên Lọc DNS ZenLock đang bảo vệ thiết bị"
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ZenDnsVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.action_stop_vpn), stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "zenlock_vpn_shield"
        private const val NOTIFICATION_ID = 2041
        private const val VIRTUAL_CLIENT_IP = "10.8.0.2"
        private const val VIRTUAL_DNS_IP = "10.8.0.1"
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, ZenDnsVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ZenDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
