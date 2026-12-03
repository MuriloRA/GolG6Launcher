package br.com.golg6launcher

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID

private val Bg = Color(0xFF070B13)
private val Panel = Color(0xFF111A29)
private val Blue = Color(0xFF168BFF)
private val Muted = Color(0xFF91A2B9)

class MainActivity : ComponentActivity() {
    private val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var socket: BluetoothSocket? = null
    private var output: OutputStream? = null
    private var reader: BufferedReader? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 512 or 1024
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Blue)) {
                Dashboard(
                    onConnect = { connectToPairedElm() },
                    onDisconnect = { disconnectElm() },
                    onReadPid = { cmd -> sendCommand(cmd) }
                )
            }
        }
    }

    private fun hasBluetoothPermission() =
        Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED

    private fun connectToPairedElm(): String {
        if (!hasBluetoothPermission()) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return "Autorize o Bluetooth e toque em conectar novamente"
        }
        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
                ?: return "Bluetooth não disponível"

            val device = adapter.bondedDevices.firstOrNull {
                val n = (it.name ?: "").uppercase()
                n.contains("OBD") || n.contains("ELM") || n.contains("V-LINK")
            } ?: adapter.bondedDevices.firstOrNull()
                ?: return "Pareie o ELM327 nas configurações Bluetooth do Android"

            disconnectElm()
            socket = device.createRfcommSocketToServiceRecord(sppUuid)
            socket!!.connect()
            output = socket!!.outputStream
            reader = BufferedReader(InputStreamReader(socket!!.inputStream))

            sendRaw("ATZ")
            Thread.sleep(900)
            listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0").forEach {
                sendRaw(it)
                readResponse(500)
            }
            "Conectado: ${device.name ?: device.address}"
        } catch (e: Exception) {
            disconnectElm()
            "Falha na conexão: ${e.message ?: "verifique o pareamento"}"
        }
    }

    @Synchronized
    private fun sendRaw(command: String) {
        output?.write((command + "\r").toByteArray())
        output?.flush()
    }

    @Synchronized
    private fun readResponse(timeoutMs: Long = 1200): String {
        val end = System.currentTimeMillis() + timeoutMs
        val result = StringBuilder()
        while (System.currentTimeMillis() < end) {
            if (reader?.ready() == true) {
                val c = reader!!.read()
                if (c < 0) break
                if (c.toChar() == '>') break
                result.append(c.toChar())
            } else {
                Thread.sleep(25)
            }
        }
        return result.toString()
    }

    private fun sendCommand(command: String): String {
        if (socket?.isConnected != true) return "Sem conexão"
        return try {
            sendRaw(command)
            readResponse()
        } catch (e: Exception) {
            "Erro OBD: ${e.message}"
        }
    }

    private fun disconnectElm() {
        try { socket?.close() } catch (_: Exception) { }
        socket = null
        output = null
        reader = null
    }

    override fun onDestroy() {
        disconnectElm()
        super.onDestroy()
    }
}

@Composable
private fun Dashboard(
    onConnect: () -> String,
    onDisconnect: () -> Unit,
    onReadPid: (String) -> String
) {
    var status by remember { mutableStateOf("OBD2 desconectado") }
    var rpm by remember { mutableStateOf("—") }
    var speed by remember { mutableStateOf("0") }
    var coolant by remember { mutableStateOf("—") }
    var voltage by remember { mutableStateOf("—") }
    var clock by remember { mutableStateOf("00:00") }

    // Controle visual temporário. Não representa leitura automática do BCM.
    var headlightsDemo by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            clock = java.text.SimpleDateFormat(
                "HH:mm",
                java.util.Locale.getDefault()
            ).format(java.util.Date())
            delay(1000)
        }
    }

    Row(
        Modifier.fillMaxSize().background(Bg).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GOL G6", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("PAINEL PERSONALIZADO", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Text(clock, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            GaugeCard("VELOCIDADE", speed, "km/h", Modifier.weight(1f))
            GaugeCard("ROTAÇÃO", rpm, "RPM", Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallMetric("ÁGUA", coolant, "°C", Modifier.weight(1f))
                SmallMetric("TENSÃO", voltage, "V", Modifier.weight(1f))
            }
        }

        Column(
            Modifier.weight(1.5f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .background(Color(0xFF0B1422), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.gol_g6_photo),
                    contentDescription = "Fotografia do Gol G6 branco de duas portas",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                // Halo desenhado sobre a posição do farol dianteiro visível na foto.
                Canvas(Modifier.fillMaxSize()) {
                    if (headlightsDemo) {
                        val center = Offset(size.width * 0.865f, size.height * 0.625f)
                        val radius = size.width * 0.075f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    Color(0xFFB9E4FF).copy(alpha = 0.48f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }
                }

                Text(
                    "FOTO REAL DO VEÍCULO",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                )
            }

            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("FARÓIS — TESTE VISUAL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Ative para simular o brilho na foto",
                        color = Muted,
                        fontSize = 9.sp
                    )
                }
                Switch(
                    checked = headlightsDemo,
                    onCheckedChange = { headlightsDemo = it }
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            status = withContext(Dispatchers.IO) { onConnect() }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Bluetooth, null)
                    Spacer(Modifier.width(5.dp))
                    Text("Conectar OBD")
                }
                OutlinedButton(
                    onClick = {
                        onDisconnect()
                        status = "OBD2 desconectado"
                    }
                ) {
                    Text("Desconectar")
                }
            }

            Text(status, color = Muted, fontSize = 10.sp)

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MÍDIA", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.MusicNote, null, tint = Muted)
            }
            Text(
                "Controles de mídia serão adicionados na próxima etapa",
                color = Muted,
                fontSize = 10.sp
            )
        }
    }

    LaunchedEffect(status) {
        if (status.startsWith("Conectado")) {
            while (true) {
                val r = withContext(Dispatchers.IO) { onReadPid("010C") }
                val s = withContext(Dispatchers.IO) { onReadPid("010D") }
                val t = withContext(Dispatchers.IO) { onReadPid("0105") }

                rpm = parsePid(r, "410C")?.let {
                    ((it[0] * 256 + it[1]) / 4).toString()
                } ?: "—"
                speed = parsePid(s, "410D")?.firstOrNull()?.toString() ?: "—"
                coolant = parsePid(t, "4105")?.firstOrNull()?.minus(40)?.toString() ?: "—"

                val v = withContext(Dispatchers.IO) { onReadPid("ATRV") }
                voltage = Regex("(\\d+\\.?\\d*)").find(v)?.value ?: "—"
                delay(900)
            }
        }
    }
}

private fun parsePid(raw: String, marker: String): List<Int>? {
    val hex = raw.uppercase().replace(Regex("[^0-9A-F]"), "")
    val i = hex.indexOf(marker)
    if (i < 0 || hex.length < i + marker.length + 2) return null
    return try {
        hex.substring(i + marker.length).chunked(2).take(2).map { it.toInt(16) }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun GaugeCard(
    title: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.background(Panel, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text(unit, color = Blue, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        LinearProgressIndicator(
            progress = { if (value == "—") 0f else 0.22f },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            color = Blue,
            trackColor = Color(0xFF26354A)
        )
    }
}

@Composable
private fun SmallMetric(
    title: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(modifier.background(Panel, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text(title, color = Muted, fontSize = 9.sp)
        Text("$value $unit", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
