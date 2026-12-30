package com.mochi.emulator

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.RequiresPermission
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory

/** Owns all pending sockets until the game takes ownership. */
internal class Connection : Closeable {
    companion object {
        const val PORT = 41762
        private val service = UUID.fromString("6b164953-603a-4211-9aea-bd2ce4a4479c")
        private const val ALIAS = "mochi-link-tls-v2"
        private const val FLAGS = Base64.NO_WRAP or Base64.URL_SAFE
    }

    private val pending = mutableListOf<Closeable>()
    private var cancelled = false
    @Synchronized private fun <T : Closeable> track(item: T): T {
        if (cancelled) { item.close(); error("Cancelled") }
        pending.add(item)
        return item
    }

    @Synchronized fun handOver() { pending.clear() }

    @Synchronized override fun close() {
        cancelled = true
        pending.forEach { runCatching { it.close() } }
        pending.clear()
    }

    private fun handshake(host: Boolean, gba: Boolean, input: DataInputStream, output: DataOutputStream,
        socket: Closeable, secret: ByteArray? = null): Cable {
        val magic = if (gba) 0x4d410001 else 0x4d420001
        if (!host) {
            output.writeInt(magic)
            if (secret != null) output.write(secret)
            output.flush()
        }
        check(input.readInt() == magic)
        if (host) {
            if (secret != null) {
                val received = ByteArray(secret.size)
                input.readFully(received)
                check(MessageDigest.isEqual(secret, received))
            }
            output.writeInt(magic)
            output.flush()
        }
        if (socket is SSLSocket) socket.soTimeout = 0
        return Cable(host, input, output, socket)
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun bluetooth(adapter: BluetoothAdapter, device: BluetoothDevice, host: Boolean, gba: Boolean): Cable {
        val socket = if (host) {
            track(adapter.listenUsingRfcommWithServiceRecord("Mochi", service)).use { server ->
                track(server.accept(90000)).also { check(it.remoteDevice == device) }
            }
        } else {
            track(device.createRfcommSocketToServiceRecord(service)).apply { connect() }
        }
        return handshake(host, gba, DataInputStream(socket.inputStream), DataOutputStream(socket.outputStream), socket)
    }

    // A one-use invitation contains the expected certificate fingerprint and a private join token.
    // The certificate is checked before performing TLS and the token is only sent inside TLS.
    fun direct(gba: Boolean, address: String, invitation: String?, publish: (String) -> Unit): Cable {
        val host = invitation == null
        val tls = SSLContext.getInstance("TLS")
        val digest = MessageDigest.getInstance("SHA-256")
        val key = ByteArray(24)
        val socket: Socket
        if (host) {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!store.containsAlias(ALIAS)) {
                KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                    initialize(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        // Conscrypt hashes the handshake before asking AndroidKeyStore to sign it.
                        .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                        .build())
                    generateKeyPair()
                }
            }
            val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            managers.init(store, null)
            tls.init(managers.keyManagers, null, null)
            val cert = store.getCertificate(ALIAS).encoded
            SecureRandom().nextBytes(key)
            socket = track(ServerSocket()).use { server ->
                server.reuseAddress = true
                server.bind(InetSocketAddress(PORT), 1)
                server.soTimeout = 90000
                publish(Base64.encodeToString(digest.digest(cert) + key, FLAGS))
                track(server.accept())
            }
            DataOutputStream(socket.getOutputStream()).apply { writeShort(cert.size); write(cert); flush() }
        } else {
            require(invitation != null && invitation.length in 74..80)
            val code = Base64.decode(invitation, FLAGS)
            require(code.size == 56 && address.isNotBlank() && address.length <= 253)
            code.copyInto(key, 0, 32)
            socket = track(Socket())
            socket.soTimeout = 10000
            socket.connect(InetSocketAddress(address, PORT), 10000)
            val input = DataInputStream(socket.getInputStream())
            val size = input.readUnsignedShort()
            require(size in 128..4096)
            val bytes = ByteArray(size)
            input.readFully(bytes)
            check(MessageDigest.isEqual(code.copyOf(32), digest.digest(bytes)))
            val cert = CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream())
            val trusted = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null, null)
                setCertificateEntry("friend", cert)
            }
            val managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            managers.init(trusted)
            tls.init(null, managers.trustManagers, null)
        }
        socket.tcpNoDelay = true
        socket.soTimeout = 10000
        val secure = track(tls.socketFactory.createSocket(socket, socket.inetAddress.hostAddress, PORT, true) as SSLSocket)
        secure.useClientMode = !host
        secure.enabledProtocols = secure.supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        secure.startHandshake()
        return handshake(host, gba, DataInputStream(secure.inputStream), DataOutputStream(secure.outputStream), secure, key)
    }
}
