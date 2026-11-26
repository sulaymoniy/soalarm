package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Wallpapers behind the ringing screen, grouped in realms. Images are bundled in
 * assets/wallpapers (see CREDITS.md there); colors, quotes and "success" designs are drawn
 * in code. A gallery pick is copied to device-protected storage so it shows before the
 * first unlock. Anything that fails to load falls back to [DEFAULT].
 */
object Wallpapers {

    enum class Realm(val title: String) { SPACE(str(R.string.space)), NATURE(str(R.string.nature)), COLOR(str(R.string.colors)), SUCCESS(str(R.string.success)), LEGENDS(str(R.string.legends)), GALLERY(str(R.string.gallery)) }

    const val NONE = "NONE"

    /** The pickable realms, in tab order (gallery has its own button). */
    val TABS = listOf(Realm.SPACE, Realm.NATURE, Realm.COLOR, Realm.SUCCESS, Realm.LEGENDS)

    /** Realm and image used when a saved choice no longer exists (e.g. the removed Quotes realm). */
    const val DEFAULT_SPACE_ID = "space_andromeda"

    /** Fallback when a wallpaper can't be loaded. */
    val DEFAULT: List<Color> = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))

    // ---- Bundled images (file names in assets/wallpapers, without .webp) ----

    val IMAGES: Map<Realm, List<Pair<String, String>>> = mapOf(
        Realm.SPACE to listOf(
            "space_andromeda" to str(R.string.andromeda),
            "space_earth" to str(R.string.blue_marble),
            "space_jupiter" to str(R.string.jupiter),
            "space_pillars" to str(R.string.pillars_of_creation),
        ),
        Realm.NATURE to listOf(
            "nature_bahamas" to str(R.string.bahamas),
            "nature_everest" to str(R.string.himalayas),
            "nature_glacier" to str(R.string.grey_glacier),
            "nature_paine" to str(R.string.torres_del_paine),
        ),
    )

    // ---- Simple colors ----

    class Gradient(val id: String, val title: String, val colors: List<Color>)

    val GRADIENTS = listOf(
        Gradient("sunrise", str(R.string.sunrise), listOf(Color(0xFFFF7E5F), Color(0xFFFEB47B))),
        Gradient("ocean", str(R.string.ocean), listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))),
        Gradient("forest", str(R.string.forest), listOf(Color(0xFF134E5E), Color(0xFF71B280))),
        Gradient("violet", str(R.string.violet), listOf(Color(0xFF41295A), Color(0xFF2F0743))),
        Gradient("ember", str(R.string.ember), listOf(Color(0xFFCB2D3E), Color(0xFFEF473A))),
        Gradient("night", str(R.string.night), DEFAULT),
    )

    // ---- Success designs (drawn in code) ----

    class Design(val id: String, val title: String, val caption: String, val colors: List<Color>, val draw: DrawScope.() -> Unit)

    val DESIGNS = listOf(
        Design("summit", str(R.string.summit), str(R.string.reach_the_top), listOf(Color(0xFF0B486B), Color(0xFFF56217))) { drawSummit() },
        Design("growth", str(R.string.growth), str(R.string.t_1_pct_better_every_day), listOf(Color(0xFF11998E), Color(0xFF38EF7D))) { drawGrowth() },
        Design("medal", str(R.string.gold), str(R.string.win_the_morning), listOf(Color(0xFF141E30), Color(0xFF243B55))) { drawMedal() },
        Design("rise", str(R.string.rise), str(R.string.rise_and_win), listOf(Color(0xFF2C3E50), Color(0xFFFD746C))) { drawRays() },
    )

    /** Display name for a saved choice. */
    fun name(type: String, id: String?): String = when (type) {
        Realm.SPACE.name, Realm.NATURE.name ->
            IMAGES[Realm.valueOf(type)]?.firstOrNull { it.first == id }?.second ?: "Image"
        Realm.COLOR.name -> GRADIENTS.firstOrNull { it.id == id }?.title ?: str(R.string.color)
        Realm.SUCCESS.name -> DESIGNS.firstOrNull { it.id == id }?.title ?: str(R.string.success)
        Realm.LEGENDS.name -> Legends.DESIGNS.firstOrNull { it.id == id }?.title ?: str(R.string.legends)
        Realm.GALLERY.name -> str(R.string.from_gallery)
        else -> str(R.string.none)
    }

    // ---- Gallery ----

    private const val GALLERY_DIR = "wallpapers"
    private const val MAX_SIDE = 2160

    private fun galleryDir(context: Context): File {
        val dp = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
        return File(dp.filesDir, GALLERY_DIR).apply { mkdirs() }
    }

    /**
     * Copies a picked photo (scaled down to at most [MAX_SIDE] px) into device-protected
     * storage and returns the new file name, or null if it can't be read.
     */
    suspend fun importFromGallery(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeScaled(context, uri) ?: return@withContext null
            val name = "gallery_${UUID.randomUUID()}.jpg"
            File(galleryDir(context), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bitmap.recycle()
            name
        } catch (e: Exception) {
            Log.w(TAG, "Could not import wallpaper", e)
            null
        }
    }

    /** Deletes gallery copies other than [keep] (called after the editor saves). */
    fun pruneGallery(context: Context, keep: Set<String>) {
        runCatching { galleryDir(context).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() } }
    }

    private fun decodeScaled(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    /** Loads a bundled or gallery image, downsampled by [sample]. Null on any failure. */
    internal fun loadImage(context: Context, type: String, id: String?, uri: String?, sample: Int): ImageBitmap? = try {
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = when (type) {
            Realm.SPACE.name, Realm.NATURE.name ->
                id?.let { context.assets.open("wallpapers/$it.webp").use { s -> BitmapFactory.decodeStream(s, null, opts) } }
            Realm.GALLERY.name ->
                uri?.let { File(galleryDir(context), it).takeIf(File::exists)?.let { f -> BitmapFactory.decodeFile(f.path, opts) } }
            else -> null
        }
        bitmap?.asImageBitmap()
    } catch (e: Exception) {
        Log.w(TAG, "Wallpaper $type/$id failed to load", e)
        null
    }

    private const val TAG = "Wallpapers"
}

/**
 * Draws a wallpaper filling the available space. [thumbnail] uses a smaller image and
 * text so it works in the picker grid. Unknown or broken choices show [Wallpapers.DEFAULT].
 */
/** The caption of a drawn design wallpaper (e.g. "Step through."), or null for images and colours. */
fun wallpaperCaption(type: String, id: String?): String? = when (type) {
    Wallpapers.Realm.LEGENDS.name -> Legends.DESIGNS.firstOrNull { it.id == id }?.caption
    Wallpapers.Realm.SUCCESS.name -> Wallpapers.DESIGNS.firstOrNull { it.id == id }?.caption
    else -> null
}?.takeIf { it.isNotBlank() }

/** [caption] false: the design's caption isn't drawn (the ring screen shows it under the time instead). */
@Composable
fun Wallpaper(type: String, id: String?, uri: String?, modifier: Modifier = Modifier, thumbnail: Boolean = false, caption: Boolean = true) {
    val context = LocalContext.current
    Box(modifier.fillMaxSize()) {
        when (type) {
            Wallpapers.Realm.SPACE.name, Wallpapers.Realm.NATURE.name, Wallpapers.Realm.GALLERY.name -> {
                val image by produceState<ImageBitmap?>(null, type, id, uri) {
                    value = withContext(Dispatchers.IO) {
                        Wallpapers.loadImage(context, type, id, uri, sample = if (thumbnail) 4 else 1)
                    }
                }
                // Gradient first (also the fallback), image on top once it loads.
                GradientFill(Wallpapers.DEFAULT)
                image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Wallpapers.Realm.COLOR.name -> GradientFill(Wallpapers.GRADIENTS.firstOrNull { it.id == id }?.colors ?: Wallpapers.DEFAULT)
            Wallpapers.Realm.LEGENDS.name -> {
                val d = Legends.DESIGNS.firstOrNull { it.id == id }
                if (d == null) GradientFill(Wallpapers.DEFAULT) else DesignFill(d, thumbnail, caption)
            }
            Wallpapers.Realm.SUCCESS.name -> {
                val d = Wallpapers.DESIGNS.firstOrNull { it.id == id }
                if (d == null) GradientFill(Wallpapers.DEFAULT) else DesignFill(d, thumbnail, caption)
            }
            Wallpapers.NONE -> GradientFill(Wallpapers.DEFAULT)
            // A realm that no longer exists (Quotes): show the default Space image.
            else -> Wallpaper(Wallpapers.Realm.SPACE.name, Wallpapers.DEFAULT_SPACE_ID, null, thumbnail = thumbnail)
        }
    }
}

@Composable
private fun GradientFill(colors: List<Color>) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
}

@Composable
private fun DesignFill(d: Wallpapers.Design, thumbnail: Boolean, caption: Boolean = true) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(d.colors)), contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.fillMaxSize()) { d.draw(this) }
        if (caption) Text(
            d.caption.uppercase(),
            color = Color.White,
            fontSize = if (thumbnail) 9.sp else 26.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = if (thumbnail) 1.sp else 4.sp,
            modifier = Modifier.padding(top = if (thumbnail) 10.dp else 80.dp),
        )
    }
}

// ---- Design drawings: all sizes relative to the canvas so thumbnails look the same ----

