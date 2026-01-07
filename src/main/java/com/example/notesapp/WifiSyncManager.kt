package com.example.notesapp

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket

class WifiSyncManager(private val context: Context) {

    private val SERVICE_Name = "NotesAppSync"
    private val SERVICE_TYPE = "_http._tcp."
    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var localServiceName: String? = null
    
    init {
        nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    }

    // --- Server Side (Receiver) ---
    suspend fun startServer(onNotesReceived: (List<Note>) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                // Use a dynamic port or a fixed port if 0 fails on some devices, but 0 is usually safe.
                // Wrap in try-catch to ensure app doesn't crash on startup.
                val serverSocket = ServerSocket(0) 
                val localPort = serverSocket.localPort
                
                registerService(localPort)

                while (true) {
                    try {
                        val clientSocket = serverSocket.accept()
                        handleClient(clientSocket, onNotesReceived)
                    } catch (e: Exception) {
                        Log.e("WifiSync", "Accept failed", e)
                    }
                }
            } catch (e: Exception) {
                Log.e("WifiSync", "Server start error", e)
            }
        }
    }

    private fun registerService(port: Int) {
        try {
            // Unregister if already registered to avoid "listener already in use"
            registrationListener?.let { 
                try { nsdManager?.unregisterService(it) } catch(e: Exception) {} 
            }

            val serviceInfo = NsdServiceInfo().apply {
                serviceName = SERVICE_Name
                serviceType = SERVICE_TYPE
                setPort(port)
            }

            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(NsdServiceInfo: NsdServiceInfo) {
                    localServiceName = NsdServiceInfo.serviceName
                    Log.d("WifiSync", "Service registered: $localServiceName")
                }
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.e("WifiSync", "Registration failed: $errorCode")
                }
                override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            registrationListener = listener

            nsdManager?.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.e("WifiSync", "Error registering service", e)
        }
    }

    private suspend fun handleClient(socket: Socket, onNotesReceived: (List<Note>) -> Unit) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val jsonStr = reader.readText()
            
            if (jsonStr.isBlank()) return

            val notes = ArrayList<Note>()
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val note = Note(
                    id = obj.optInt("id", 0),
                    uuid = obj.optString("uuid", ""),
                    title = obj.optString("title", ""),
                    content = obj.optString("content", ""),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
                notes.add(note)
            }
            
            withContext(Dispatchers.Main) {
                onNotesReceived(notes)
            }
            socket.close()
        } catch (e: Exception) {
            Log.e("WifiSync", "Error receiving data", e)
        }
    }

    // --- Client Side (Sender) ---
    suspend fun discoverAndSend(notes: List<Note>) {
        stopDiscovery()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                Log.d("WifiSync", "Discovery started")
            }
            override fun onServiceFound(service: NsdServiceInfo) {
                Log.d("WifiSync", "Service found: ${service.serviceName}")
                
                if (localServiceName != null && service.serviceName == localServiceName) {
                    return
                }

                if (service.serviceType == SERVICE_TYPE && service.serviceName.contains("NotesApp")) {
                    nsdManager?.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            val host = serviceInfo.host
                            val port = serviceInfo.port
                            Thread {
                                sendData(host.hostAddress, port, notes)
                            }.start()
                            stopDiscovery()
                        }
                    })
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                stopDiscovery()
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        discoveryListener = listener
        try {
            nsdManager?.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            withContext(Dispatchers.IO) {
                delay(15000)
                stopDiscovery()
            }
        } catch (e: Exception) {
            Log.e("WifiSync", "Error starting discovery", e)
        }
    }

    private fun stopDiscovery() {
        if (discoveryListener != null) {
            try {
                nsdManager?.stopServiceDiscovery(discoveryListener)
            } catch (e: Exception) {}
            discoveryListener = null
        }
    }

    private fun sendData(ip: String, port: Int, notes: List<Note>) {
        try {
            val socket = Socket(ip, port)
            val writer = PrintWriter(socket.getOutputStream(), true)
            
            val jsonArray = JSONArray()
            for (note in notes) {
                val obj = JSONObject()
                obj.put("id", note.id)
                obj.put("uuid", note.uuid)
                obj.put("title", note.title)
                obj.put("content", note.content)
                obj.put("timestamp", note.timestamp)
                jsonArray.put(obj)
            }
            val jsonString = jsonArray.toString()
            
            writer.println(jsonString as String) 
            writer.flush()
            writer.close()
            socket.close()
        } catch (e: Exception) {
            Log.e("WifiSync", "Error sending data", e)
        }
    }
}