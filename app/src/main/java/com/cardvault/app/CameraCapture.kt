package com.cardvault.app

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

@Composable
fun CameraCaptureScreen(
    side: String,
    granted: Boolean,
    alias: String,
    topColor: Color,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onManual: () -> Unit,
    onCancel: () -> Unit
) {
    val S = LocalStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val Orange = Color(0xFFFF8A2B)
    val sideName = if (side == "front") S["side_front"] else S["side_back"]
    val sideLabel = if (side == "front") S["cam_side_front"] else S["cam_side_back"]
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdownNow() } }

    Column(Modifier.fillMaxSize().background(topColor)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) { Text("‹", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Orange))
                    Spacer(Modifier.width(8.dp))
                    Text(if (side == "front") S["cam_take_front"] else S["cam_take_back"], color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(5.dp))
                Text(sideLabel, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
            }
        }

        if (!granted) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(S["cam_need_perm"], color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(S.fill("cam_need_perm_desc", "alias" to alias), color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Button(onClick = onRequestPermission, shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text(S["cam_grant"], color = Color.White) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(12.dp)) {
                    Text(S["cam_open_settings"], color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onManual, shape = RoundedCornerShape(12.dp)) { Text(S["cam_manual"], color = Color.White) }
            }
            return@Column
        }

        val imageCapture = remember { ImageCapture.Builder().build() }
        var cameraError by remember { mutableStateOf<String?>(null) }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (cameraError != null) {
                Column(
                    Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(S["cam_fail"], color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(cameraError ?: "", color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onManual, shape = RoundedCornerShape(12.dp)) { Text(S["cam_manual"], color = Color.White) }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val pv = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                        ProcessCameraProvider.getInstance(ctx).addListener({
                            try {
                                val provider = ProcessCameraProvider.getInstance(ctx).get()
                                val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                            } catch (e: Exception) {
                                Log.e("CardVault", "camera bind failed", e)
                                Handler(Looper.getMainLooper()).post { cameraError = e.message ?: S["cam_fail_default"] }
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        pv
                    }
                )
            }
            Box(
                Modifier.align(Alignment.Center)
                    .fillMaxWidth(0.90f)
                    .aspectRatio(1.586f)
                    .border(2.dp, Orange, RoundedCornerShape(14.dp))
            )
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(S.fill("cam_hint", "side" to sideName), color = Color.White, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (cameraError != null) return@Button
                        imageCapture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                try {
                                    val rotation = image.imageInfo.rotationDegrees
                                    var bmp = image.toBitmap()
                                    if (rotation != 0) {
                                        val m = Matrix().apply { postRotate(rotation.toFloat()) }
                                        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                                        if (rotated != bmp) bmp.recycle()
                                        bmp = rotated
                                    }
                                    Handler(Looper.getMainLooper()).post { onCaptured(bmp) }
                                } catch (e: Exception) {
                                    Log.e("CardVault", "capture failed", e)
                                    Handler(Looper.getMainLooper()).post {
                                        cameraError = S.fill("cam_capture_fail", "msg" to (e.message ?: ""))
                                    }
                                } finally {
                                    image.close()
                                }
                            }
                            override fun onError(exc: ImageCaptureException) {
                                Log.e("CardVault", "takePicture error", exc)
                                Handler(Looper.getMainLooper()).post {
                                    cameraError = S.fill("cam_capture_fail", "msg" to (exc.message ?: S["cam_capture_fail_short"]))
                                }
                            }
                        })
                    },
                    modifier = Modifier.height(52.dp).padding(horizontal = 32.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange)
                ) { Text(S["cam_shoot"], color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onManual, shape = RoundedCornerShape(12.dp)) {
                    Text(S["cam_skip"], color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}