private fun DrawScope.drawSummit() {
    val w = size.width
    val h = size.height
    drawCircle(Color(0xFFFFD27F), radius = w * 0.16f, center = Offset(w * 0.7f, h * 0.42f))
    val back = Path().apply {
        moveTo(0f, h * 0.75f); lineTo(w * 0.3f, h * 0.5f); lineTo(w * 0.55f, h * 0.68f); lineTo(w, h * 0.55f)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(back, Color.Black.copy(alpha = 0.25f))
    val peak = Offset(w * 0.5f, h * 0.38f)
    val front = Path().apply {
        moveTo(-w * 0.1f, h); lineTo(peak.x, peak.y); lineTo(w * 1.1f, h); close()
    }
    drawPath(front, Color(0xFF1B2735))
    val snow = Path().apply {
        moveTo(peak.x, peak.y); lineTo(w * 0.43f, h * 0.47f); lineTo(w * 0.5f, h * 0.45f)
        lineTo(w * 0.57f, h * 0.47f); close()
    }
    drawPath(snow, Color.White)
    // Flag on the summit.
    drawLine(Color.White, peak, peak.copy(y = peak.y - h * 0.08f), strokeWidth = w * 0.008f)
    val flag = Path().apply {
        moveTo(peak.x, peak.y - h * 0.08f); lineTo(peak.x + w * 0.09f, peak.y - h * 0.065f); lineTo(peak.x, peak.y - h * 0.05f); close()
    }
    drawPath(flag, Color(0xFFFF5252))
}

private fun DrawScope.drawGrowth() {
    val w = size.width
    val h = size.height
    val bars = 6
    val gap = w * 0.03f
    val barW = (w * 0.8f - gap * (bars - 1)) / bars
    for (i in 0 until bars) {
        val barH = h * (0.08f + 0.07f * i)
        drawRect(
            Color.White.copy(alpha = 0.25f + 0.1f * i),
            topLeft = Offset(w * 0.1f + i * (barW + gap), h * 0.85f - barH),
            size = Size(barW, barH),
        )
    }
    val stroke = w * 0.02f
    val start = Offset(w * 0.1f, h * 0.72f)
    val end = Offset(w * 0.88f, h * 0.38f)
    drawLine(Color.White, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
    val head = Path().apply {
        moveTo(end.x + w * 0.04f, end.y - h * 0.015f)
        lineTo(end.x - w * 0.06f, end.y - h * 0.015f)
        lineTo(end.x + w * 0.0f, end.y + h * 0.04f)
        close()
    }
    drawPath(head, Color.White)
}

private fun DrawScope.drawMedal() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.55f)
    val r = w * 0.22f
    val ribbon = Path().apply {
        moveTo(c.x - r * 0.9f, h * 0.2f); lineTo(c.x - r * 0.2f, h * 0.2f); lineTo(c.x + r * 0.1f, c.y - r * 0.8f)
        lineTo(c.x - r * 0.5f, c.y - r * 0.6f); close()
        moveTo(c.x + r * 0.9f, h * 0.2f); lineTo(c.x + r * 0.2f, h * 0.2f); lineTo(c.x - r * 0.1f, c.y - r * 0.8f)
        lineTo(c.x + r * 0.5f, c.y - r * 0.6f); close()
    }
    drawPath(ribbon, Color(0xFFE53935))
    drawCircle(Color(0xFFFFC107), radius = r, center = c)
    drawCircle(Color(0xFFFFA000), radius = r * 0.78f, center = c, style = Stroke(width = r * 0.06f))
    val star = Path()
    for (i in 0 until 10) {
        val angle = Math.toRadians(-90.0 + i * 36.0)
        val rad = if (i % 2 == 0) r * 0.55f else r * 0.23f
        val p = Offset(c.x + (rad * cos(angle)).toFloat(), c.y + (rad * sin(angle)).toFloat())
        if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
    }
    star.close()
    drawPath(star, Color(0xFFFFF8E1))
}

private fun DrawScope.drawRays() {
    val w = size.width
    val h = size.height
    val sun = Offset(w * 0.5f, h * 0.78f)
    for (i in 0 until 18) {
        val angle = Math.toRadians(180.0 + i * 10.0 + 5.0)
        val end = Offset(sun.x + (h * cos(angle)).toFloat(), sun.y + (h * sin(angle)).toFloat())
        drawLine(Color.White.copy(alpha = if (i % 2 == 0) 0.18f else 0.08f), sun, end, strokeWidth = w * 0.05f)
    }
    drawCircle(Color(0xFFFFE082), radius = w * 0.2f, center = sun)
    drawRect(Color(0xFF1A1A2E), topLeft = Offset(0f, sun.y), size = Size(w, h - sun.y))
}
