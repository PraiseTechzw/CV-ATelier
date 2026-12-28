package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.pdfStudioDataStore by preferencesDataStore(name = "pdf_studio_offline")

enum class PdfReadingFilter(val label: String) {
    ORIGINAL("Original"),
    SEPIA("Warm"),
    NIGHT("Night"),
    HIGH_CONTRAST("Crisp");

    companion object {
        fun safeFrom(raw: String?): PdfReadingFilter =
            entries.firstOrNull { it.name == raw } ?: ORIGINAL
    }
}

enum class PdfViewMode(val label: String) {
    SINGLE("Single"),
    CONTINUOUS("Scroll");

    companion object {
        fun safeFrom(raw: String?): PdfViewMode =
            entries.firstOrNull { it.name == raw } ?: SINGLE
    }
}

enum class PdfToolKind(val label: String) {
    HIGHLIGHTER("Highlight"),
    PEN("Pen"),
}

data class NormalizedPoint(val x: Float, val y: Float)

data class PdfStroke(
    val tool: PdfToolKind,
    val colorArgb: Long,
    val strokeWidthNorm: Float,
    val points: List<NormalizedPoint>,
)

data class PdfTextNote(
    val id: String,
    val xNorm: Float,
    val yNorm: Float,
    val text: String,
    val colorArgb: Long = 0xFFFDE68AL,
)

data class PdfSignaturePlacement(
    val id: String,
    val xNorm: Float,
    val yNorm: Float,
    val widthNorm: Float = 0.28f,
    val heightNorm: Float = 0.085f,
    val colorArgb: Long = 0xFF0F172AL,
)

data class OfflineDocState(
    val lastPageIndex: Int = 0,
    val rotationDegrees: Int = 0,
    val filter: PdfReadingFilter = PdfReadingFilter.ORIGINAL,
    val viewMode: PdfViewMode = PdfViewMode.SINGLE,
    val bookmarkedPages: Set<Int> = emptySet(),
    val annotationsByPage: Map<Int, List<PdfStroke>> = emptyMap(),
    val notesByPage: Map<Int, List<PdfTextNote>> = emptyMap(),
    val signaturesByPage: Map<Int, List<PdfSignaturePlacement>> = emptyMap(),
    val savedSignatureStrokes: List<PdfStroke> = emptyList(),
    val pageOrder: List<Int> = emptyList(),
    val hiddenPages: Set<Int> = emptySet(),
)

/**
 * 100% offline local persistence for PDF viewer state, bookmarks, reading filters,
 * rotation, normalized vector annotations (highlighter + ink pen), sticky text notes,
 * reusable handwritten signature stamps, and custom page ordering/visibility.
 */
class OfflineDocStore(private val context: Context) {

    private val annotationsDir: File
        get() = File(context.filesDir, "annotations").apply { mkdirs() }

    private val signatureFile: File
        get() = File(annotationsDir, "_signature.json")

