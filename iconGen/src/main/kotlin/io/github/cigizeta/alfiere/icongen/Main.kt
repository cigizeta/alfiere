package io.github.cigizeta.alfiere.icongen

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Renders alfiere's small logos into the raster icons Windows needs:
 *
 *     iconGen <logo dir> <out dir>
 *
 * writes `alfiere.ico` (light; bitmaps 16 to 128 px, PNG 256 px) and `icon-light.png`,
 * `icon-dark.png` (256 px).
 */
fun main(args: Array<String>) {
    require(args.size == 2) { "usage: iconGen <logo dir> <out dir>" }
    val logos = File(args[0])
    val out = File(args[1]).apply { mkdirs() }

    val light = File(logos, "logo-light-small.svg").readText()
    val dark = File(logos, "logo-dark-small.svg").readText()

    // Windows reads PNG inside an .ico reliably only for 256 px; smaller sizes are classic bitmaps.
    val entries = listOf(16, 24, 32, 48, 64, 128).map { it to dib(render(light, it)) } +
        listOf(256 to png(render(light, 256)))
    File(out, "alfiere.ico").writeBytes(ico(entries))
    File(out, "icon-light.png").writeBytes(png(render(light, 256)))
    File(out, "icon-dark.png").writeBytes(png(render(dark, 256)))
}

/** The SVG rendered as a square image of [size] pixels. */
private fun render(svg: String, size: Int): Image {
    val dom = SVGDOM(Data.makeFromBytes(unscaled(forSkia(svg)).toByteArray()))
    dom.setContainerSize(VIEW_END, VIEW_END)
    val surface = Surface.makeRasterN32Premul(size, size)
    // The logo's viewBox, applied by hand: its 224-unit square starting at (16, 16) fills the image.
    surface.canvas.scale(size / VIEW_SIZE, size / VIEW_SIZE)
    surface.canvas.translate(-VIEW_ORIGIN, -VIEW_ORIGIN)
    dom.render(surface.canvas)
    return surface.makeImageSnapshot()
}

private fun png(image: Image): ByteArray = image.encodeToData(EncodedImageFormat.PNG)!!.bytes

/**
 * An .ico bitmap entry: a BITMAPINFOHEADER whose height counts the colour rows and the mask's,
 * 32-bit BGRA rows bottom-up with straight (unpremultiplied) alpha, then a 1-bit AND mask, all
 * zero since the alpha channel carries the transparency, its rows padded to 4 bytes.
 */
private fun dib(image: Image): ByteArray {
    val size = image.width
    val bitmap = Bitmap()
    bitmap.allocPixels(ImageInfo(size, size, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL))
    image.readPixels(bitmap)
    val pixels = bitmap.readPixels()!! // top-down, 4 bytes per pixel
    val rowBytes = size * 4
    val maskRow = ((size + 31) / 32) * 4
    val buffer = ByteBuffer.allocate(40 + rowBytes * size + maskRow * size).order(ByteOrder.LITTLE_ENDIAN)
    buffer.putInt(40).putInt(size).putInt(size * 2)
    buffer.putShort(1).putShort(32)
    buffer.putInt(0).putInt(rowBytes * size + maskRow * size)
    buffer.putInt(0).putInt(0).putInt(0).putInt(0)
    for (row in size - 1 downTo 0) buffer.put(pixels, row * rowBytes, rowBytes)
    buffer.put(ByteArray(maskRow * size))
    return buffer.array()
}

// The logos' viewBox, "16 16 224 224" (CLAUDE.md, Visual Identity).
private const val VIEW_ORIGIN = 16f
private const val VIEW_SIZE = 224f
private const val VIEW_END = VIEW_ORIGIN + VIEW_SIZE

/**
 * The root without `viewBox`, and with `width` and `height` covering the drawing's coordinates
 * (0 to 240), so one SVG unit is one pixel and nothing is scaled or clipped by Skia: [png] scales
 * and shifts the canvas itself. Skia's handling of a declared size and a viewBox with an origin
 * cropped the icon twice; doing it by hand leaves nothing to interpretation.
 */
internal fun unscaled(svg: String): String {
    val root = Regex("""<svg\b[^>]*>""").find(svg) ?: return svg
    val plain = root.value
        .replace(Regex("""\sviewBox="[^"]*""""), "")
        .replace(Regex("""\swidth="[^"]*""""), "")
        .replace(Regex("""\sheight="[^"]*""""), "")
        .replaceFirst("<svg", "<svg width=\"${VIEW_END.toInt()}\" height=\"${VIEW_END.toInt()}\"")
    return svg.replaceRange(root.range, plain)
}

/**
 * The logo rewritten for Skia's SVG renderer, which reads no CSS: each `class="a b"` becomes the
 * plain attributes its `<style>` rules give (an attribute already on the element wins), and
 * `href` on `<use>` becomes `xlink:href`. The logo files themselves are not changed.
 */
internal fun forSkia(svg: String): String {
    val styleBlock = Regex("""<style>(.*?)</style>""", RegexOption.DOT_MATCHES_ALL).find(svg)?.groupValues?.get(1) ?: ""
    val rules = Regex("""\.([\w-]+)\s*\{([^}]*)}""").findAll(styleBlock).associate { m ->
        m.groupValues[1] to m.groupValues[2].split(';').mapNotNull { decl ->
            val parts = decl.split(':', limit = 2).map { it.trim() }
            if (parts.size == 2 && parts[0].isNotEmpty()) parts[0] to parts[1] else null
        }
    }
    var result = svg.replace(Regex("""<style>.*?</style>""", RegexOption.DOT_MATCHES_ALL), "")
    result = Regex("""<(\w+)([^>]*?)\sclass="([^"]+)"([^>]*)>""").replace(result) { m ->
        val (tag, before, classes, after) = m.destructured
        val existing = Regex("""([\w-]+)="""").findAll(before + after).map { it.groupValues[1] }.toSet()
        val added = classes.split(' ').flatMap { rules[it].orEmpty() }
            .filter { (name, _) -> name !in existing }
            .distinctBy { it.first }
            .joinToString("") { (name, value) -> " $name=\"$value\"" }
        "<$tag$before$added$after>"
    }
    result = result.replace(" href=\"", " xlink:href=\"")
    if ("xmlns:xlink" !in result) {
        result = result.replaceFirst("<svg ", "<svg xmlns:xlink=\"http://www.w3.org/1999/xlink\" ")
    }
    return result
}

/** An .ico: a 6-byte header, a 16-byte entry per image, then the images (bitmap or PNG data). */
private fun ico(images: List<Pair<Int, ByteArray>>): ByteArray {
    val header = ByteBuffer.allocate(6 + 16 * images.size).order(ByteOrder.LITTLE_ENDIAN)
    header.putShort(0).putShort(1).putShort(images.size.toShort())
    var offset = header.capacity()
    for ((size, data) in images) {
        val side = if (size >= 256) 0 else size // 0 means 256
        header.put(side.toByte()).put(side.toByte()).put(0).put(0)
        header.putShort(1).putShort(32)
        header.putInt(data.size).putInt(offset)
        offset += data.size
    }
    return ByteArrayOutputStream().apply {
        write(header.array())
        images.forEach { write(it.second) }
    }.toByteArray()
}
