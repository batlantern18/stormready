package com.stormready.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as CanvasSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Plan
import com.stormready.android.data.PlanTransferEnvelope
import com.stormready.android.data.OfflineStore
import com.stormready.android.data.QrTransfer
import com.stormready.android.data.offline.OfflineTileRepository
import com.stormready.android.data.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.UUID

/** QR plan transfer using the native SRP1:<sessionId>:<index>:<total>:<chunk>
 * frame transport. Frames are generated from the Android-format plan envelope
 * so exported and QR-transferred plans stay interchangeable. */
@Composable
fun QrTransferScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  val s = LocalStrings.current
  var mode by remember { mutableStateOf("send") }
  Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    Eyebrow(s.t("PLAN TRANSFER BY QR", "TRANSFERENCIA POR QR"))
    Text(s.t("Share without a file", "Comparte sin archivo"), color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text(s.t("Show numbered QR frames on one phone and scan them on the other.", "Muestra los códigos QR numerados en un teléfono y escanea en el otro."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SecondaryAction(s.t("Show QR", "Mostrar QR"), mode == "send") { mode = "send" }
      SecondaryAction(s.t("Scan QR", "Escanear QR"), mode == "receive") { mode = "receive" }
    }
    if (mode == "send") SendQrPanel(plan, s) else ReceiveQrPanel(plan, model, s)
  }
}

@Composable
private fun SendQrPanel(plan: Plan, s: Strings) {
  val context = LocalContext.current
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val sessionId = remember { UUID.randomUUID().toString().replace("-", "").take(16) }
  var frames by remember { mutableStateOf<List<String>>(emptyList()) }
  var error by remember { mutableStateOf("") }
  var index by remember { mutableIntStateOf(0) }
  var playing by remember { mutableStateOf(true) }
  var matrix by remember { mutableStateOf<BitMatrix?>(null) }

  LaunchedEffect(plan) {
    val result = withContext(Dispatchers.IO) {
      runCatching { QrTransfer.makeFrames(QrTransfer.envelopeJson(plan), sessionId) }
    }
    result.onSuccess { frames = it; index = 0; error = "" }
      .onFailure { error = it.message ?: s.t("This plan is too large to share by QR code. Use the plan file instead.", "Este plan es demasiado grande para compartir por QR. Usa el archivo del plan.") }
  }
  LaunchedEffect(frames, index, playing) {
    if (!playing || frames.isEmpty()) return@LaunchedEffect
    delay(1600)
    index = (index + 1) % frames.size
  }
  LaunchedEffect(playing, frames.isNotEmpty()) {
    view.keepScreenOn = playing && frames.isNotEmpty()
    try {
      awaitCancellation()
    } finally {
      view.keepScreenOn = false
    }
  }
  LaunchedEffect(frames, index) {
    val frame = frames.getOrNull(index)
    matrix = if (frame == null) null else withContext(Dispatchers.IO) {
      runCatching {
        QRCodeWriter().encode(frame, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1))
      }.getOrNull()
    }
  }

  LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
    item {
      AppCard {
        if (error.isNotBlank()) Text(error, color = Danger, fontSize = 12.sp)
        else if (matrix != null && frames.isNotEmpty()) {
          Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            QrBitmap(matrix!!)
          }
          Text(s.t("Frame {0} of {1}", "Marco {0} de {1}", index + 1, frames.size),
            color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
          Text(s.t("Session {0}", "Sesión {0}", sessionId), color = Muted, fontSize = 10.sp)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            SecondaryAction(if (playing) s.t("Pause", "Pausar") else s.t("Play", "Reproducir"), false) { playing = !playing }
            SecondaryAction(s.t("Previous", "Anterior"), false) { playing = false; index = (index - 1 + frames.size) % frames.size }
            SecondaryAction(s.t("Next", "Siguiente"), false) { playing = false; index = (index + 1) % frames.size }
          }
          SecondaryAction(s.t("Share this frame", "Compartir este marco"), false) {
            runCatching {
              context.startActivity(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, frames[index])
              })
            }
          }
          Text(s.t("Keep the screen on and let the receiving phone scan through all frames.", "Mantén la pantalla encendida y deja que el otro teléfono escanee todos los marcos."),
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        } else CircularProgressIndicator(Modifier.size(24.dp), color = Ink, strokeWidth = 2.dp)
      }
    }
  }
}

