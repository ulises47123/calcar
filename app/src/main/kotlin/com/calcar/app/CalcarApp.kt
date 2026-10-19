package com.calcar.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CalcarApp(onSalir: () -> Unit) {
    val context = LocalContext.current
    var permisoCamara by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permisoCamara = it
    }
    LaunchedEffect(Unit) {
        if (!permisoCamara) pedirPermiso.launch(Manifest.permission.CAMERA)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (permisoCamara) {
            Calcador(onSalir)
        } else {
            SinPermiso(
                onPedir = { pedirPermiso.launch(Manifest.permission.CAMERA) },
                onSalir = onSalir
            )
        }
    }
}

@Composable
private fun SinPermiso(onPedir: () -> Unit, onSalir: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("📷", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Calcar necesita la cámara para mostrarte el papel y poder calcar encima.",
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPedir) { Text("Dar permiso de cámara") }
        Spacer(Modifier.height(8.dp))
        Text(
            "Salir",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable(onClick = onSalir).padding(12.dp)
        )
    }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun Calcador(onSalir: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var camara by remember { mutableStateOf<Camera?>(null) }
    var vistaCamara by remember { mutableStateOf<PreviewView?>(null) }

    // Imagen a calcar
    var imagen by remember { mutableStateOf<Bitmap?>(null) }
    var cargando by remember { mutableStateOf(false) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }
    var escala by remember { mutableFloatStateOf(1f) }
    var rotacion by remember { mutableFloatStateOf(0f) }
    var opacidad by remember { mutableFloatStateOf(0.5f) }
    var espejo by remember { mutableStateOf(false) }
    var anclada by remember { mutableStateOf(false) }

    // Cámara
    var linterna by remember { mutableStateOf(false) }
    var enfoqueManual by remember { mutableStateOf(false) }
    var enfoque by remember { mutableFloatStateOf(0.5f) } // 0 = lejos, 1 = cerca
    var panelVisible by remember { mutableStateOf(true) }
    var tamanoPantalla by remember { mutableStateOf(IntSize.Zero) }

    // Anillo de enfoque al tocar
    var puntoEnfoque by remember { mutableStateOf<Offset?>(null) }
    val anilloAlfa = remember { Animatable(0f) }
    LaunchedEffect(puntoEnfoque) {
        if (puntoEnfoque != null) {
            anilloAlfa.snapTo(1f)
            delay(450)
            anilloAlfa.animateTo(0f, tween(400))
        }
    }

    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                cargando = true
                imagen = cargarBitmap(context, uri)
                desplazamiento = Offset.Zero
                escala = 1f
                rotacion = 0f
                espejo = false
                cargando = false
            }
        }
    }

    // Aplicar linterna y enfoque a la cámara
    LaunchedEffect(camara, linterna) {
        camara?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(linterna)
    }
    val distanciaMinima = remember(camara) {
        camara?.let {
            Camera2CameraInfo.from(it.cameraInfo)
                .getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        } ?: 0f
    }
    val enfoqueManualPosible = distanciaMinima > 0f
    LaunchedEffect(camara, enfoqueManual, enfoque) {
        val c = camara ?: return@LaunchedEffect
        val opciones = CaptureRequestOptions.Builder()
        if (enfoqueManual && enfoqueManualPosible) {
            opciones.setCaptureRequestOption(
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE,
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_OFF
            )
            opciones.setCaptureRequestOption(
                android.hardware.camera2.CaptureRequest.LENS_FOCUS_DISTANCE,
                distanciaMinima * enfoque
            )
        } else {
            opciones.setCaptureRequestOption(
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE,
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }
        Camera2CameraControl.from(c.cameraControl).setCaptureRequestOptions(opciones.build())
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { tamanoPantalla = it }
            // Tocar enfoca ahí (con la imagen anclada o suelta)
            .pointerInput(camara, vistaCamara, enfoqueManual) {
                detectTapGestures { toque ->
                    puntoEnfoque = toque
                    val c = camara
                    val v = vistaCamara
                    if (c != null && v != null && !enfoqueManual) {
                        val punto = v.meteringPointFactory.createPoint(toque.x, toque.y)
                        c.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(punto).build())
                    }
                }
            }
    ) {
        VistaCamara(
            modifier = Modifier.fillMaxSize(),
            alListo = { c, v ->
                camara = c
                vistaCamara = v
            }
        )

        imagen?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(anclada, tamanoPantalla) {
                        if (!anclada) {
                            detectTransformGestures { centroide, pan, zoom, giro ->
                                val centro = Offset(tamanoPantalla.width / 2f, tamanoPantalla.height / 2f)
                                val c = centroide - centro
                                val v = desplazamiento - c
                                val rad = giro * PI.toFloat() / 180f
                                val girado = Offset(
                                    v.x * cos(rad) - v.y * sin(rad),
                                    v.x * sin(rad) + v.y * cos(rad)
                                )
                                desplazamiento = c + girado * zoom + pan
                                escala = (escala * zoom).coerceIn(0.1f, 12f)
                                rotacion += giro
                            }
                        }
                    }
                    .graphicsLayer {
                        translationX = desplazamiento.x
                        translationY = desplazamiento.y
                        scaleX = escala * if (espejo) -1f else 1f
                        scaleY = escala
                        rotationZ = rotacion
                        alpha = opacidad
                    }
            )
        }

        // Anillo de enfoque
        puntoEnfoque?.let { p ->
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = anilloAlfa.value),
                    radius = 36.dp.toPx(),
                    center = p,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        if (imagen == null && !cargando) {
            Text(
                "Elige un dibujo de la galería\npara calcarlo sobre la cámara",
                color = Color.White,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            )
        }

        // Botón de salir
        BotonRedondo(
            texto = "✕",
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
            onClick = onSalir
        )

        // Estado anclada
        if (anclada) {
            Text(
                "🔒 Imagen anclada",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Mostrar / ocultar panel
        BotonRedondo(
            texto = if (panelVisible) "⌄" else "⌃",
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            onClick = { panelVisible = !panelVisible }
        )

        AnimatedVisibility(
            visible = panelVisible,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Panel(
                tieneImagen = imagen != null,
                opacidad = opacidad,
                onOpacidad = { opacidad = it },
                anclada = anclada,
                onAnclar = { anclada = !anclada },
                espejo = espejo,
                onEspejo = { espejo = !espejo },
                linterna = linterna,
                onLinterna = { linterna = !linterna },
                enfoqueManual = enfoqueManual,
                enfoqueManualPosible = enfoqueManualPosible,
                onEnfoqueManual = { enfoqueManual = it },
                enfoque = enfoque,
                onEnfoque = { enfoque = it },
                onGaleria = {
                    selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRestablecer = {
                    desplazamiento = Offset.Zero
                    escala = 1f
                    rotacion = 0f
                }
            )
        }
    }
}

@Composable
private fun Panel(
    tieneImagen: Boolean,
    opacidad: Float,
    onOpacidad: (Float) -> Unit,
    anclada: Boolean,
    onAnclar: () -> Unit,
    espejo: Boolean,
    onEspejo: () -> Unit,
    linterna: Boolean,
    onLinterna: () -> Unit,
    enfoqueManual: Boolean,
    enfoqueManualPosible: Boolean,
    onEnfoqueManual: (Boolean) -> Unit,
    enfoque: Float,
    onEnfoque: (Float) -> Unit,
    onGaleria: () -> Unit,
    onRestablecer: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Herramienta("🖼", "Galería", destacada = !tieneImagen, onClick = onGaleria)
                Herramienta(if (anclada) "🔒" else "🔓", if (anclada) "Soltar" else "Anclar", seleccionada = anclada, activa = tieneImagen, onClick = onAnclar)
                Herramienta("↔", "Espejo", seleccionada = espejo, activa = tieneImagen, onClick = onEspejo)
                Herramienta("⟲", "Centrar", activa = tieneImagen && !anclada, onClick = onRestablecer)
                Herramienta("🔦", "Luz", seleccionada = linterna, onClick = onLinterna)
            }

            Etiqueta("Opacidad", "${(opacidad * 100).roundToInt()}%")
            Slider(
                value = opacidad,
                onValueChange = onOpacidad,
                valueRange = 0.05f..1f,
                enabled = tieneImagen
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Enfoque", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.size(12.dp))
                FilterChip(selected = !enfoqueManual, onClick = { onEnfoqueManual(false) }, label = { Text("Auto") })
                Spacer(Modifier.size(8.dp))
                FilterChip(
                    selected = enfoqueManual,
                    onClick = { onEnfoqueManual(true) },
                    enabled = enfoqueManualPosible,
                    label = { Text("Manual") }
                )
            }
            if (enfoqueManual && enfoqueManualPosible) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lejos", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Slider(value = enfoque, onValueChange = onEnfoque, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Text("Cerca", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            } else if (!enfoqueManualPosible) {
                Text(
                    "Esta cámara no permite enfoque manual. Toca la pantalla para enfocar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun Etiqueta(titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(titulo, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge)
        Text(valor, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Herramienta(
    icono: String,
    texto: String,
    seleccionada: Boolean = false,
    destacada: Boolean = false,
    activa: Boolean = true,
    onClick: () -> Unit,
) {
    val fondo = when {
        seleccionada -> MaterialTheme.colorScheme.primary
        destacada -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(enabled = activa, onClick = onClick)
            .graphicsLayer { alpha = if (activa) 1f else 0.35f }
            .padding(4.dp)
    ) {
        Box(
            Modifier.size(52.dp).background(fondo, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                icono,
                fontSize = 22.sp,
                color = if (seleccionada || destacada) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(texto, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
    }
}

@Composable
private fun BotonRedondo(texto: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(42.dp)
            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(texto, color = Color.White, fontSize = 18.sp)
    }
}

@Composable
private fun VistaCamara(modifier: Modifier, alListo: (Camera, PreviewView) -> Unit) {
    val context = LocalContext.current
    val actividad = context as ComponentActivity
    val vista = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(actividad) {
        val futuro = ProcessCameraProvider.getInstance(context)
        futuro.addListener({
            val proveedor = futuro.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = vista.surfaceProvider }
            proveedor.unbindAll()
            val camara = proveedor.bindToLifecycle(actividad, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            alListo(camara, vista)
        }, ContextCompat.getMainExecutor(context))
        onDispose { runCatching { futuro.get().unbindAll() } }
    }
    androidx.compose.ui.viewinterop.AndroidView(factory = { vista }, modifier = modifier)
}

/** Decodifica la imagen reducida a ~2048 px para no gastar memoria (respeta la orientación EXIF). */
private suspend fun cargarBitmap(context: android.content.Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val origen = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(origen) { decoder, info, _ ->
                val mayor = max(info.size.width, info.size.height)
                if (mayor > 2048) decoder.setTargetSampleSize(mayor / 2048 + 1)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }
