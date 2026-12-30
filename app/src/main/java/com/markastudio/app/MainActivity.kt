package com.markastudio.app

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {
    private val pickInput = 10
    private val pickLogo = 11
    private var inputUri: Uri? = null
    private var logoUri: Uri? = null
    private lateinit var status: TextView
    private lateinit var watermark: EditText
    private lateinit var opacity: SeekBar
    private lateinit var scale: SeekBar
    private lateinit var position: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(247, 248, 252))
        }
        page.addView(TextView(this).apply {
            text = "Marka Studio"
            textSize = 29f
            setTextColor(Color.rgb(25, 43, 74))
            gravity = Gravity.CENTER_HORIZONTAL
        })
        page.addView(TextView(this).apply {
            text = "أضف علامتك المائية إلى ملفاتك"
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 8, 0, 20)
        })
        page.addView(makeButton("اختيار ملف PDF أو صورة") { choose(pickInput, "*/*") })
        page.addView(makeButton("رفع شعار PNG أو JPG (اختياري)") { choose(pickLogo, "image/*") })
        page.addView(label("نص العلامة المائية"))
        watermark = EditText(this).apply { hint = "اكتب اسمك أو علامتك"; setSingleLine(true) }
        page.addView(watermark)
        page.addView(label("الشفافية"))
        opacity = SeekBar(this).apply { max = 100; progress = 28 }
        page.addView(opacity)
        page.addView(label("حجم العلامة"))
        scale = SeekBar(this).apply { max = 100; progress = 35 }
        page.addView(scale)
        page.addView(label("موضع العلامة"))
        position = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("منتصف الصفحة", "أعلى اليمين", "أعلى اليسار", "أسفل اليمين", "أسفل اليسار"))
        }
        page.addView(position)
        page.addView(makeButton("تصدير نسخة بعلامتي") { exportFile() })
        status = TextView(this).apply {
            text = "اختر ملفاً للبدء."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 18, 0, 0)
        }
        page.addView(status)
        page.addView(TextView(this).apply {
            text = "يتم حفظ نسخة جديدة ولا يتم تعديل الملف الأصلي. استخدم البرنامج مع الملفات التي تملك حق تعديلها."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 24, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setPadding(0, 14, 0, 4)
    }

    private fun makeButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 7 }
    }

    private fun choose(code: Int, mime: String) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_MIME_TYPES, if (code == pickInput) arrayOf("application/pdf", "image/png", "image/jpeg") else arrayOf("image/png", "image/jpeg"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(i, code)
    }

    @Deprecated("Legacy result handler")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        if (requestCode == pickInput) {
            inputUri = uri
            status.text = "تم اختيار الملف: ${uri.lastPathSegment ?: "ملف"}"
        } else if (requestCode == pickLogo) {
            logoUri = uri
            status.text = "تم اختيار الشعار."
        }
    }

    private fun exportFile() {
        val source = inputUri ?: run { status.text = "اختر ملفاً أولاً."; return }
        val name = watermark.text.toString().trim()
        if (logoUri == null && name.isEmpty()) { status.text = "اكتب نص العلامة أو ارفع صورة شعار."; return }
        try {
            val mime = contentResolver.getType(source) ?: ""
            val output = if (mime == "application/pdf" || source.toString().lowercase().endsWith(".pdf")) {
                exportPdf(source, name)
            } else {
                exportImage(source, name)
            }
            status.text = "تم إنشاء الملف: ${output.name}\nالمسار: ${output.absolutePath}"
        } catch (e: Exception) {
            status.text = "تعذر التصدير: ${e.localizedMessage ?: "خطأ غير معروف"}"
        }
    }

    private fun drawMark(canvas: Canvas, width: Float, height: Float, text: String) {
        val alpha = (opacity.progress * 2.55f).toInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; this.alpha = alpha; textSize = (width * (0.025f + scale.progress / 2500f)).coerceAtLeast(18f); typeface = Typeface.create("sans-serif", Typeface.BOLD) }
        val logo = logoUri?.let { contentResolver.openInputStream(it)?.use { stream -> BitmapFactory.decodeStream(stream) } }
        val x = when (position.selectedItemPosition) { 1,3 -> width * .68f; 2,4 -> width * .05f; else -> (width * .5f) }
        val y = when (position.selectedItemPosition) { 1,2 -> height * .12f; 3,4 -> height * .92f; else -> height * .52f }
        if (logo != null) {
            val maxW = width * (.12f + scale.progress / 125f)
            val ratio = maxW / logo.width
            val dst = RectF(x - maxW/2, y - logo.height*ratio/2, x + maxW/2, y + logo.height*ratio/2)
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.alpha = alpha }
            canvas.drawBitmap(logo, null, dst, lp)
            logo.recycle()
        } else {
            paint.textAlign = when (position.selectedItemPosition) { 1,3 -> Paint.Align.RIGHT; 2,4 -> Paint.Align.LEFT; else -> Paint.Align.CENTER }
            canvas.drawText(text, x, y, paint)
        }
    }

    private fun exportImage(uri: Uri, text: String): File {
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: error("تعذرت قراءة الصورة")
        val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        bitmap.recycle()
        drawMark(Canvas(mutable), mutable.width.toFloat(), mutable.height.toFloat(), text)
        val out = File(getExternalFilesDir(null), "MarkaStudio_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { mutable.compress(Bitmap.CompressFormat.PNG, 100, it) }
        mutable.recycle()
        return out
    }

    private fun exportPdf(uri: Uri, text: String): File {
        val pfd = contentResolver.openFileDescriptor(uri, "r") ?: error("تعذر فتح PDF")
        val renderer = android.graphics.pdf.PdfRenderer(pfd)
        val pdf = PdfDocument()
        try {
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                page.close()
                val info = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, i + 1).create()
                val outPage = pdf.startPage(info)
                outPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                drawMark(outPage.canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), text)
                pdf.finishPage(outPage)
                bitmap.recycle()
            }
        } finally {
            renderer.close()
            pfd.close()
        }
        val out = File(getExternalFilesDir(null), "MarkaStudio_${System.currentTimeMillis()}.pdf")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }
}