@Composable
private fun QrBitmap(matrix: BitMatrix) {
  Canvas(Modifier.size(260.dp).background(Color.White, RoundedCornerShape(10.dp))) {
    val cell = size.minDimension / matrix.width
    val offset = (size.width - cell * matrix.width) / 2f
    for (y in 0 until matrix.height) {
      for (x in 0 until matrix.width) {
        if (matrix[x, y]) drawRect(Color.Black, Offset(offset + x * cell, offset + y * cell), CanvasSize(cell + 0.6f, cell + 0.6f))
      }
    }
  }
}

private class FrameCollector {
  var session: String? = null
  var total: Int = 0
  var chunks: Map<Int, String> = emptyMap()

  @Synchronized fun accept(value: String): Plan? {
    val frame = QrTransfer.parseFrame(value) ?: return null
    if (session != frame.sessionId || total != frame.total) {
      session = frame.sessionId
      total = frame.total
      chunks = mapOf(frame.index to frame.chunk)
    } else {
      chunks = chunks + (frame.index to frame.chunk)
    }
    return QrTransfer.assemble(chunks, frame.total)?.let { QrTransfer.parseEnvelope(it) }
  }

  @Synchronized fun reset() { session = null; total = 0; chunks = emptyMap() }
}

@Composable
private fun ReceiveQrPanel(plan: Plan, model: StormReadyViewModel, s: Strings) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
  val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) hasCamera = true
  }
  var previewView by remember { mutableStateOf<PreviewView?>(null) }
  val collector = remember { FrameCollector() }
  var session by remember { mutableStateOf<String?>(null) }
  var total by remember { mutableIntStateOf(0) }
  var receivedCount by remember { mutableIntStateOf(0) }
  var assembled by remember { mutableStateOf<Plan?>(null) }
  var manualFrame by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }

  fun handleFrame(value: String) {
    val complete = collector.accept(value)
    if (complete == null && QrTransfer.parseFrame(value) == null) return
    session = collector.session
    total = collector.total
    receivedCount = collector.chunks.size
    if (complete != null) assembled = complete
  }

  DisposableEffect(hasCamera, previewView) {
    val view = previewView
    if (hasCamera && view != null) {
      val activeView = view
      val executor: ExecutorService = Executors.newSingleThreadExecutor()
      var provider: ProcessCameraProvider? = null
      val providerFuture = ProcessCameraProvider.getInstance(context)
      providerFuture.addListener({
      try {
        provider = providerFuture.get()
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(activeView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
          .setTargetResolution(Size(720, 720))
          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
          .build()
        val reader = MultiFormatReader().apply {
          setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
        analysis.setAnalyzer(executor) { image: ImageProxy ->
          try {
            val plane = image.planes[0]
            val bytes = ByteArray(plane.buffer.remaining())
            plane.buffer.get(bytes)
            val source = object : LuminanceSource(image.width, image.height) {
              override fun getRow(y: Int, row: ByteArray?): ByteArray {
                val out = row ?: ByteArray(image.width)
                val start = y * plane.rowStride
                for (x in 0 until image.width) out[x] = bytes[start + x]
                return out
              }
              override fun getMatrix(): ByteArray {
                val out = ByteArray(image.width * image.height)
                for (y in 0 until image.height) {
                  val start = y * plane.rowStride
                  System.arraycopy(bytes, start, out, y * image.width, image.width)
                }
                return out
              }
              override fun isCropSupported() = false
              override fun isRotateSupported() = false
            }
            val result = reader.decode(BinaryBitmap(HybridBinarizer(source)))
            val complete = collector.accept(result.text)
            scope.launch(Dispatchers.Main) {
              session = collector.session
              total = collector.total
              receivedCount = collector.chunks.size
              if (complete != null) assembled = complete
            }
          } catch (_: NotFoundException) { /* ignore unrelated or unreadable frames */ }
          catch (_: Throwable) { /* ignore */ }
          finally { image.close() }
        }
        provider!!.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
      } catch (_: Throwable) {
        scope.launch(Dispatchers.Main) {
          message = s.t("The camera could not be opened. Paste a QR frame below instead.", "No se pudo abrir la cámara. Pega un marco QR abajo.")
        }
      }
      }, ContextCompat.getMainExecutor(context))
      onDispose {
        provider?.unbindAll()
        executor.shutdownNow()
      }
    } else {
      onDispose { }
    }
  }

  LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
    item {
      AppCard {
        if (hasCamera) {
          AndroidView(factory = { ctx ->
            PreviewView(ctx).apply {
              implementationMode = PreviewView.ImplementationMode.COMPATIBLE
              scaleType = PreviewView.ScaleType.FILL_CENTER
            }
          }, update = { previewView = it }, modifier = Modifier.fillMaxWidth().height(240.dp))
        } else {
          Text(s.t("Camera permission is needed to scan QR frames.", "Se necesita permiso de cámara para escanear códigos QR."), color = Ink, fontSize = 13.sp)
          SecondaryAction(s.t("Allow camera", "Permitir cámara"), false) { cameraPermission.launch(Manifest.permission.CAMERA) }
        }
        if (total > 0) {
          Text(s.t("Received {0} of {1} frames", "Recibidos {0} de {1} marcos", receivedCount, total),
            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
          LinearProgress(receivedCount, total)
          if (session != null) Text(s.t("Session {0}", "Sesión {0}", session.orEmpty()), color = Muted, fontSize = 10.sp)
        }
        if (message.isNotBlank()) Text(message, color = Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        OutlinedTextField(manualFrame, { manualFrame = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          label = { Text(s.t("Or paste a QR frame", "O pega un marco QR")) }, singleLine = true)
        SecondaryAction(s.t("Add frame", "Agregar marco"), false) {
          if (QrTransfer.parseFrame(manualFrame.trim()) == null) message = s.t("That is not a StormReady QR frame.", "Ese no es un marco QR de StormReady.")
          else { handleFrame(manualFrame.trim()); manualFrame = ""; message = "" }
        }
      }
    }
  }

  assembled?.let { imported ->
    AlertDialog(
      onDismissRequest = { assembled = null },
      title = { Text(s.t("Replace this plan?", "¿Reemplazar este plan?")) },
      text = {
        Text(s.t("This QR plan contains {0} household members, {1} checklist steps, {2} go-bags, and {3} power plans. Importing replaces the plan currently saved on this device.",
          "Este plan por QR contiene {0} personas, {1} pasos, {2} bolsas de emergencia y {3} planes de energía. Importar reemplaza el plan guardado en este dispositivo.",
          imported.people, imported.tasks.size, imported.goBags.size, imported.powerPlanner.plans.size))
      },
      confirmButton = {
        TextButton(onClick = {
          scope.launch {
            plan.mapArea?.let { area ->
              OfflineStore.delete(context, area.roadsPath)
              OfflineStore.delete(context, area.destinationsPath)
              area.lightTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
              area.darkTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
            }
            model.replacePlan(imported)
            assembled = null; collector.reset(); session = null; total = 0; receivedCount = 0
          }
        }) {
          Text(s.t("Replace plan", "Reemplazar plan"))
        }
      },
      dismissButton = { TextButton(onClick = { assembled = null }) { Text(s.t("Cancel", "Cancelar")) } },
    )
  }
}

@Composable
private fun LinearProgress(done: Int, total: Int) {
  val fraction = (done.toFloat() / maxOf(1, total)).coerceIn(0f, 1f)
  Column(Modifier.fillMaxWidth().padding(top = 5.dp)) {
    Box(Modifier.fillMaxWidth().height(5.dp).background(Line, RoundedCornerShape(3.dp))) {
      Box(Modifier.fillMaxWidth(fraction).height(5.dp).background(Ink, RoundedCornerShape(3.dp)))
    }
  }
}
