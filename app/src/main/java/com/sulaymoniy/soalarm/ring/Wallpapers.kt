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
 * Wallpapers behind the ringing screen, grouped in realms. Photos and artworks are bundled in
 * assets/wallpapers (full size) and assets/wallpapers/thumbs (picker tiles); sources, authors and
 * licences are in CREDITS.md. Simple colours are drawn in code, and a Motivation photo gets its
 * own short line drawn by the app (so it's translated). A gallery pick is copied to
 * device-protected storage so it shows before the first unlock. Anything that fails to load
 * falls back to [DEFAULT].
 */
object Wallpapers {

    enum class Realm(val title: String) {
        MOTIVATION(str(R.string.wp_motivation)),
        SPACE(str(R.string.space)),
        SIMPLE(str(R.string.wp_simple)),
        ILLUSTRATION(str(R.string.wp_illustration)),
        ANIMAL(str(R.string.wp_animal)),
        LANDSCAPE(str(R.string.wp_landscape)),
        GALLERY(str(R.string.gallery)),
    }

    const val NONE = "NONE"

    /** The pickable realms, in chip order (My photos comes last in the picker). */
    val TABS = listOf(Realm.MOTIVATION, Realm.SPACE, Realm.SIMPLE, Realm.ILLUSTRATION, Realm.ANIMAL, Realm.LANDSCAPE)

    /** Where a choice lands when its realm or image no longer exists. */
    const val DEFAULT_SPACE_ID = "space_andromeda"

    /** Fallback when a wallpaper can't be loaded. */
    val DEFAULT: List<Color> = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))

    /** One bundled picture: file name in assets/wallpapers (without .webp), its title. */
    class Pic(val id: String, val title: String, val line: String? = null)

    val IMAGES: Map<Realm, List<Pic>> = mapOf(
        Realm.MOTIVATION to listOf(
            Pic("mot_peak", str(R.string.wp_mot_peak), str(R.string.wp_line_peak)),
            Pic("mot_kirkjufell", str(R.string.wp_mot_kirkjufell), str(R.string.wp_line_kirkjufell)),
            Pic("mot_summit", str(R.string.wp_mot_summit), str(R.string.wp_line_summit)),
            Pic("mot_winding", str(R.string.wp_mot_winding), str(R.string.wp_line_winding)),
            Pic("mot_road", str(R.string.wp_mot_road), str(R.string.wp_line_road)),
            Pic("mot_snowroad", str(R.string.wp_mot_snowroad), str(R.string.wp_line_snowroad)),
            Pic("mot_valley", str(R.string.wp_mot_valley), str(R.string.wp_line_valley)),
            Pic("mot_shore", str(R.string.wp_mot_shore), str(R.string.wp_line_shore)),
        ),
        Realm.SPACE to listOf(
            Pic("space_andromeda", str(R.string.andromeda)),
            Pic("space_earth", str(R.string.blue_marble)),
            Pic("space_jupiter", str(R.string.jupiter)),
            Pic("space_pillars", str(R.string.pillars_of_creation)),
            Pic("space_saturn", str(R.string.wp_saturn)),
            Pic("space_milkyway", str(R.string.wp_milky_way)),
            Pic("nature_bahamas", str(R.string.bahamas)),
            Pic("nature_everest", str(R.string.himalayas)),
        ),
        Realm.ILLUSTRATION to listOf(
            Pic("ill_redfuji", str(R.string.wp_ill_redfuji)),
            Pic("ill_whirlpools", str(R.string.wp_ill_whirlpools)),
            Pic("ill_shower", str(R.string.wp_ill_shower)),
            Pic("ill_miho", str(R.string.wp_ill_miho)),
            Pic("ill_fireworks", str(R.string.wp_ill_fireworks)),
            Pic("ill_poplars", str(R.string.wp_ill_poplars)),
            Pic("ill_pourville", str(R.string.wp_ill_pourville)),
            Pic("ill_twilight", str(R.string.wp_ill_twilight)),
        ),
        Realm.ANIMAL to listOf(
            Pic("animal_fox", str(R.string.wp_fox)),
            Pic("animal_snowyowl", str(R.string.wp_snowy_owl)),
            Pic("animal_eagleowl", str(R.string.wp_eagle_owl)),
            Pic("animal_barnowl", str(R.string.wp_barn_owl)),
            Pic("animal_polarbear", str(R.string.wp_polar_bear)),
            Pic("animal_koala", str(R.string.wp_koala)),
            Pic("animal_turtle", str(R.string.wp_sea_turtle)),
            Pic("animal_hummingbird", str(R.string.wp_hummingbird)),
        ),
        Realm.LANDSCAPE to listOf(
            Pic("land_lake", str(R.string.wp_green_lake)),
            Pic("land_boathouse", str(R.string.wp_boathouse)),
            Pic("land_louise", str(R.string.wp_glacier_lake)),
            Pic("land_bryce", str(R.string.wp_bryce)),
            Pic("land_waterfall", str(R.string.wp_waterfall)),
            Pic("land_terraces", str(R.string.wp_rice_terraces)),
            Pic("land_aurora", str(R.string.wp_aurora)),
            Pic("nature_glacier", str(R.string.grey_glacier)),
            Pic("nature_paine", str(R.string.torres_del_paine)),
        ),
    )

    /** Realms whose wallpapers are bundled pictures. */
    val IMAGE_REALMS = IMAGES.keys.map { it.name }.toSet()

    // ---- Simple colours ----

    class Gradient(val id: String, val title: String, val colors: List<Color>)

    val GRADIENTS = listOf(
        Gradient("sunrise", str(R.string.sunrise), listOf(Color(0xFFFF7E5F), Color(0xFFFEB47B))),
        Gradient("ocean", str(R.string.ocean), listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))),
        Gradient("forest", str(R.string.forest), listOf(Color(0xFF134E5E), Color(0xFF71B280))),
        Gradient("violet", str(R.string.violet), listOf(Color(0xFF41295A), Color(0xFF2F0743))),
        Gradient("ember", str(R.string.ember), listOf(Color(0xFFCB2D3E), Color(0xFFEF473A))),
        Gradient("night", str(R.string.night), DEFAULT),
        Gradient("mint", str(R.string.wp_mint), listOf(Color(0xFF0F3D3E), Color(0xFF7FD6C8))),
        Gradient("charcoal", str(R.string.wp_charcoal), listOf(Color(0xFF1C1C1E), Color(0xFF3A3A3C))),
    )

    /**
     * A saved choice in today's realms: old realms (Nature, Colors) move to their new home, and a
     * removed realm (Success, Legends, Quotes) or image switches to the default Space image.
     */
    fun normalize(type: String, id: String?): Pair<String, String?> {
        fun picRealm(pid: String?) = IMAGES.entries.firstOrNull { e -> e.value.any { it.id == pid } }?.key?.name
        return when {
            type == NONE || type == Realm.GALLERY.name -> type to id
            type == "COLOR" || type == Realm.SIMPLE.name ->
                if (GRADIENTS.any { it.id == id }) Realm.SIMPLE.name to id else Realm.SIMPLE.name to GRADIENTS.first().id
            type == "NATURE" || type in IMAGE_REALMS -> picRealm(id)?.let { it to id } ?: (Realm.SPACE.name to DEFAULT_SPACE_ID)
            else -> Realm.SPACE.name to DEFAULT_SPACE_ID
        }
    }

    fun pic(id: String?): Pic? = IMAGES.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }

    /** Display name for a saved choice. */
    fun name(type: String, id: String?): String {
        val (t, i) = normalize(type, id)
        return when (t) {
            in IMAGE_REALMS -> pic(i)?.title ?: str(R.string.none)
            Realm.SIMPLE.name -> GRADIENTS.firstOrNull { it.id == i }?.title ?: str(R.string.color)
            Realm.GALLERY.name -> str(R.string.from_gallery)
            else -> str(R.string.none)
        }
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
            // Thumbnails (sample > 1) have their own small files; the full image is the fallback.
            in IMAGE_REALMS -> id?.let {
                val thumb = if (sample > 1) runCatching { context.assets.open("wallpapers/thumbs/$it.webp").use { s -> BitmapFactory.decodeStream(s) } }.getOrNull() else null
                thumb ?: context.assets.open("wallpapers/$it.webp").use { s -> BitmapFactory.decodeStream(s, null, opts) }
            }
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

/** The line drawn on a Motivation wallpaper (the ring screen shows it under the time instead), or null. */
fun wallpaperCaption(type: String, id: String?): String? {
    val (t, i) = Wallpapers.normalize(type, id)
    return if (t == Wallpapers.Realm.MOTIVATION.name) Wallpapers.pic(i)?.line?.takeIf { it.isNotBlank() } else null
}

/**
 * Draws a wallpaper filling the available space. [thumbnail] uses the small file and text so it
 * works in the picker grid. [caption] false: a Motivation line isn't drawn (the ring screen shows
 * it under the time). Old or broken choices show their replacement, or [Wallpapers.DEFAULT].
 */
@Composable
fun Wallpaper(type: String, id: String?, uri: String?, modifier: Modifier = Modifier, thumbnail: Boolean = false, caption: Boolean = true) {
    val context = LocalContext.current
    val (t, i) = Wallpapers.normalize(type, id)
    Box(modifier.fillMaxSize()) {
        when (t) {
            in Wallpapers.IMAGE_REALMS, Wallpapers.Realm.GALLERY.name -> {
                val image by produceState<ImageBitmap?>(null, t, i, uri) {
                    value = withContext(Dispatchers.IO) {
                        Wallpapers.loadImage(context, t, i, uri, sample = if (thumbnail) 4 else 1)
                    }
                }
                // Gradient first (also the fallback), image on top once it loads.
                GradientFill(Wallpapers.DEFAULT)
                image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                if (caption) wallpaperCaption(t, i)?.let { MotivationLine(it, thumbnail) }
            }
            Wallpapers.Realm.SIMPLE.name -> GradientFill(Wallpapers.GRADIENTS.firstOrNull { it.id == i }?.colors ?: Wallpapers.DEFAULT)
            else -> GradientFill(Wallpapers.DEFAULT)
        }
    }
}

@Composable
private fun GradientFill(colors: List<Color>) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
}

/** A Motivation line over the photo: a soft shade at the top so white text always reads. */
@Composable
private fun MotivationLine(text: String, thumbnail: Boolean) {
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.35f to Color.Transparent)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            text.uppercase(),
            color = Color.White,
            fontSize = if (thumbnail) 9.sp else 26.sp,
            lineHeight = if (thumbnail) 11.sp else 32.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = if (thumbnail) 0.5.sp else 3.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (thumbnail) 10.dp else 80.dp, start = if (thumbnail) 6.dp else 24.dp, end = if (thumbnail) 6.dp else 24.dp),
        )
    }
}
