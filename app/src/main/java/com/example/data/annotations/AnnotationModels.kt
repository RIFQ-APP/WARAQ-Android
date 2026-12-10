package com.example.data.annotations

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class InkToolType {
    FREEHAND, INK_PEN, PENCIL, HIGHLIGHTER, CRAYON, CALLIGRAPHY
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f
)

data class DrawStroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: InkToolType = InkToolType.INK_PEN,
    val colorArgb: Long = 0xFF171D2EL,
    val widthNorm: Float = 0.005f,
    val alpha: Float = 1.0f,
    val points: List<StrokePoint> = emptyList()
)

enum class AnnotationItemType {
    TEXT_BOX,
    STICKY_NOTE,
    ARROW,
    LINE,
    RECTANGLE,
    OVAL,
    CHECK_MARK,
    CROSS_MARK,
    NUMBER_BADGE,
    EDUCATIONAL_STICKER,
    SIDE_COMMENT,
    TEXT_HIGHLIGHT,
    TEXT_UNDERLINE,
    TEXT_STRIKETHROUGH,
    TEXT_SQUIGGLY,
    IMAGE_OVERLAY,
    SIGNATURE,
    DATE_STAMP,
    HYPERLINK,
    CHECKBOX,
    ORIGINAL_TEXT_EDIT,
    WATERMARK
}

data class AnnotationItem(
    val id: String = UUID.randomUUID().toString(),
    val type: AnnotationItemType,
    val x: Float,
    val y: Float,
    val width: Float = 0.25f,
    val height: Float = 0.08f,
    val rotationDeg: Float = 0f,
    val colorArgb: Long = 0xFF1E3A8AL,
    val alpha: Float = 1.0f,
    val strokeWidthNorm: Float = 0.004f,
    val text: String = "",
    val checked: Boolean = false,
    val numberValue: Int = 1,
    val url: String = "",
    val imagePath: String = "",
    val stickerKey: String = "",
    val fontSizeSp: Float = 14f,
    val bold: Boolean = false
)

data class PageAnnotations(
    val strokes: List<DrawStroke> = emptyList(),
    val items: List<AnnotationItem> = emptyList()
) {
    fun isEmpty(): Boolean = strokes.isEmpty() && items.isEmpty()

    companion object {
        fun strokesToJson(strokes: List<DrawStroke>): String {
            val arr = JSONArray()
            strokes.forEach { s ->
                val pts = JSONArray()
                s.points.forEach { p ->
                    pts.put(JSONObject().apply {
                        put("x", p.x.toDouble())
                        put("y", p.y.toDouble())
                        put("p", p.pressure.toDouble())
                    })
                }
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("tool", s.tool.name)
                    put("color", s.colorArgb)
                    put("width", s.widthNorm.toDouble())
                    put("alpha", s.alpha.toDouble())
                    put("points", pts)
                })
            }
            return arr.toString()
        }

        fun strokesFromJson(raw: String): List<DrawStroke> {
            if (raw.isBlank() || raw == "[]") return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    val ptsArr = obj.optJSONArray("points") ?: JSONArray()
                    val pts = (0 until ptsArr.length()).map { j ->
                        val p = ptsArr.getJSONObject(j)
                        StrokePoint(
                            x = p.optDouble("x", 0.0).toFloat(),
                            y = p.optDouble("y", 0.0).toFloat(),
                            pressure = p.optDouble("p", 0.5).toFloat()
                        )
                    }
                    DrawStroke(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        tool = InkToolType.entries.firstOrNull { it.name == obj.optString("tool") }
                            ?: InkToolType.INK_PEN,
                        colorArgb = obj.optLong("color", 0xFF171D2EL),
                        widthNorm = obj.optDouble("width", 0.005).toFloat(),
                        alpha = obj.optDouble("alpha", 1.0).toFloat(),
                        points = pts
                    )
                }
            }.getOrElse { emptyList() }
        }

        fun itemsToJson(items: List<AnnotationItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.name)
                    put("x", item.x.toDouble())
                    put("y", item.y.toDouble())
                    put("w", item.width.toDouble())
                    put("h", item.height.toDouble())
                    put("rot", item.rotationDeg.toDouble())
                    put("color", item.colorArgb)
                    put("alpha", item.alpha.toDouble())
                    put("sw", item.strokeWidthNorm.toDouble())
                    put("text", item.text)
                    put("checked", item.checked)
                    put("num", item.numberValue)
                    put("url", item.url)
                    put("img", item.imagePath)
                    put("sticker", item.stickerKey)
                    put("fs", item.fontSizeSp.toDouble())
                    put("bold", item.bold)
                })
            }
            return arr.toString()
        }

        fun itemsFromJson(raw: String): List<AnnotationItem> {
            if (raw.isBlank() || raw == "[]") return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.getJSONObject(i)
                    val type = AnnotationItemType.entries.firstOrNull { it.name == obj.optString("type") }
                        ?: return@mapNotNull null
                    AnnotationItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        type = type,
                        x = obj.optDouble("x", 0.1).toFloat(),
                        y = obj.optDouble("y", 0.1).toFloat(),
                        width = obj.optDouble("w", 0.25).toFloat(),
                        height = obj.optDouble("h", 0.08).toFloat(),
                        rotationDeg = obj.optDouble("rot", 0.0).toFloat(),
                        colorArgb = obj.optLong("color", 0xFF1E3A8AL),
                        alpha = obj.optDouble("alpha", 1.0).toFloat(),
                        strokeWidthNorm = obj.optDouble("sw", 0.004).toFloat(),
                        text = obj.optString("text", ""),
                        checked = obj.optBoolean("checked", false),
                        numberValue = obj.optInt("num", 1),
                        url = obj.optString("url", ""),
                        imagePath = obj.optString("img", ""),
                        stickerKey = obj.optString("sticker", ""),
                        fontSizeSp = obj.optDouble("fs", 14.0).toFloat(),
                        bold = obj.optBoolean("bold", false)
                    )
                }
            }.getOrElse { emptyList() }
        }
    }
}
