package com.kumhomarine.voyagelog.map

import android.content.Context
import android.graphics.Color
import android.util.Log
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.*
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.VectorSource
import java.io.File

/**
 * VoyageLog 전용 area(해역/면) 지도 로더.
 * 차트플로터와 동일한 area PMTiles를 사용하여 해역·육지 구분 표시.
 *
 * PMTiles 파일 경로 (우선순위):
 * 1. assets/pmtiles/areaMapTiles.pmtiles
 * 2. getExternalFilesDir()/charts/pmtiles/ 내 *area*.pmtiles
 * 3. 없으면 데모 타일로 fallback
 */
object AreaMapLoader {

    private const val TAG = "[AreaMapLoader]"
    private const val AREA_SOURCE_NAME = "areaTiles-source"
    private const val AREA_SOURCE_LAYER = "area_map"

    private val areaColorMapping = mapOf(
        160 to Color.parseColor("#C3FFFD"),
        11 to Color.parseColor("#00FFFA"),
        62 to Color.parseColor("#079CFF"),
        68 to Color.parseColor("#07E0FF"),
        74 to Color.parseColor("#079CFF80"),
        131 to Color.parseColor("#07FDFF91"),
        14 to Color.parseColor("#FFFFF8CA")
    )

    private val bdrColorMapping = mapOf(
        0 to Color.parseColor("#000000"),
        1 to Color.parseColor("#000080"),
        2 to Color.parseColor("#008000"),
        3 to Color.parseColor("#008080"),
        4 to Color.parseColor("#800000"),
        5 to Color.parseColor("#800080"),
        6 to Color.parseColor("#808000"),
        7 to Color.parseColor("#C0C0C0"),
        8 to Color.parseColor("#808080"),
        9 to Color.parseColor("#0000FF"),
        10 to Color.parseColor("#00FF00"),
        11 to Color.parseColor("#00FFFF"),
        12 to Color.parseColor("#FF0000"),
        13 to Color.parseColor("#FF00FF"),
        14 to Color.parseColor("#FFFF00"),
        15 to Color.parseColor("#FFFFFF"),
        255 to Color.TRANSPARENT
    )

    /**
     * area PMTiles를 로드하여 지도에 적용.
     * area 파일이 없으면 onFallbackToDemo 호출 (데모 타일 등).
     * @param onStyleLoaded area 적용 시 스타일 로드 완료 후 호출
     */
    fun loadAreaMap(
        context: Context,
        map: MapLibreMap,
        onFallbackToDemo: () -> Unit = {},
        onStyleLoaded: () -> Unit = {}
    ) {
        val areaFile = findAreaPmtilesFile(context)
        if (areaFile != null) {
            Log.d(TAG, "area PMTiles 로드: ${areaFile.absolutePath}")
            applyAreaStyle(map, areaFile, onStyleLoaded)
        } else {
            Log.d(TAG, "area PMTiles 없음, 데모 타일 사용")
            onFallbackToDemo()
        }
    }

    private fun findAreaPmtilesFile(context: Context): File? {
        // 1. assets/pmtiles/areaMapTiles.pmtiles
        try {
            context.assets.open("pmtiles/areaMapTiles.pmtiles").use { }
            val outDir = File(context.filesDir, "pmtiles").apply { mkdirs() }
            val out = File(outDir, "areaMapTiles.pmtiles")
            if (!out.exists() || out.length() == 0L) {
                context.assets.open("pmtiles/areaMapTiles.pmtiles").use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
            }
            return out
        } catch (_: Exception) { }

        // 2. 외부 charts/pmtiles/ 에서 area 관련 파일
        val chartsDir = File(context.getExternalFilesDir(null), "charts/pmtiles")
        if (chartsDir.exists()) {
            chartsDir.listFiles()?.firstOrNull { it.name.contains("area", ignoreCase = true) && it.name.endsWith(".pmtiles") }
                ?.let { return it }
        }

        return null
    }

    private fun applyAreaStyle(map: MapLibreMap, areaFile: File, onStyleLoaded: () -> Unit = {}) {
        val styleJson = """
            {
                "version": 8,
                "glyphs": "https://demotiles.maplibre.org/font/{fontstack}/{range}.pbf",
                "sources": {},
                "layers": [
                    {
                        "id": "background",
                        "type": "background",
                        "paint": { "background-color": "#FFFFFF" }
                    }
                ]
            }
        """.trimIndent()

        map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
            try {
                val pmtilesUrl = "pmtiles://file://${areaFile.absolutePath}"
                val source = VectorSource(AREA_SOURCE_NAME, pmtilesUrl)
                style.addSource(source)

                val fillColorExpr = match(
                    toNumber(coalesce(get("BFR_COLOR"), get("COLOR"), get("LAYER"))),
                    *areaColorMapping.entries.flatMap {
                        listOf(literal(it.key), color(it.value))
                    }.toTypedArray(),
                    color(Color.parseColor("#FFFFFFFF"))
                )

                style.addLayer(
                    FillLayer("$AREA_SOURCE_NAME-areas", AREA_SOURCE_NAME).apply {
                        setSourceLayer(AREA_SOURCE_LAYER)
                        setMinZoom(0f)
                        setMaxZoom(24f)
                        setProperties(
                            PropertyFactory.fillColor(fillColorExpr),
                            PropertyFactory.fillOpacity(0.6f)
                        )
                    }
                )

                val lineColorExpr = match(
                    toNumber(coalesce(get("BDR_COLOR"))),
                    *bdrColorMapping.entries.flatMap {
                        listOf(literal(it.key), color(it.value))
                    }.toTypedArray(),
                    color(Color.parseColor("#000000"))
                )

                style.addLayer(
                    LineLayer("$AREA_SOURCE_NAME-lines", AREA_SOURCE_NAME).apply {
                        setSourceLayer(AREA_SOURCE_LAYER)
                        setProperties(
                            PropertyFactory.lineColor(lineColorExpr),
                            PropertyFactory.lineWidth(0.2f)
                        )
                    }
                )
                Log.d(TAG, "area 레이어 적용 완료")
                onStyleLoaded()
            } catch (e: Exception) {
                Log.e(TAG, "area 레이어 적용 실패: ${e.message}")
            }
        }
    }
}