    private fun safeKey(docId: String): String =
        docId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "default_doc" }

    private fun annotationFile(docId: String): File =
        File(annotationsDir, "${safeKey(docId)}.json")

    suspend fun loadDocState(docId: String): OfflineDocState = withContext(Dispatchers.IO) {
        val k = safeKey(docId)
        val prefs = runCatching { context.pdfStudioDataStore.data.first() }.getOrNull()
        val lastPage = prefs?.get(intPreferencesKey("last_page_$k")) ?: 0
        val rotation = prefs?.get(intPreferencesKey("rotation_$k")) ?: 0
        val filterRaw = prefs?.get(stringPreferencesKey("filter_$k"))
        val modeRaw = prefs?.get(stringPreferencesKey("mode_$k"))
        val bookmarksRaw = prefs?.get(stringPreferencesKey("bookmarks_$k")).orEmpty()
        val bookmarks = bookmarksRaw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .toSet()
        val orderRaw = prefs?.get(stringPreferencesKey("page_order_$k")).orEmpty()
        val pageOrder = orderRaw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .distinct()
        val hiddenRaw = prefs?.get(stringPreferencesKey("hidden_pages_$k")).orEmpty()
        val hiddenPages = hiddenRaw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .toSet()

        val payload = loadDocPayload(docId)
        val savedSig = loadSignatureStrokes()

        OfflineDocState(
            lastPageIndex = lastPage.coerceAtLeast(0),
            rotationDegrees = ((rotation % 360) + 360) % 360,
            filter = PdfReadingFilter.safeFrom(filterRaw),
            viewMode = PdfViewMode.safeFrom(modeRaw),
            bookmarkedPages = bookmarks,
            annotationsByPage = payload.strokes,
            notesByPage = payload.notes,
            signaturesByPage = payload.signatures,
            savedSignatureStrokes = savedSig,
            pageOrder = pageOrder,
            hiddenPages = hiddenPages,
        )
    }

    suspend fun saveLastPage(docId: String, pageIndex: Int) {
        val k = safeKey(docId)
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[intPreferencesKey("last_page_$k")] = pageIndex.coerceAtLeast(0)
            }
        }
    }

    suspend fun saveRotation(docId: String, degrees: Int) {
        val k = safeKey(docId)
        val normalized = ((degrees % 360) + 360) % 360
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[intPreferencesKey("rotation_$k")] = normalized
            }
        }
    }

    suspend fun saveFilter(docId: String, filter: PdfReadingFilter) {
        val k = safeKey(docId)
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[stringPreferencesKey("filter_$k")] = filter.name
            }
        }
    }

    suspend fun saveViewMode(docId: String, mode: PdfViewMode) {
        val k = safeKey(docId)
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[stringPreferencesKey("mode_$k")] = mode.name
            }
        }
    }

    suspend fun saveBookmarks(docId: String, bookmarks: Set<Int>) {
        val k = safeKey(docId)
        val encoded = bookmarks.filter { it >= 0 }.sorted().joinToString(",")
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[stringPreferencesKey("bookmarks_$k")] = encoded
            }
        }
    }

    suspend fun savePageLayout(docId: String, pageOrder: List<Int>, hiddenPages: Set<Int>) {
        val k = safeKey(docId)
        val orderEncoded = pageOrder.filter { it >= 0 }.distinct().joinToString(",")
        val hiddenEncoded = hiddenPages.filter { it >= 0 }.sorted().joinToString(",")
        runCatching {
            context.pdfStudioDataStore.edit { prefs ->
                prefs[stringPreferencesKey("page_order_$k")] = orderEncoded
                prefs[stringPreferencesKey("hidden_pages_$k")] = hiddenEncoded
            }
        }
    }

    suspend fun saveSignatureStrokes(strokes: List<PdfStroke>) = withContext(Dispatchers.IO) {
        runCatching {
            if (strokes.isEmpty()) {
                if (signatureFile.exists()) signatureFile.delete()
            } else {
                signatureFile.writeText(encodeStrokes(strokes).toString())
            }
        }
    }

    private fun loadSignatureStrokes(): List<PdfStroke> {
        if (!signatureFile.exists()) return emptyList()
        return runCatching {
            decodeStrokes(JSONArray(signatureFile.readText()))
        }.getOrDefault(emptyList())
    }

    suspend fun saveAnnotations(
        docId: String,
        annotationsByPage: Map<Int, List<PdfStroke>>,
        notesByPage: Map<Int, List<PdfTextNote>>? = null,
        signaturesByPage: Map<Int, List<PdfSignaturePlacement>>? = null,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val existing = if (notesByPage == null || signaturesByPage == null) loadDocPayload(docId) else null
            writeDocPayload(
                docId = docId,
                strokes = annotationsByPage,
                notes = notesByPage ?: existing?.notes.orEmpty(),
                signatures = signaturesByPage ?: existing?.signatures.orEmpty(),
            )
        }
    }

    suspend fun saveDocOverlays(
        docId: String,
        annotationsByPage: Map<Int, List<PdfStroke>>,
        notesByPage: Map<Int, List<PdfTextNote>>,
        signaturesByPage: Map<Int, List<PdfSignaturePlacement>>,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            writeDocPayload(docId, annotationsByPage, notesByPage, signaturesByPage)
        }
    }

    private data class DocOverlayPayload(
        val strokes: Map<Int, List<PdfStroke>> = emptyMap(),
        val notes: Map<Int, List<PdfTextNote>> = emptyMap(),
        val signatures: Map<Int, List<PdfSignaturePlacement>> = emptyMap(),
    )

    private fun writeDocPayload(
        docId: String,
        strokes: Map<Int, List<PdfStroke>>,
        notes: Map<Int, List<PdfTextNote>>,
        signatures: Map<Int, List<PdfSignaturePlacement>>,
    ) {
        val allNonEmpty = strokes.any { it.value.isNotEmpty() } ||
            notes.any { it.value.isNotEmpty() } ||
            signatures.any { it.value.isNotEmpty() }
        val target = annotationFile(docId)
        if (!allNonEmpty) {
            if (target.exists()) target.delete()
            return
        }
        val root = JSONObject()
        root.put("_v", 2)

        val strokesObj = JSONObject()
        strokes.forEach { (pageIdx, pageStrokes) ->
            if (pageStrokes.isNotEmpty()) {
                strokesObj.put(pageIdx.toString(), encodeStrokes(pageStrokes))
            }
        }
        root.put("strokes", strokesObj)

        val notesObj = JSONObject()
        notes.forEach { (pageIdx, pageNotes) ->
            if (pageNotes.isNotEmpty()) {
                val arr = JSONArray()
                pageNotes.forEach { note ->
                    val obj = JSONObject()
                    obj.put("id", note.id)
                    obj.put("x", note.xNorm.coerceIn(0f, 1f).toDouble())
                    obj.put("y", note.yNorm.coerceIn(0f, 1f).toDouble())
                    obj.put("text", note.text)
                    obj.put("color", note.colorArgb)
                    arr.put(obj)
                }
                notesObj.put(pageIdx.toString(), arr)
            }
        }
        root.put("notes", notesObj)

        val sigsObj = JSONObject()
        signatures.forEach { (pageIdx, pageSigs) ->
            if (pageSigs.isNotEmpty()) {
                val arr = JSONArray()
                pageSigs.forEach { sig ->
                    val obj = JSONObject()
                    obj.put("id", sig.id)
                    obj.put("x", sig.xNorm.coerceIn(0f, 1f).toDouble())
                    obj.put("y", sig.yNorm.coerceIn(0f, 1f).toDouble())
                    obj.put("w", sig.widthNorm.coerceIn(0.08f, 0.7f).toDouble())
                    obj.put("h", sig.heightNorm.coerceIn(0.03f, 0.3f).toDouble())
                    obj.put("color", sig.colorArgb)
                    arr.put(obj)
                }
                sigsObj.put(pageIdx.toString(), arr)
            }
        }
        root.put("signatures", sigsObj)

        target.writeText(root.toString())
    }

    private fun loadDocPayload(docId: String): DocOverlayPayload {
        val file = annotationFile(docId)
        if (!file.exists()) return DocOverlayPayload()
        return runCatching {
            val root = JSONObject(file.readText())
            if (!root.has("_v")) {
                val strokes = mutableMapOf<Int, List<PdfStroke>>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val pageIdx = k.toIntOrNull() ?: continue
                    val arr = root.optJSONArray(k) ?: continue
                    val decoded = decodeStrokes(arr)
                    if (decoded.isNotEmpty()) strokes[pageIdx] = decoded
                }
                return@runCatching DocOverlayPayload(strokes = strokes)
            }

            val strokes = mutableMapOf<Int, List<PdfStroke>>()
            root.optJSONObject("strokes")?.let { sObj ->
                val keys = sObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val pageIdx = k.toIntOrNull() ?: continue
                    val arr = sObj.optJSONArray(k) ?: continue
                    val decoded = decodeStrokes(arr)
                    if (decoded.isNotEmpty()) strokes[pageIdx] = decoded
                }
            }

            val notes = mutableMapOf<Int, List<PdfTextNote>>()
            root.optJSONObject("notes")?.let { nObj ->
                val keys = nObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val pageIdx = k.toIntOrNull() ?: continue
                    val arr = nObj.optJSONArray(k) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val text = obj.optString("text", "").trim()
                            if (text.isEmpty()) continue
                            add(
                                PdfTextNote(
                                    id = obj.optString("id", "note_${pageIdx}_$i"),
                                    xNorm = obj.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                                    yNorm = obj.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                                    text = text,
                                    colorArgb = obj.optLong("color", 0xFFFDE68AL),
                                ),
                            )
                        }
                    }
                    if (list.isNotEmpty()) notes[pageIdx] = list
                }
            }

            val sigs = mutableMapOf<Int, List<PdfSignaturePlacement>>()
            root.optJSONObject("signatures")?.let { gObj ->
                val keys = gObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val pageIdx = k.toIntOrNull() ?: continue
                    val arr = gObj.optJSONArray(k) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            add(
                                PdfSignaturePlacement(
                                    id = obj.optString("id", "sig_${pageIdx}_$i"),
                                    xNorm = obj.optDouble("x", 0.65).toFloat().coerceIn(0f, 1f),
                                    yNorm = obj.optDouble("y", 0.85).toFloat().coerceIn(0f, 1f),
                                    widthNorm = obj.optDouble("w", 0.28).toFloat().coerceIn(0.08f, 0.7f),
                                    heightNorm = obj.optDouble("h", 0.085).toFloat().coerceIn(0.03f, 0.3f),
                                    colorArgb = obj.optLong("color", 0xFF0F172AL),
                                ),
                            )
                        }
                    }
                    if (list.isNotEmpty()) sigs[pageIdx] = list
                }
            }

            DocOverlayPayload(strokes = strokes, notes = notes, signatures = sigs)
        }.getOrDefault(DocOverlayPayload())
    }

    private fun encodeStrokes(strokes: List<PdfStroke>): JSONArray {
        val arr = JSONArray()
        strokes.forEach { stroke ->
            val obj = JSONObject()
            obj.put("tool", stroke.tool.name)
            obj.put("color", stroke.colorArgb)
            obj.put("width", stroke.strokeWidthNorm.toDouble())
            val pts = JSONArray()
            stroke.points.forEach { pt ->
                val pArr = JSONArray()
                pArr.put(pt.x.coerceIn(0f, 1f).toDouble())
                pArr.put(pt.y.coerceIn(0f, 1f).toDouble())
                pts.put(pArr)
            }
            obj.put("points", pts)
            arr.put(obj)
        }
        return arr
    }

    private fun decodeStrokes(arr: JSONArray): List<PdfStroke> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val tool = runCatching {
                PdfToolKind.valueOf(obj.optString("tool", PdfToolKind.HIGHLIGHTER.name))
            }.getOrDefault(PdfToolKind.HIGHLIGHTER)
            val color = obj.optLong("color", 0xFFF59E0BL)
            val width = obj.optDouble("width", 0.032).toFloat().coerceIn(0.002f, 0.12f)
            val ptsArr = obj.optJSONArray("points") ?: continue
            val pts = buildList {
                for (j in 0 until ptsArr.length()) {
                    val pair = ptsArr.optJSONArray(j) ?: continue
                    if (pair.length() < 2) continue
                    add(
                        NormalizedPoint(
                            x = pair.optDouble(0, 0.0).toFloat().coerceIn(0f, 1f),
                            y = pair.optDouble(1, 0.0).toFloat().coerceIn(0f, 1f),
                        ),
                    )
                }
            }
            if (pts.isNotEmpty()) add(PdfStroke(tool, color, width, pts))
        }
    }
}
