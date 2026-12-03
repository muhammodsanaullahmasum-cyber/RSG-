package com.example.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.webkit.WebView
import android.webkit.WebViewClient
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.viewmodel.RsgUiState
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToLong

data class SavedPdfResult(
    val success: Boolean,
    val uri: Uri? = null,
    val displayLocation: String = "",
    val fileName: String = "",
    val errorMessage: String? = null
)

object PhoneDownloadManager {

    fun numberToWords(amount: Double): String {
        val whole = amount.roundToLong().coerceAtLeast(0L)
        if (whole == 0L) return "Zero Only"

        val units = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
            "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf(
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
        )

        fun convertBelowThousand(n: Long): String {
            return when {
                n == 0L -> ""
                n < 20L -> units[n.toInt()]
                n < 100L -> {
                    val t = tens[(n / 10).toInt()]
                    val u = units[(n % 10).toInt()]
                    if (u.isEmpty()) t else "$t $u"
                }
                else -> {
                    val h = "${units[(n / 100).toInt()]} Hundred"
                    val rem = convertBelowThousand(n % 100)
                    if (rem.isEmpty()) h else "$h $rem"
                }
            }
        }

        val parts = mutableListOf<String>()
        var remaining = whole
        val crore = remaining / 10_000_000L
        remaining %= 10_000_000L
        val lakh = remaining / 100_000L
        remaining %= 100_000L
        val thousand = remaining / 1_000L
        remaining %= 1_000L

        if (crore > 0) parts.add("${convertBelowThousand(crore)} Crore")
        if (lakh > 0) parts.add("${convertBelowThousand(lakh)} Lakh")
        if (thousand > 0) parts.add("${convertBelowThousand(thousand)} Thousand")
        if (remaining > 0) parts.add(convertBelowThousand(remaining))

        return "${parts.joinToString(" ")} Only"
    }

    /**
     * Generates a real, high-resolution A4 Official Money Receipt PDF file in memory using Android's
     * native PdfDocument API. Includes both the specific receipt voucher AND the complete
     * "কে কত টাকা জমা দিল এবং কত টাকা খরচ হইলো" (Deposit & Expense Summary) ledger table!
     */
    fun buildOfficialReceiptPdfBytes(
        context: Context,
        receipt: OfficialReceiptData,
        currencySymbol: String,
        uiState: RsgUiState? = null
    ): ByteArray {
        val document = PdfDocument()
        // Standard A4 page at 72 DPI: 595 x 842
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun drawPageFrameAndFooter(targetCanvas: Canvas, pg: Int) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F8FAFC")
            targetCanvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.parseColor("#D4AF37")
            targetCanvas.drawRoundRect(RectF(20f, 20f, pageWidth - 20f, pageHeight - 20f), 14f, 14f, paint)

            paint.strokeWidth = 1f
            paint.color = Color.parseColor("#0F172A")
            targetCanvas.drawRoundRect(RectF(25f, 25f, pageWidth - 25f, pageHeight - 25f), 10f, 10f, paint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.parseColor("#64748B")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 9f
            targetCanvas.drawText(
                "Computer Generated Official Receipt • Rising Star Group (RSG Business Manager) • Page $pg • ${SecurityUtils.currentDateString()} ${SecurityUtils.currentTimeString()}",
                pageWidth / 2f,
                pageHeight - 32f,
                textPaint
            )
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawTwoColumnHeaders(targetCanvas: Canvas, yPos: Float): Float {
            val leftX = 36f
            val midX = 294f
            val rightX = pageWidth - 36f
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#065F46")
            targetCanvas.drawRect(leftX, yPos, midX - 4f, yPos + 22f, paint)
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = Color.WHITE
            textPaint.textSize = 9.5f
            targetCanvas.drawText("MEMBER DEPOSITS (কে কত টাকা জমা দিল)", leftX + 8f, yPos + 15f, textPaint)

            paint.color = Color.parseColor("#9F1239")
            targetCanvas.drawRect(midX + 4f, yPos, rightX, yPos + 22f, paint)
            targetCanvas.drawText("EXPENSE VOUCHERS (কত টাকা খরচ হইলো)", midX + 12f, yPos + 15f, textPaint)
            return yPos + 22f
        }

        fun startContinuationPage(subtitle: String): Float {
            document.finishPage(page)
            pageNum += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            drawPageFrameAndFooter(canvas, pageNum)

            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#0B0F19")
            canvas.drawRoundRect(RectF(32f, 32f, pageWidth - 32f, 76f), 10f, 10f, paint)
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = Color.parseColor("#FFD700")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 13f
            canvas.drawText("RISING STAR GROUP (RSG) — $subtitle (Page $pageNum)", 46f, 54f, textPaint)
            textPaint.color = Color.parseColor("#94A3B8")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 9.5f
            canvas.drawText("Receipt No: ${receipt.receiptNumber}  •  Date: ${receipt.date}", 46f, 68f, textPaint)
            return 86f
        }

        // 1. Page Background, Outer Gold Frame & Footer
        drawPageFrameAndFooter(canvas, pageNum)

        // 2. Top Luxury Dark & Gold Header Banner
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#0B0F19")
        val headerRect = RectF(32f, 32f, pageWidth - 32f, 126f)
        canvas.drawRoundRect(headerRect, 12f, 12f, paint)

        paint.color = Color.parseColor("#FFD700")
        canvas.drawRect(32f, 121f, pageWidth - 32f, 126f, paint)

        // Draw Official RSG Logo Circle on Left of Header
        paint.color = Color.WHITE
        canvas.drawCircle(80f, 78f, 31f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.parseColor("#FFD700")
        canvas.drawCircle(80f, 78f, 31f, paint)

        drawLogoOnPdfCanvas(
            context = context,
            canvas = canvas,
            left = 53f,
            top = 51f,
            right = 107f,
            bottom = 105f,
            paint = paint,
            textPaint = textPaint
        )

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = Color.parseColor("#FFD700")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 18f
        canvas.drawText("RISING STAR GROUP (RSG)", 125f, 62f, textPaint)

        textPaint.color = Color.WHITE
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 11.5f
        val receiptTypeTitle = if (receipt.isIncomeFlow) {
            "OFFICIAL DEPOSIT MONEY RECEIPT & FINANCIAL LEDGER"
        } else {
            "OFFICIAL EXPENSE / OUTFLOW VOUCHER & FINANCIAL LEDGER"
        }
        canvas.drawText(receiptTypeTitle, 125f, 82f, textPaint)

        textPaint.color = Color.parseColor("#94A3B8")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 10f
        canvas.drawText("Smart Management | Stronger Together • Verified Deposit & Expense Statement", 125f, 100f, textPaint)

        // 3. Receipt Badge & Metadata Bar
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#FEF9C3")
        canvas.drawRoundRect(RectF(36f, 136f, pageWidth - 36f, 182f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#EAB308")
        canvas.drawRoundRect(RectF(36f, 136f, pageWidth - 36f, 182f), 10f, 10f, paint)

        textPaint.color = Color.parseColor("#713F12")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10f
        canvas.drawText("RECEIPT NO:", 48f, 154f, textPaint)
        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 12.5f
        canvas.drawText(receipt.receiptNumber, 48f, 172f, textPaint)

        textPaint.color = Color.parseColor("#713F12")
        textPaint.textSize = 10f
        canvas.drawText("ISSUE DATE:", 235f, 154f, textPaint)
        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 12.5f
        canvas.drawText(receipt.date, 235f, 172f, textPaint)

        // Status Pill on Right
        paint.style = Paint.Style.FILL
        paint.color = if (receipt.isIncomeFlow) Color.parseColor("#059669") else Color.parseColor("#E11D48")
        canvas.drawRoundRect(RectF(405f, 144f, pageWidth - 48f, 174f), 15f, 15f, paint)
        textPaint.color = Color.WHITE
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 10.5f
        val badgeText = if (receipt.isIncomeFlow) "★ DEPOSIT: ${receipt.status}" else "★ EXPENSE: ${receipt.status}"
        canvas.drawText(badgeText.take(22), (405f + pageWidth - 48f) / 2f, 163f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        // 4. Member / Payer Information Box
        var currentY = 192f
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 106f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 106f), 10f, 10f, paint)

        fun drawFieldRow(label: String, value: String, yPos: Float) {
            textPaint.color = Color.parseColor("#64748B")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 10f
            canvas.drawText(label, 48f, yPos, textPaint)

            textPaint.color = Color.parseColor("#0F172A")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 11f
            canvas.drawText(value.take(64), 195f, yPos, textPaint)

            paint.style = Paint.Style.STROKE
            paint.color = Color.parseColor("#E2E8F0")
            paint.strokeWidth = 0.7f
            canvas.drawLine(48f, yPos + 6f, pageWidth - 48f, yPos + 6f, paint)
        }

        val nameLabel = if (receipt.isIncomeFlow) "DEPOSITED BY / MEMBER:" else "EXPENSE / PAID TO:"
        drawFieldRow(nameLabel, "${receipt.recipientName}  (${receipt.memberId})", currentY + 22f)
        val emailAndPhone = buildString {
            if (receipt.recipientEmail.isNotBlank()) append("Email: ${receipt.recipientEmail}   ")
            if (receipt.mobile.isNotBlank()) append("Mobile: ${receipt.mobile}")
            if (isEmpty()) append("Registered RSG Member Account")
        }
        drawFieldRow("GMAIL / CONTACT:", emailAndPhone, currentY + 46f)
        drawFieldRow("CATEGORY & METHOD:", "${receipt.receiptCategory}  •  ${receipt.paymentMethod}", currentY + 70f)
        drawFieldRow("REFERENCE / NOTES:", "${receipt.projectOrReference} — ${receipt.description}", currentY + 94f)

        // 5. Grand Total & Amount in Words Box
        currentY = 308f
        paint.style = Paint.Style.FILL
        paint.color = if (receipt.isIncomeFlow) Color.parseColor("#ECFDF5") else Color.parseColor("#FFF1F2")
        canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 62f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = if (receipt.isIncomeFlow) Color.parseColor("#10B981") else Color.parseColor("#F43F5E")
        paint.strokeWidth = 1.4f
        canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 62f), 10f, 10f, paint)

        textPaint.color = Color.parseColor("#0F172A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10f
        canvas.drawText("AMOUNT IN WORDS: ${numberToWords(receipt.amount).take(68)}", 48f, currentY + 24f, textPaint)

        textPaint.color = Color.parseColor("#475569")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        canvas.drawText(
            "Issued By: ${receipt.issuedBy}   •   Auto-Email Receipt: ${receipt.recipientEmail.ifBlank { "Verified" }}",
            48f,
            currentY + 46f,
            textPaint
        )

        val formattedAmt = SecurityUtils.formatCurrency(receipt.amount, currencySymbol)
        val signPrefix = if (receipt.isIncomeFlow) "+" else "-"
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = if (receipt.isIncomeFlow) Color.parseColor("#047857") else Color.parseColor("#BE123C")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 19f
        canvas.drawText("$signPrefix$formattedAmt", pageWidth - 48f, currentY + 40f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        // 6. Deposit vs Expense Complete Breakdown Section (multi-page paginated without truncation)
        currentY = 382f
        if (uiState != null) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#0F172A")
            canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 26f), 6f, 6f, paint)

            textPaint.color = Color.parseColor("#FFD700")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 10.5f
            canvas.drawText(
                "RSG COMPLETE DEPOSIT & EXPENSE SUMMARY (কে কত টাকা জমা দিল ও কত টাকা খরচ হলো)",
                48f,
                currentY + 17f,
                textPaint
            )
            currentY += 32f

            // Summary KPI Row
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F1F5F9")
            canvas.drawRoundRect(RectF(36f, currentY, pageWidth - 36f, currentY + 34f), 6f, 6f, paint)

            textPaint.textSize = 9.5f
            textPaint.color = Color.parseColor("#047857")
            canvas.drawText(
                "Total Deposit (জমা): +${SecurityUtils.formatCurrency(uiState.totalFund, currencySymbol)}",
                46f,
                currentY + 21f,
                textPaint
            )
            textPaint.color = Color.parseColor("#BE123C")
            canvas.drawText(
                "Total Expense (খরচ): -${SecurityUtils.formatCurrency(uiState.totalExpense, currencySymbol)}",
                228f,
                currentY + 21f,
                textPaint
            )
            textPaint.color = Color.parseColor("#0284C7")
            canvas.drawText(
                "Net Balance: ${SecurityUtils.formatCurrency(uiState.cashBalance, currencySymbol)}",
                418f,
                currentY + 21f,
                textPaint
            )
            currentY += 40f

            val leftX = 36f
            val midX = 294f
            val rightX = pageWidth - 36f

            currentY = drawTwoColumnHeaders(canvas, currentY)

            val depositRows = uiState.memberContributions
            val expenseRows = uiState.expenses
            val totalRows = maxOf(depositRows.size, expenseRows.size)

            for (i in 0 until totalRows) {
                if (currentY + 24f > pageHeight - 54f) {
                    currentY = startContinuationPage("DEPOSIT & EXPENSE LEDGER")
                    currentY = drawTwoColumnHeaders(canvas, currentY)
                }

                val rowY = currentY
                paint.style = Paint.Style.FILL
                paint.color = if (i % 2 == 0) Color.WHITE else Color.parseColor("#F8FAFC")
                canvas.drawRect(leftX, rowY, midX - 4f, rowY + 24f, paint)
                canvas.drawRect(midX + 4f, rowY, rightX, rowY + 24f, paint)

                // Left: Member Deposit
                val dep = depositRows.getOrNull(i)
                if (dep != null) {
                    textPaint.color = Color.parseColor("#0F172A")
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textPaint.textSize = 9f
                    canvas.drawText(
                        "${dep.member.name.take(18)} (${dep.member.memberId})",
                        leftX + 8f,
                        rowY + 15f,
                        textPaint
                    )
                    textPaint.textAlign = Paint.Align.RIGHT
                    textPaint.color = Color.parseColor("#059669")
                    canvas.drawText(
                        "+${SecurityUtils.formatCurrency(dep.totalAmount, currencySymbol)}",
                        midX - 10f,
                        rowY + 15f,
                        textPaint
                    )
                    textPaint.textAlign = Paint.Align.LEFT
                }

                // Right: Expense Item
                val exp = expenseRows.getOrNull(i)
                if (exp != null) {
                    textPaint.color = Color.parseColor("#0F172A")
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    textPaint.textSize = 8.5f
                    canvas.drawText(
                        "${exp.category.take(14)}: ${exp.description.take(16)}",
                        midX + 10f,
                        rowY + 15f,
                        textPaint
                    )
                    textPaint.textAlign = Paint.Align.RIGHT
                    textPaint.color = Color.parseColor("#E11D48")
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    canvas.drawText(
                        "-${SecurityUtils.formatCurrency(exp.amount, currencySymbol)}",
                        rightX - 8f,
                        rowY + 15f,
                        textPaint
                    )
                    textPaint.textAlign = Paint.Align.LEFT
                }

                currentY += 24f
            }
            currentY += 16f
        } else {
            currentY = 660f
        }

        // 7. Official Seal & Signatures Section (start new page cleanly if near bottom)
        if (currentY + 95f > pageHeight - 46f) {
            currentY = startContinuationPage("OFFICIAL SIGNATURES & VERIFICATION") + 16f
        }
        val sigY = if (pageNum == 1) currentY.coerceAtLeast(665f) else currentY.coerceAtLeast(640f)
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#059669")
        paint.strokeWidth = 2f
        canvas.drawCircle(pageWidth / 2f, sigY + 22f, 36f, paint)
        paint.strokeWidth = 1f
        canvas.drawCircle(pageWidth / 2f, sigY + 22f, 32f, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = Color.parseColor("#059669")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.5f
        canvas.drawText("RISING STAR GROUP", pageWidth / 2f, sigY + 14f, textPaint)
        textPaint.textSize = 10f
        canvas.drawText("VERIFIED SEAL", pageWidth / 2f, sigY + 26f, textPaint)
        textPaint.textSize = 8f
        canvas.drawText("RSG OFFICIAL", pageWidth / 2f, sigY + 37f, textPaint)

        // Left Signature Line (Member / Depositor)
        paint.color = Color.parseColor("#475569")
        paint.strokeWidth = 1.2f
        canvas.drawLine(48f, sigY + 42f, 195f, sigY + 42f, paint)
        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 10f
        canvas.drawText("Member / Depositor Signature", 121f, sigY + 56f, textPaint)
        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 9f
        canvas.drawText(receipt.recipientName.take(26), 121f, sigY + 69f, textPaint)

        // Right Signature Line (Authorized Admin)
        canvas.drawLine(pageWidth - 195f, sigY + 42f, pageWidth - 48f, sigY + 42f, paint)
        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 10f
        canvas.drawText("Authorized Admin Signature", pageWidth - 121f, sigY + 56f, textPaint)
        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 9f
        canvas.drawText(receipt.issuedBy.take(28), pageWidth - 121f, sigY + 69f, textPaint)

        document.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            document.writeTo(out)
        } finally {
            runCatching { document.close() }
        }
        return out.toByteArray()
    }

    internal fun drawLogoOnPdfCanvas(
        context: Context,
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        paint: Paint,
        textPaint: Paint
    ) {
        val widthPx = ((right - left) * 3f).toInt().coerceAtLeast(64)
        val heightPx = ((bottom - top) * 3f).toInt().coerceAtLeast(64)
        val bitmap = runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_rsg_official_logo)
                ?: return@runCatching null
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val bmpCanvas = Canvas(bmp)
            drawable.setBounds(0, 0, widthPx, heightPx)
            drawable.draw(bmpCanvas)
            bmp
        }.getOrNull()

        if (bitmap != null) {
            try {
                val clipSave = canvas.save()
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val radius = ((right - left) / 2f).coerceAtMost((bottom - top) / 2f)
                val clipPath = Path().apply {
                    addCircle(cx, cy, radius, Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                canvas.drawBitmap(bitmap, null, RectF(left, top, right, bottom), paint)
                canvas.restoreToCount(clipSave)
            } finally {
                runCatching { bitmap.recycle() }
            }
        } else {
            textPaint.color = Color.parseColor("#005A2B")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 18f
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("RSG", (left + right) / 2f, (top + bottom) / 2f + 6f, textPaint)
        }
    }

    /**
     * Generates a dedicated A4 PDF for the complete "কে কত টাকা জমা দিল এবং কত টাকা খরচ হইলো"
     * (Member Deposits & Organizational Expenses) Statement Receipt.
     */
    fun buildDepositAndExpenseStatementPdfBytes(
        context: Context,
        uiState: RsgUiState
    ): ByteArray {
        val currency = uiState.settings.currencySymbol
        val summaryReceipt = OfficialReceiptData(
            receiptNumber = "RSG-STMT-${SecurityUtils.currentDateString().replace("-", "")}",
            date = SecurityUtils.currentDateString(),
            recipientName = "All RSG Members (${uiState.members.size} Members)",
            memberId = "RSG-ALL",
            recipientEmail = uiState.currentUser?.email ?: "admin@rsg.org",
            mobile = uiState.currentUser?.mobile ?: "",
            receiptCategory = "Complete Deposit & Expense Statement",
            paymentMethod = "Verified Group Treasury Ledger",
            amount = uiState.totalFund,
            projectOrReference = "Total Deposit: ${SecurityUtils.formatCurrency(uiState.totalFund, currency)} | Total Expense: ${SecurityUtils.formatCurrency(uiState.totalExpense, currency)}",
            description = "Net Cash Balance: ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)} | Invested: ${SecurityUtils.formatCurrency(uiState.totalInvested, currency)}",
            issuedBy = "${uiState.currentUser?.name ?: "Super Admin"} (${uiState.currentUser?.userRole?.displayName ?: "Admin"})",
            status = "OFFICIAL",
            isIncomeFlow = true
        )
        return buildOfficialReceiptPdfBytes(
            context = context,
            receipt = summaryReceipt,
            currencySymbol = currency,
            uiState = uiState
        )
    }

    /**
     * Generates a multi-page A4 PDF for the Investment List portfolio so users can download
     * their complete Investment List directly as a .pdf file without truncation.
     */
    fun buildInvestmentPortfolioPdfBytes(
        context: Context,
        uiState: RsgUiState
    ): ByteArray {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val currency = uiState.settings.currencySymbol

        fun drawPortfolioBackgroundAndFooter(targetCanvas: Canvas, pg: Int) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F8FAFC")
            targetCanvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.color = Color.parseColor("#64748B")
            textPaint.textSize = 9f
            targetCanvas.drawText(
                "Rising Star Group (RSG) • Investment Portfolio Statement • Page $pg • ${SecurityUtils.currentDateString()}",
                pageWidth / 2f,
                pageHeight - 24f,
                textPaint
            )
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawTableHeader(targetCanvas: Canvas, headerY: Float): Float {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#1E293B")
            targetCanvas.drawRect(28f, headerY, pageWidth - 28f, headerY + 26f, paint)
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = Color.parseColor("#FFD700")
            textPaint.textSize = 9.5f
            targetCanvas.drawText("CODE", 36f, headerY + 17f, textPaint)
            targetCanvas.drawText("PROJECT TITLE & SECTOR", 100f, headerY + 17f, textPaint)
            targetCanvas.drawText("INVESTED", 275f, headerY + 17f, textPaint)
            targetCanvas.drawText("NET P/L", 352f, headerY + 17f, textPaint)
            targetCanvas.drawText("REM (w/ P)", 428f, headerY + 17f, textPaint)
            targetCanvas.drawText("STATUS", 514f, headerY + 17f, textPaint)
            return headerY + 26f
        }

        drawPortfolioBackgroundAndFooter(canvas, pageNum)

        // Header
        paint.color = Color.parseColor("#0B0F19")
        canvas.drawRoundRect(RectF(28f, 28f, pageWidth - 28f, 122f), 10f, 10f, paint)

        val logoDrawable = runCatching {
            ContextCompat.getDrawable(context, R.drawable.ic_rsg_official_logo)
        }.getOrNull()
        if (logoDrawable != null) {
            logoDrawable.setBounds(44, 44, 96, 96)
            logoDrawable.draw(canvas)
        }

        textPaint.color = Color.parseColor("#FFD700")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 18f
        canvas.drawText("RISING STAR GROUP — INVESTMENT PORTFOLIO LIST", 112f, 64f, textPaint)

        textPaint.color = Color.WHITE
        textPaint.textSize = 11f
        val totalInv = uiState.investments.sumOf { it.investedAmount }
        val netPl = uiState.netInvestmentProfitLoss
        val totalRemWithProfit = uiState.totalRemainingWithProfit
        canvas.drawText(
            "Invested: ${SecurityUtils.formatCurrency(totalInv, currency)}  |  Net P/L: ${SecurityUtils.formatCurrency(netPl, currency)}  |  Rem (w/ Profit): ${SecurityUtils.formatCurrency(totalRemWithProfit, currency)}",
            112f,
            88f,
            textPaint
        )
        textPaint.color = Color.parseColor("#94A3B8")
        textPaint.textSize = 10f
        canvas.drawText("Withdrawn: ${SecurityUtils.formatCurrency(uiState.totalInvestmentWithdrawn, currency)} • Projects: ${uiState.investments.size} • Generated: ${SecurityUtils.currentDateString()}", 112f, 106f, textPaint)

        var y = drawTableHeader(canvas, 142f)

        uiState.investments.forEachIndexed { idx, inv ->
            if (y + 34f > pageHeight - 44f) {
                document.finishPage(page)
                pageNum += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawPortfolioBackgroundAndFooter(canvas, pageNum)

                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#0B0F19")
                canvas.drawRoundRect(RectF(28f, 28f, pageWidth - 28f, 64f), 8f, 8f, paint)
                textPaint.color = Color.parseColor("#FFD700")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = 13f
                canvas.drawText("RISING STAR GROUP — INVESTMENT PORTFOLIO LIST (Page $pageNum)", 42f, 50f, textPaint)
                y = drawTableHeader(canvas, 76f)
            }

            paint.style = Paint.Style.FILL
            paint.color = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F1F5F9")
            canvas.drawRect(28f, y, pageWidth - 28f, y + 34f, paint)

            textPaint.color = Color.parseColor("#0F172A")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 9.5f
            canvas.drawText(inv.projectCode.take(11), 36f, y + 15f, textPaint)
            canvas.drawText(inv.title.take(25), 100f, y + 14f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.color = Color.parseColor("#64748B")
            textPaint.textSize = 8.5f
            canvas.drawText("${inv.startDate} • By ${inv.managedBy.take(16)}", 100f, y + 27f, textPaint)

            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = Color.parseColor("#0284C7")
            textPaint.textSize = 9f
            canvas.drawText(SecurityUtils.formatCurrency(inv.investedAmount, currency), 275f, y + 19f, textPaint)

            val plVal = inv.netProfitOrLoss
            textPaint.color = if (plVal >= 0.0) Color.parseColor("#059669") else Color.parseColor("#DC2626")
            val plPrefix = if (plVal >= 0.0) "+" else ""
            canvas.drawText("$plPrefix${SecurityUtils.formatCurrency(plVal, currency)}", 352f, y + 19f, textPaint)

            textPaint.color = Color.parseColor("#7C3AED")
            canvas.drawText(SecurityUtils.formatCurrency(inv.remainingWithProfit, currency), 428f, y + 19f, textPaint)

            textPaint.color = Color.parseColor("#0F172A")
            textPaint.textSize = 8.5f
            canvas.drawText(inv.status.take(9), 514f, y + 19f, textPaint)

            y += 34f
        }

        document.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            document.writeTo(out)
        } finally {
            runCatching { document.close() }
        }
        return out.toByteArray()
    }

    fun sanitizePdfFileName(rawName: String): String {
        val base = rawName.trim()
            .ifBlank { "RSG_Receipt_${System.currentTimeMillis()}" }
            .replace("[^A-Za-z0-9._-]".toRegex(), "_")
            .trim('_')
            .ifBlank { "RSG_Receipt" }
        return if (base.endsWith(".pdf", ignoreCase = true)) base else "$base.pdf"
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        return try {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: context.contentResolver.openOutputStream(uri, "wt")
                ?: return false
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun savePdfToDownloads(
        context: Context,
        rawFileName: String,
        pdfBytes: ByteArray
    ): SavedPdfResult {
        if (pdfBytes.isEmpty()) {
            return SavedPdfResult(success = false, errorMessage = "Generated PDF is empty.")
        }
        val safeName = sanitizePdfFileName(rawFileName)

        // Write a cached copy so FileProvider / Share / Print always has a valid backing file
        val cacheFile = runCatching {
            val receiptsDir = File(context.cacheDir, "receipts")
            if (!receiptsDir.exists()) receiptsDir.mkdirs()
            File(receiptsDir, safeName).also { file ->
                FileOutputStream(file).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
            }
        }.getOrNull()

        // Android 10+ (API 29+): Write directly into public Downloads/RSG_Receipts without storage permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaResult = runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/RSG_Receipts")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore returned null URI")
                val written = writeBytesToUri(context, uri, pdfBytes)
                if (!written) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw IllegalStateException("Failed writing PDF bytes to MediaStore URI")
                }
                val publishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, publishValues, null, null)
                SavedPdfResult(
                    success = true,
                    uri = uri,
                    displayLocation = "Downloads/RSG_Receipts/$safeName",
                    fileName = safeName
                )
            }.getOrNull()
            if (mediaResult != null && mediaResult.success) {
                showDownloadNotification(context, safeName, mediaResult.uri, mediaResult.displayLocation)
                return mediaResult
            }
        }

        // Fallback for API 24-28 or environments where MediaStore.Downloads insert is unavailable
        val fallbackFile = runCatching {
            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
            val targetDir = File(extDir, "RSG_Receipts")
            if (!targetDir.exists()) targetDir.mkdirs()
            File(targetDir, safeName).also { file ->
                FileOutputStream(file).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
            }
        }.getOrNull() ?: cacheFile

        if (fallbackFile != null && fallbackFile.exists() && fallbackFile.length() > 0L) {
            val uri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    fallbackFile
                )
            }.getOrElse { Uri.fromFile(fallbackFile) }
            val res = SavedPdfResult(
                success = true,
                uri = uri,
                displayLocation = "Downloads/RSG_Receipts/$safeName",
                fileName = safeName
            )
            showDownloadNotification(context, safeName, uri, res.displayLocation)
            return res
        }

        return SavedPdfResult(
            success = false,
            fileName = safeName,
            errorMessage = "Could not save PDF file."
        )
    }

    private val notificationIdSeq = java.util.concurrent.atomic.AtomicInteger(2000)

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    internal fun showDownloadNotification(
        context: Context,
        fileName: String,
        uri: Uri?,
        displayLocation: String,
        mimeType: String = "application/pdf",
        notificationTitle: String = "PDF / Receipt Downloaded",
        tapActionText: String = "Tap to open PDF."
    ) {
        if (!canPostNotifications(context)) return
        runCatching {
            val channelId = "rsg_downloads_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
                val channel = NotificationChannel(
                    channelId,
                    "RSG Downloads",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications for downloaded receipts, reports, PDFs, and APKs"
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = if (uri != null) {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent()
            }

            val notificationId = notificationIdSeq.incrementAndGet()
            val pendingIntent = if (uri != null) {
                PendingIntent.getActivity(
                    context,
                    notificationId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                null
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(notificationTitle)
                .setContentText(displayLocation.ifBlank { fileName })
                .setStyle(NotificationCompat.BigTextStyle().bigText("Saved successfully to $displayLocation\n$tapActionText"))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)

            if (pendingIntent != null) {
                builder.setContentIntent(pendingIntent)
            }

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    @SuppressLint("MissingPermission")
    fun showNoticeNotification(context: Context, title: String, message: String) {
        if (!canPostNotifications(context)) return
        runCatching {
            val channelId = "rsg_notices_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
                val channel = NotificationChannel(
                    channelId,
                    "RSG Board Notices",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Important notices and announcements from RSG Business Manager"
                }
                notificationManager.createNotificationChannel(channel)
            }

            val notificationId = notificationIdSeq.incrementAndGet()
            val launchIntent = Intent(context, com.example.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title.ifBlank { "New RSG Notice" })
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, text: String): Boolean {
        return writeBytesToUri(context, uri, text.toByteArray(Charsets.UTF_8))
    }

    fun buildFullBackupJson(uiState: RsgUiState): String {
        val settings = uiState.settings
        val root = JSONObject()
        root.put("app", "RSG Business Manager")
        root.put("organization", "Rising Star Group")
        root.put("syncTimestamp", System.currentTimeMillis())

        val settingsObj = JSONObject().apply {
            put("noticeMarqueeEnabled", settings.noticeMarqueeEnabled)
            put("currencySymbol", settings.currencySymbol)
            put("loginProtectionEnabled", settings.loginProtectionEnabled)
            put("maxLoginAttempts", settings.maxLoginAttempts)
            put("sessionLockEnabled", settings.sessionLockEnabled)
            put("highGlowMode", settings.highGlowMode)
            put("memberAdminModulesCsv", settings.memberAdminModulesCsv)
            put("financeAdminModulesCsv", settings.financeAdminModulesCsv)
            put("memberModulesCsv", settings.memberModulesCsv)
            put("memberAdminCanManageMembers", settings.memberAdminCanManageMembers)
            put("memberAdminCanManageFinance", settings.memberAdminCanManageFinance)
            put("memberAdminCanManageNotices", settings.memberAdminCanManageNotices)
            put("financeAdminCanManageMembers", settings.financeAdminCanManageMembers)
            put("financeAdminCanManageFinance", settings.financeAdminCanManageFinance)
            put("financeAdminCanManageNotices", settings.financeAdminCanManageNotices)
            put("memberCanManageMembers", settings.memberCanManageMembers)
            put("memberCanManageFinance", settings.memberCanManageFinance)
            put("memberCanManageNotices", settings.memberCanManageNotices)
        }
        root.put("sharedSettings", settingsObj)

        val membersArr = org.json.JSONArray()
        uiState.members.forEach { m ->
            membersArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("memberId", m.memberId)
                    put("username", m.username)
                    put("name", m.name)
                    put("mobile", m.mobile)
                    put("email", m.email)
                    put("role", m.role)
                    put("status", m.status)
                    put("passwordHash", m.passwordHash)
                    put("assignedPasswordPlain", m.assignedPasswordPlain)
                    put("appEntryPassword", m.appEntryPassword)
                    put("avatarColorHex", m.avatarColorHex)
                    put("joinDate", m.joinDate)
                    put("customModulesCsv", m.customModulesCsv)
                    if (m.canManageMembersOverride != null) put("canManageMembersOverride", m.canManageMembersOverride)
                    if (m.canManageFinanceOverride != null) put("canManageFinanceOverride", m.canManageFinanceOverride)
                    if (m.canManageNoticesOverride != null) put("canManageNoticesOverride", m.canManageNoticesOverride)
                    if (m.canViewAuditLogOverride != null) put("canViewAuditLogOverride", m.canViewAuditLogOverride)
                    put("createdAt", m.createdAt)
                }
            )
        }
        root.put("members", membersArr)

        val fundsArr = org.json.JSONArray()
        uiState.fundContributions.forEach { f ->
            fundsArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("memberId", f.memberId)
                    put("memberName", f.memberName)
                    put("amount", f.amount)
                    put("date", f.date)
                    put("description", f.description)
                    put("addedBy", f.addedBy)
                    put("status", f.status)
                    put("timestamp", f.timestamp)
                }
            )
        }
        root.put("fundContributions", fundsArr)

        val invArr = org.json.JSONArray()
        uiState.investments.forEach { inv ->
            invArr.put(
                JSONObject().apply {
                    put("id", inv.id)
                    put("projectCode", inv.projectCode)
                    put("title", inv.title)
                    put("category", inv.category)
                    put("investedAmount", inv.investedAmount)
                    put("expectedReturnRate", inv.expectedReturnRate)
                    put("returnedAmount", inv.returnedAmount)
                    put("profitAmount", inv.profitAmount)
                    put("lossAmount", inv.lossAmount)
                    put("withdrawnAmount", inv.withdrawnAmount)
                    put("startDate", inv.startDate)
                    put("maturityDate", inv.maturityDate)
                    put("managedBy", inv.managedBy)
                    put("status", inv.status)
                    put("description", inv.description)
                    put("addedBy", inv.addedBy)
                    put("timestamp", inv.timestamp)
                }
            )
        }
        root.put("investments", invArr)

        val cashArr = org.json.JSONArray()
        uiState.cashEntries.forEach { c ->
            cashArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("type", c.type)
                    put("amount", c.amount)
                    put("date", c.date)
                    put("description", c.description)
                    put("addedBy", c.addedBy)
                    put("timestamp", c.timestamp)
                }
            )
        }
        root.put("cashEntries", cashArr)

        val expArr = org.json.JSONArray()
        uiState.expenses.forEach { e ->
            expArr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("date", e.date)
                    put("description", e.description)
                    put("addedBy", e.addedBy)
                    put("timestamp", e.timestamp)
                }
            )
        }
        root.put("expenses", expArr)

        val noticesArr = org.json.JSONArray()
        uiState.notices.forEach { n ->
            noticesArr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("message", n.message)
                    put("date", n.date)
                    put("author", n.author)
                    put("authorRole", n.authorRole)
                    put("isPinned", n.isPinned)
                    put("timestamp", n.timestamp)
                }
            )
        }
        root.put("notices", noticesArr)

        val docsArr = org.json.JSONArray()
        uiState.groupDocuments.forEach { d ->
            docsArr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("documentCode", d.documentCode)
                    put("title", d.title)
                    put("category", d.category)
                    put("fileName", d.fileName)
                    put("fileSizeLabel", d.fileSizeLabel)
                    put("description", d.description)
                    if (d.pdfBase64.isNotBlank()) put("pdfBase64", d.pdfBase64)
                    put("uploadDate", d.uploadDate)
                    put("uploadedBy", d.uploadedBy)
                    put("isImportant", d.isImportant)
                    put("timestamp", d.timestamp)
                }
            )
        }
        root.put("groupDocuments", docsArr)

        val logsArr = org.json.JSONArray()
        uiState.auditLogs.take(150).forEach { l ->
            logsArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("user", l.user)
                    put("userRole", l.userRole)
                    put("action", l.action)
                    put("date", l.date)
                    put("time", l.time)
                    put("module", l.module)
                    put("details", l.details)
                    put("timestamp", l.timestamp)
                }
            )
        }
        root.put("auditLogs", logsArr)

        val caretakersArr = org.json.JSONArray()
        uiState.lvCaretakers.forEach { c ->
            caretakersArr.put(JSONObject().apply {
                put("id", c.id)
                put("caretakerCode", c.caretakerCode)
                put("name", c.name)
                put("phone", c.phone)
                put("address", c.address)
                put("agreementDate", c.agreementDate)
                put("responsibilities", c.responsibilities)
                put("defaultProfitSharePercent", c.defaultProfitSharePercent)
                put("status", c.status)
                put("notes", c.notes)
                put("createdBy", c.createdBy)
                put("isDeleted", c.isDeleted)
                put("deletedAt", c.deletedAt)
                put("deletedBy", c.deletedBy)
                put("timestamp", c.timestamp)
            })
        }
        root.put("livestockCaretakers", caretakersArr)

        val animalsArr = org.json.JSONArray()
        uiState.lvAnimals.forEach { a ->
            animalsArr.put(JSONObject().apply {
                put("id", a.id)
                put("animalCode", a.animalCode)
                put("category", a.category)
                put("photoDataUri", a.photoDataUri ?: "")
                put("breed", a.breed)
                put("ageLabel", a.ageLabel)
                put("gender", a.gender)
                put("identifyingMarks", a.identifyingMarks)
                put("purchaseDate", a.purchaseDate)
                put("purchasePrice", a.purchasePrice)
                put("sellerName", a.sellerName)
                put("sellerPhone", a.sellerPhone)
                put("sellerAddress", a.sellerAddress)
                put("purchaseApprovalStatus", a.purchaseApprovalStatus)
                put("purchaseVerifiedBy", a.purchaseVerifiedBy)
                put("purchaseApprovedBy", a.purchaseApprovedBy)
                put("purchasePostedKey", a.purchasePostedKey)
                put("currentCaretakerCode", a.currentCaretakerCode)
                put("currentCaretakerName", a.currentCaretakerName)
                put("location", a.location)
                put("ownershipOwner", a.ownershipOwner)
                put("ownershipTransferRequestedTo", a.ownershipTransferRequestedTo)
                put("ownershipTransferReason", a.ownershipTransferReason)
                put("ownershipTransferApprovedBy", a.ownershipTransferApprovedBy)
                put("status", a.status)
                put("notes", a.notes)
                put("createdBy", a.createdBy)
                put("isDeleted", a.isDeleted)
                put("deletedAt", a.deletedAt)
                put("deletedBy", a.deletedBy)
                put("timestamp", a.timestamp)
            })
        }
        root.put("livestockAnimals", animalsArr)

        val agreementsArr = org.json.JSONArray()
        uiState.lvAgreements.forEach { agr ->
            agreementsArr.put(JSONObject().apply {
                put("id", agr.id)
                put("agreementCode", agr.agreementCode)
                put("caretakerCode", agr.caretakerCode)
                put("caretakerName", agr.caretakerName)
                put("animalCodesCsv", agr.animalCodesCsv)
                put("agreementDate", agr.agreementDate)
                put("endDate", agr.endDate)
                put("responsibilities", agr.responsibilities)
                put("rsgSharePercent", agr.rsgSharePercent)
                put("caretakerSharePercent", agr.caretakerSharePercent)
                put("ownershipClause", agr.ownershipClause)
                put("documentTitle", agr.documentTitle)
                put("fileName", agr.fileName)
                if (agr.pdfBase64.isNotBlank()) put("pdfBase64", agr.pdfBase64)
                put("approvalStatus", agr.approvalStatus)
                put("approvedBy", agr.approvedBy)
                put("createdBy", agr.createdBy)
                put("isDeleted", agr.isDeleted)
                put("deletedAt", agr.deletedAt)
                put("deletedBy", agr.deletedBy)
                put("timestamp", agr.timestamp)
            })
        }
        root.put("livestockAgreements", agreementsArr)

        val healthArr = org.json.JSONArray()
        uiState.lvHealthRecords.forEach { h ->
            healthArr.put(JSONObject().apply {
                put("id", h.id)
                put("recordCode", h.recordCode)
                put("animalCode", h.animalCode)
                put("recordType", h.recordType)
                put("date", h.date)
                put("title", h.title)
                put("vetOrClinic", h.vetOrClinic)
                put("costHint", h.costHint)
                put("nextDueDate", h.nextDueDate)
                put("notes", h.notes)
                put("recordedBy", h.recordedBy)
                put("isDeleted", h.isDeleted)
                put("deletedAt", h.deletedAt)
                put("deletedBy", h.deletedBy)
                put("timestamp", h.timestamp)
            })
        }
        root.put("livestockHealthRecords", healthArr)

        val lvExpArr = org.json.JSONArray()
        uiState.lvExpenses.forEach { e ->
            lvExpArr.put(JSONObject().apply {
                put("id", e.id)
                put("expenseCode", e.expenseCode)
                put("animalCode", e.animalCode)
                put("expenseDate", e.expenseDate)
                put("category", e.category)
                put("amount", e.amount)
                put("description", e.description)
                put("receiptPhotoDataUri", e.receiptPhotoDataUri ?: "")
                put("createdBy", e.createdBy)
                put("approvalStatus", e.approvalStatus)
                put("verifiedBy", e.verifiedBy)
                put("approvedBy", e.approvedBy)
                put("postedTransactionKey", e.postedTransactionKey)
                put("isDeleted", e.isDeleted)
                put("deletedAt", e.deletedAt)
                put("deletedBy", e.deletedBy)
                put("timestamp", e.timestamp)
            })
        }
        root.put("livestockExpenses", lvExpArr)

        val lvSalesArr = org.json.JSONArray()
        uiState.lvSales.forEach { s ->
            lvSalesArr.put(JSONObject().apply {
                put("id", s.id)
                put("saleCode", s.saleCode)
                put("animalCode", s.animalCode)
                put("saleDate", s.saleDate)
                put("buyerName", s.buyerName)
                put("buyerPhone", s.buyerPhone)
                put("buyerAddress", s.buyerAddress)
                put("salePrice", s.salePrice)
                put("notes", s.notes)
                put("createdBy", s.createdBy)
                put("approvalStatus", s.approvalStatus)
                put("verifiedBy", s.verifiedBy)
                put("approvedBy", s.approvedBy)
                put("postedTransactionKey", s.postedTransactionKey)
                put("isDeleted", s.isDeleted)
                put("deletedAt", s.deletedAt)
                put("deletedBy", s.deletedBy)
                put("timestamp", s.timestamp)
            })
        }
        root.put("livestockSales", lvSalesArr)

        val distArr = org.json.JSONArray()
        uiState.lvDistributions.forEach { d ->
            distArr.put(JSONObject().apply {
                put("id", d.id)
                put("distributionCode", d.distributionCode)
                put("animalCode", d.animalCode)
                put("saleCode", d.saleCode)
                put("caretakerCode", d.caretakerCode)
                put("caretakerName", d.caretakerName)
                put("agreementCode", d.agreementCode)
                put("salePrice", d.salePrice)
                put("purchaseCost", d.purchaseCost)
                put("approvedExpensesTotal", d.approvedExpensesTotal)
                put("rsgCapitalReturned", d.rsgCapitalReturned)
                put("netProfitOrLoss", d.netProfitOrLoss)
                put("rsgSharePercent", d.rsgSharePercent)
                put("caretakerSharePercent", d.caretakerSharePercent)
                put("rsgProfitShare", d.rsgProfitShare)
                put("caretakerProfitShare", d.caretakerProfitShare)
                put("paidToCaretakerAmount", d.paidToCaretakerAmount)
                put("unpaidToCaretakerAmount", d.unpaidToCaretakerAmount)
                put("paymentStatus", d.paymentStatus)
                put("approvalStatus", d.approvalStatus)
                put("approvedBy", d.approvedBy)
                put("paidDate", d.paidDate)
                put("transactionId", d.transactionId)
                put("receiptNumber", d.receiptNumber)
                put("paidBy", d.paidBy)
                put("paymentMethod", d.paymentMethod)
                put("notes", d.notes)
                put("postedTransactionKey", d.postedTransactionKey)
                put("isDeleted", d.isDeleted)
                put("deletedAt", d.deletedAt)
                put("deletedBy", d.deletedBy)
                put("timestamp", d.timestamp)
            })
        }
        root.put("livestockProfitDistributions", distArr)

        val lvHistArr = org.json.JSONArray()
        uiState.lvHistoryLogs.take(300).forEach { h ->
            lvHistArr.put(JSONObject().apply {
                put("id", h.id)
                put("historyCode", h.historyCode)
                put("animalCode", h.animalCode)
                put("date", h.date)
                put("time", h.time)
                put("eventType", h.eventType)
                put("title", h.title)
                put("details", h.details)
                put("amountEffect", h.amountEffect)
                put("actorName", h.actorName)
                put("actorRole", h.actorRole)
                put("timestamp", h.timestamp)
            })
        }
        root.put("livestockHistoryLogs", lvHistArr)

        return root.toString(2)
    }

    /**
     * Returns the PDF bytes for a GroupDocumentEntity:
     * 1) If an actual uploaded PDF file exists at localPdfPath, returns those exact PDF bytes.
     * 2) Else if pdfBase64 is present, decodes and returns those exact PDF bytes.
     * 3) Otherwise generates an official Rising Star Group (RSG) A4 PDF Document containing
     *    the document title, code, category, metadata, full clauses/description, and verified seal.
     */
    fun buildGroupDocumentPdfBytes(
        context: Context,
        doc: GroupDocumentEntity
    ): ByteArray {
        if (doc.localPdfPath.isNotBlank()) {
            val localFile = File(doc.localPdfPath)
            if (localFile.exists() && localFile.length() > 100) {
                return runCatching { localFile.readBytes() }.getOrElse { ByteArray(0) }
                    .takeIf { it.isNotEmpty() } ?: generateFormattedGroupDocumentPdf(context, doc)
            }
        }
        if (doc.pdfBase64.isNotBlank()) {
            val decoded = runCatching {
                android.util.Base64.decode(doc.pdfBase64, android.util.Base64.DEFAULT)
            }.getOrNull()
            if (decoded != null && decoded.size > 100) {
                return decoded
            }
        }
        return generateFormattedGroupDocumentPdf(context, doc)
    }

    private fun generateFormattedGroupDocumentPdf(
        context: Context,
        doc: GroupDocumentEntity
    ): ByteArray {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Page Background
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#F8FAFC")
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), paint)

        // Outer Frame
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#0284C7")
        paint.strokeWidth = 3f
        canvas.drawRoundRect(RectF(24f, 24f, pageWidth - 24f, pageHeight - 24f), 14f, 14f, paint)

        paint.color = Color.parseColor("#D4AF37")
        paint.strokeWidth = 1.2f
        canvas.drawRoundRect(RectF(30f, 30f, pageWidth - 30f, pageHeight - 30f), 10f, 10f, paint)

        // Header Banner
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#0B0F19")
        canvas.drawRoundRect(RectF(38f, 38f, pageWidth - 38f, 146f), 12f, 12f, paint)

        val logoDrawable = runCatching {
            ContextCompat.getDrawable(context, R.drawable.ic_rsg_official_logo)
        }.getOrNull()
        if (logoDrawable != null) {
            logoDrawable.setBounds(54, 54, 122, 122)
            logoDrawable.draw(canvas)
        }

        textPaint.color = Color.parseColor("#FFD700")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 19f
        canvas.drawText("RISING STAR GROUP (RSG)", 138f, 74f, textPaint)

        textPaint.color = Color.parseColor("#38BDF8")
        textPaint.textSize = 12.5f
        canvas.drawText("OFFICIAL GROUP DOCUMENT & PDF VAULT RECORD", 138f, 96f, textPaint)

        textPaint.color = Color.parseColor("#94A3B8")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 10f
        canvas.drawText("Smart Management | Stronger Together • Verified Organizational Archive", 138f, 116f, textPaint)

        // Document Meta Strip
        paint.color = Color.parseColor("#E0F2FE")
        canvas.drawRoundRect(RectF(38f, 160f, pageWidth - 38f, 224f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#38BDF8")
        paint.strokeWidth = 1f
        canvas.drawRoundRect(RectF(38f, 160f, pageWidth - 38f, 224f), 10f, 10f, paint)

        textPaint.color = Color.parseColor("#0F172A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 11f
        canvas.drawText("DOC CODE: ${doc.documentCode}", 52f, 182f, textPaint)
        canvas.drawText("CATEGORY: ${doc.category}", 235f, 182f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.parseColor("#334155")
        textPaint.textSize = 10f
        canvas.drawText("File Name: ${doc.fileName} (${doc.fileSizeLabel})", 52f, 202f, textPaint)
        canvas.drawText("Uploaded: ${doc.uploadDate} • By ${doc.uploadedBy}", 52f, 216f, textPaint)

        if (doc.isImportant) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#D97706")
            canvas.drawRoundRect(RectF(pageWidth - 156f, 170f, pageWidth - 50f, 196f), 12f, 12f, paint)
            textPaint.color = Color.WHITE
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 9.5f
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("★ IMPORTANT DOC", pageWidth - 103f, 187f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        // Document Title Box
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawRoundRect(RectF(38f, 238f, pageWidth - 38f, 296f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRoundRect(RectF(38f, 238f, pageWidth - 38f, 296f), 10f, 10f, paint)

        textPaint.color = Color.parseColor("#64748B")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 9.5f
        canvas.drawText("DOCUMENT SUBJECT / OFFICIAL TITLE", 52f, 256f, textPaint)

        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 15f
        canvas.drawText(doc.title.take(58), 52f, 280f, textPaint)

        // Document Body / Clauses Content Box
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawRoundRect(RectF(38f, 310f, pageWidth - 38f, 675f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRoundRect(RectF(38f, 310f, pageWidth - 38f, 675f), 10f, 10f, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#0F172A")
        canvas.drawRoundRect(RectF(38f, 310f, pageWidth - 38f, 338f), 10f, 10f, paint)
        textPaint.color = Color.parseColor("#FFD700")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10.5f
        canvas.drawText("OFFICIAL DOCUMENT CLAUSES, DETAILS & ARCHIVE CONTENT", 52f, 328f, textPaint)

        textPaint.color = Color.parseColor("#1E293B")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 11.5f

        val lines = wrapDocumentText(doc.description, 72)
        var textY = 364f
        lines.take(16).forEach { line ->
            canvas.drawText(line, 52f, textY, textPaint)
            textY += 18f
        }

        // Key Highlights / Governance Footer inside Body
        textY = (textY + 14f).coerceAtMost(595f)
        paint.color = Color.parseColor("#F1F5F9")
        canvas.drawRoundRect(RectF(52f, textY, pageWidth - 52f, 658f), 8f, 8f, paint)
        textPaint.color = Color.parseColor("#0284C7")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10f
        canvas.drawText("DOCUMENT GOVERNANCE & ACCESS POLICY:", 64f, textY + 18f, textPaint)
        textPaint.color = Color.parseColor("#475569")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        canvas.drawText("• Authorized Management : Super Admin, Member Admin & Finance Admin (Add, Edit & Delete)", 64f, textY + 34f, textPaint)
        canvas.drawText("• Member Access Rights  : All Active RSG Members (View & Official PDF Download)", 64f, textY + 49f, textPaint)

        // Official Seal & Signatures
        val sigY = 710f
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#0284C7")
        paint.strokeWidth = 2f
        canvas.drawCircle(pageWidth / 2f, sigY + 22f, 36f, paint)
        paint.strokeWidth = 1f
        canvas.drawCircle(pageWidth / 2f, sigY + 22f, 32f, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = Color.parseColor("#0284C7")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.5f
        canvas.drawText("RISING STAR GROUP", pageWidth / 2f, sigY + 14f, textPaint)
        textPaint.textSize = 10f
        canvas.drawText("OFFICIAL DOC", pageWidth / 2f, sigY + 26f, textPaint)
        textPaint.textSize = 8f
        canvas.drawText("VERIFIED VAULT", pageWidth / 2f, sigY + 37f, textPaint)

        paint.color = Color.parseColor("#475569")
        paint.strokeWidth = 1.2f
        canvas.drawLine(54f, sigY + 38f, 210f, sigY + 38f, paint)
        canvas.drawLine(pageWidth - 210f, sigY + 38f, pageWidth - 54f, sigY + 38f, paint)

        textPaint.color = Color.parseColor("#0F172A")
        textPaint.textSize = 10f
        canvas.drawText("RSG Document Archive", 132f, sigY + 53f, textPaint)
        canvas.drawText("Authorized Admin Signature", pageWidth - 132f, sigY + 53f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 9f
        canvas.drawText(doc.documentCode, 132f, sigY + 66f, textPaint)
        canvas.drawText(doc.uploadedBy.take(28), pageWidth - 132f, sigY + 66f, textPaint)

        document.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            document.writeTo(out)
        } finally {
            runCatching { document.close() }
        }
        return out.toByteArray()
    }

    private fun wrapDocumentText(text: String, maxCharsPerLine: Int): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            val words = paragraph.trim().split("\\s+".toRegex())
            var currentLine = StringBuilder()
            for (word in words) {
                if (currentLine.isEmpty()) {
                    currentLine.append(word)
                } else if (currentLine.length + 1 + word.length <= maxCharsPerLine) {
                    currentLine.append(" ").append(word)
                } else {
                    result.add(currentLine.toString())
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return if (result.isEmpty()) listOf("Official Rising Star Group document.") else result
    }

    fun openOrShareGroupDocumentPdf(
        context: Context,
        doc: GroupDocumentEntity
    ): Boolean {
        return try {
            val pdfBytes = buildGroupDocumentPdfBytes(context, doc)
            val receiptsDir = File(context.cacheDir, "receipts")
            if (!receiptsDir.exists()) receiptsDir.mkdirs()
            val cleanFileName = doc.fileName.replace("[^A-Za-z0-9_.-]".toRegex(), "_")
                .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
            val pdfFile = File(receiptsDir, cleanFileName)
            FileOutputStream(pdfFile).use { it.write(pdfBytes) }

            val pdfUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, "${doc.documentCode} — ${doc.title}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "RSG Official Document: ${doc.title} (${doc.documentCode})\nCategory: ${doc.category}\nUploaded By: ${doc.uploadedBy}"
                )
                putExtra(Intent.EXTRA_STREAM, pdfUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Open / Share PDF (${doc.fileName})").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareReportSummary(context: Context, uiState: RsgUiState) {
        try {
            val currency = uiState.settings.currencySymbol
            val summary = buildString {
                appendLine("★ RISING STAR GROUP (RSG) — EXECUTIVE FINANCIAL SUMMARY ★")
                appendLine("Date: ${SecurityUtils.currentDateString()} ${SecurityUtils.currentTimeString()}")
                appendLine("==========================================")
                appendLine("• Total Group Fund       : ${SecurityUtils.formatCurrency(uiState.totalFund, currency)}")
                appendLine("• Total Invested Capital : ${SecurityUtils.formatCurrency(uiState.totalInvested, currency)}")
                appendLine("• Investment Profit (Net): ${SecurityUtils.formatCurrency(uiState.netInvestmentProfitLoss, currency)}")
                appendLine("• Investment Withdrawn   : ${SecurityUtils.formatCurrency(uiState.totalInvestmentWithdrawn, currency)}")
                appendLine("• Remaining (w/ Profit)  : ${SecurityUtils.formatCurrency(uiState.totalRemainingWithProfit, currency)}")
                appendLine("• Direct Cash In         : ${SecurityUtils.formatCurrency(uiState.totalDirectCashIn, currency)}")
                appendLine("• Total Expenses         : ${SecurityUtils.formatCurrency(uiState.totalExpense, currency)}")
                appendLine("• Direct Cash Out        : ${SecurityUtils.formatCurrency(uiState.totalDirectCashOut, currency)}")
                appendLine("• Current Cash Balance   : ${SecurityUtils.formatCurrency(uiState.cashBalance, currency)}")
                appendLine("• Active Members         : ${uiState.activeMemberCount} / ${uiState.members.size}")
                appendLine("==========================================")
                appendLine("Smart Management | Stronger Together")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "RSG Executive Financial Summary (${SecurityUtils.currentDateString()})")
                putExtra(Intent.EXTRA_TEXT, summary)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share RSG Financial Summary").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {}
    }

    fun printOrSaveReceiptPdf(
        context: Context,
        receipt: OfficialReceiptData,
        currencySymbol: String,
        uiState: RsgUiState? = null
    ): SavedPdfResult {
        val cleanNo = sanitizePdfFileName(receipt.receiptNumber)
        val pdfBytes = runCatching {
            buildOfficialReceiptPdfBytes(
                context = context,
                receipt = receipt,
                currencySymbol = currencySymbol,
                uiState = uiState
            )
        }.getOrElse { err ->
            return SavedPdfResult(
                success = false,
                fileName = cleanNo,
                errorMessage = err.message ?: "Failed to generate Receipt PDF."
            )
        }

        // First guarantee the PDF is saved into Downloads/RSG_Receipts
        val saved = savePdfToDownloads(context, cleanNo, pdfBytes)

        // Then launch Android's native Print / Save-as-PDF spooler if an Activity context is present
        val launchedPrint = if (context is android.app.Activity) {
            runCatching {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager != null) {
                    val adapter = object : PrintDocumentAdapter() {
                        override fun onLayout(
                            oldAttributes: PrintAttributes?,
                            newAttributes: PrintAttributes,
                            cancellationSignal: CancellationSignal?,
                            callback: LayoutResultCallback,
                            extras: Bundle?
                        ) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback.onLayoutCancelled()
                                return
                            }
                            val info = PrintDocumentInfo.Builder(cleanNo)
                                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                                .build()
                            callback.onLayoutFinished(info, true)
                        }

                        override fun onWrite(
                            pages: Array<out PageRange>?,
                            destination: ParcelFileDescriptor,
                            cancellationSignal: CancellationSignal?,
                            callback: WriteResultCallback
                        ) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback.onWriteCancelled()
                                return
                            }
                            try {
                                FileOutputStream(destination.fileDescriptor).use { out ->
                                    out.write(pdfBytes)
                                    out.flush()
                                }
                                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                            } catch (e: Exception) {
                                callback.onWriteFailed(e.message)
                            }
                        }
                    }
                    printManager.print(
                        "RSG_Receipt_${cleanNo}",
                        adapter,
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .build()
                    )
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        } else {
            false
        }

        if (!launchedPrint) {
            // Fallback: try opening with installed PDF viewer or share sheet
            runCatching {
                val receiptsDir = File(context.cacheDir, "receipts")
                if (!receiptsDir.exists()) receiptsDir.mkdirs()
                val pdfFile = File(receiptsDir, cleanNo)
                FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                val pdfUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(pdfUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (viewIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(viewIntent)
                } else {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_SUBJECT, "RSG Official Receipt - ${receipt.receiptNumber}")
                        putExtra(Intent.EXTRA_STREAM, pdfUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Save / Open Receipt PDF ($cleanNo)").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }

        return saved
    }

    fun shareOfficialReceiptText(
        context: Context,
        receipt: OfficialReceiptData,
        currencySymbol: String
    ) {
        try {
            val formattedAmt = SecurityUtils.formatCurrency(receipt.amount, currencySymbol)
            val text = buildString {
                appendLine("★ RISING STAR GROUP (RSG) ★")
                appendLine("OFFICIAL MONEY RECEIPT")
                appendLine("----------------------------------------")
                appendLine("Receipt No : ${receipt.receiptNumber}")
                appendLine("Date       : ${receipt.date}")
                appendLine("Status     : ${receipt.status}")
                appendLine("----------------------------------------")
                appendLine("Member Name: ${receipt.recipientName}")
                appendLine("Member ID  : ${receipt.memberId}")
                if (receipt.recipientEmail.isNotBlank()) {
                    appendLine("Email      : ${receipt.recipientEmail}")
                }
                appendLine("Mobile     : ${receipt.mobile}")
                appendLine("Category   : ${receipt.receiptCategory}")
                appendLine("Reference  : ${receipt.projectOrReference}")
                appendLine("Method     : ${receipt.paymentMethod}")
                appendLine("Amount     : $formattedAmt")
                appendLine("In Words   : ${numberToWords(receipt.amount)}")
                appendLine("Details    : ${receipt.description}")
                appendLine("Issued By  : ${receipt.issuedBy}")
                appendLine("----------------------------------------")
                appendLine("Smart Management | Stronger Together")
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "RSG Official Receipt - ${receipt.receiptNumber}")
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(sendIntent, "Share RSG Official Receipt").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {}
    }

    fun buildTransactionsCsv(uiState: RsgUiState): String {
        val sb = StringBuilder()
        val currency = uiState.settings.currencySymbol
        sb.appendLine("Transaction ID,Type,Flow,Amount ($currency),Date,Member/Entity,Member ID,Category,Description,Added By,Status")
        uiState.unifiedTransactions.forEach { tx ->
            val flow = if (tx.type.isIncome) "INCOME (+)" else "OUTFLOW (-)"
            sb.appendLine(
                listOf(
                    tx.uniqueKey,
                    tx.type.label,
                    flow,
                    "%.2f".format(tx.amount),
                    tx.date,
                    escapeCsv(tx.memberName),
                    escapeCsv(tx.memberId),
                    escapeCsv(tx.categoryOrSub),
                    escapeCsv(tx.description),
                    escapeCsv(tx.addedBy),
                    tx.status
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildMembersAndFundCsv(uiState: RsgUiState): String {
        val sb = StringBuilder()
        val currency = uiState.settings.currencySymbol
        sb.appendLine("Member ID,Full Name,Username,Role,Status,Mobile,Email,Joined Date,Total Fund Contributed ($currency),Contribution Count,Share %")
        uiState.memberContributions.forEach { summary ->
            val m = summary.member
            sb.appendLine(
                listOf(
                    escapeCsv(m.memberId),
                    escapeCsv(m.name),
                    escapeCsv(m.username),
                    escapeCsv(m.userRole.displayName),
                    m.status,
                    escapeCsv(m.mobile),
                    escapeCsv(m.email),
                    m.joinDate,
                    "%.2f".format(summary.totalAmount),
                    summary.contributionCount.toString(),
                    "%.1f%%".format(summary.sharePercentage * 100f)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildFullFinancialReportCsv(uiState: RsgUiState): String {
        val sb = StringBuilder()
        val currency = uiState.settings.currencySymbol
        sb.appendLine("RISING STAR GROUP (RSG) - EXECUTIVE FINANCIAL REPORT")
        sb.appendLine("Generated Date,${SecurityUtils.currentDateString()} ${SecurityUtils.currentTimeString()}")
        sb.appendLine("Generated By,${escapeCsv(uiState.currentUser?.name ?: "Admin")} (${uiState.currentUser?.userRole?.displayName ?: ""})")
        sb.appendLine()
        sb.appendLine("PORTFOLIO SUMMARY,AMOUNT ($currency)")
        sb.appendLine("Total Group Fund,${"%.2f".format(uiState.totalFund)}")
        sb.appendLine("Total Invested Capital,${"%.2f".format(uiState.totalInvested)}")
        sb.appendLine("Investment Profit,${"%.2f".format(uiState.totalInvestmentProfit)}")
        sb.appendLine("Investment Loss,${"%.2f".format(uiState.totalInvestmentLoss)}")
        sb.appendLine("Investment Withdrawn (Cash Back),${"%.2f".format(uiState.totalInvestmentWithdrawn)}")
        sb.appendLine("Remaining Capital,${"%.2f".format(uiState.activeInvestedCapital)}")
        sb.appendLine("Remaining (With Profit),${"%.2f".format(uiState.totalRemainingWithProfit)}")
        sb.appendLine("Total Direct Cash In,${"%.2f".format(uiState.totalDirectCashIn)}")
        sb.appendLine("Total Income (Fund + Cash In),${"%.2f".format(uiState.totalIncome)}")
        sb.appendLine("Total Organizational Expenses,${"%.2f".format(uiState.totalExpense)}")
        sb.appendLine("Total Direct Cash Out,${"%.2f".format(uiState.totalDirectCashOut)}")
        sb.appendLine("Current Net Cash Balance,${"%.2f".format(uiState.cashBalance)}")
        sb.appendLine("Total Members,${uiState.members.size} (${uiState.activeMemberCount} Active)")
        sb.appendLine()
        sb.appendLine("INVESTMENT PORTFOLIO")
        sb.appendLine("Project Code,Title,Category,Invested ($currency),ROI %,Profit ($currency),Loss ($currency),Withdrawn ($currency),Remaining With Profit ($currency),Start Date,Maturity Date,Managed By,Status")
        uiState.investments.forEach { inv ->
            sb.appendLine(
                listOf(
                    escapeCsv(inv.projectCode),
                    escapeCsv(inv.title),
                    escapeCsv(inv.category),
                    "%.2f".format(inv.investedAmount),
                    "%.1f%%".format(inv.expectedReturnRate),
                    "%.2f".format(inv.effectiveProfitAmount),
                    "%.2f".format(inv.lossAmount),
                    "%.2f".format(inv.withdrawnAmount),
                    "%.2f".format(inv.remainingWithProfit),
                    inv.startDate,
                    inv.maturityDate,
                    escapeCsv(inv.managedBy),
                    inv.status
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("MONTHLY SUMMARY")
        sb.appendLine("Period (YYYY-MM),Fund ($currency),Cash In ($currency),Expense ($currency),Cash Out ($currency),Invested ($currency),Net Balance ($currency)")
        uiState.monthlyReports.forEach { row ->
            sb.appendLine(
                "${row.yearMonth},${"%.2f".format(row.fundTotal)},${"%.2f".format(row.cashInTotal)},${"%.2f".format(row.expenseTotal)},${"%.2f".format(row.cashOutTotal)},${"%.2f".format(row.investedTotal)},${"%.2f".format(row.netFlow)}"
            )
        }
        return sb.toString()
    }

    fun printOrSavePdfReport(context: Context, uiState: RsgUiState): SavedPdfResult {
        val fileName = "RSG_Financial_Report_${SecurityUtils.currentDateString()}.pdf"
        val pdfBytes = runCatching {
            buildDepositAndExpenseStatementPdfBytes(context, uiState)
        }.getOrElse { err ->
            return SavedPdfResult(
                success = false,
                fileName = fileName,
                errorMessage = err.message ?: "Failed to generate financial PDF report."
            )
        }
        val saved = savePdfToDownloads(context, fileName, pdfBytes)

        val launchedPrint = if (context is android.app.Activity) {
            runCatching {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager != null) {
                    val adapter = object : PrintDocumentAdapter() {
                        override fun onLayout(
                            oldAttributes: PrintAttributes?,
                            newAttributes: PrintAttributes,
                            cancellationSignal: CancellationSignal?,
                            callback: LayoutResultCallback,
                            extras: Bundle?
                        ) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback.onLayoutCancelled()
                                return
                            }
                            val info = PrintDocumentInfo.Builder(fileName)
                                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                                .build()
                            callback.onLayoutFinished(info, true)
                        }

                        override fun onWrite(
                            pages: Array<out PageRange>?,
                            destination: ParcelFileDescriptor,
                            cancellationSignal: CancellationSignal?,
                            callback: WriteResultCallback
                        ) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback.onWriteCancelled()
                                return
                            }
                            try {
                                FileOutputStream(destination.fileDescriptor).use { out ->
                                    out.write(pdfBytes)
                                    out.flush()
                                }
                                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                            } catch (e: Exception) {
                                callback.onWriteFailed(e.message)
                            }
                        }
                    }
                    printManager.print(
                        "RSG_Report_${SecurityUtils.currentDateString()}",
                        adapter,
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .build()
                    )
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        } else {
            false
        }

        if (!launchedPrint) {
            runCatching {
                val receiptsDir = File(context.cacheDir, "receipts")
                if (!receiptsDir.exists()) receiptsDir.mkdirs()
                val pdfFile = File(receiptsDir, fileName)
                FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                val pdfUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(pdfUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (viewIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(viewIntent)
                } else {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_SUBJECT, "RSG Financial Report")
                        putExtra(Intent.EXTRA_STREAM, pdfUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Open / Share PDF Report").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
        return saved
    }

    fun exportApkToDownloads(context: Context): SavedPdfResult {
        val apkName = "RSG-Business-Manager.apk"
        val sourcePath = context.applicationInfo?.sourceDir.orEmpty()
        val sourceFile = File(sourcePath)
        if (sourcePath.isBlank() || !sourceFile.exists() || sourceFile.length() <= 0L) {
            return SavedPdfResult(
                success = false,
                fileName = apkName,
                errorMessage = "Installed APK source could not be located on this device."
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaResult = runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, apkName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore returned null URI")
                val copied = runCatching {
                    val out = resolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Failed to open Downloads output stream")
                    out.use { output ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                        output.flush()
                    }
                    true
                }.getOrDefault(false)
                if (!copied) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw IllegalStateException("APK copy failed")
                }
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                    null,
                    null
                )
                SavedPdfResult(
                    success = true,
                    uri = uri,
                    displayLocation = "Downloads/$apkName",
                    fileName = apkName
                )
            }.getOrNull()
            if (mediaResult != null && mediaResult.success) {
                showDownloadNotification(
                    context = context,
                    fileName = apkName,
                    uri = mediaResult.uri,
                    displayLocation = mediaResult.displayLocation,
                    mimeType = "application/vnd.android.package-archive",
                    notificationTitle = "RSG APK Downloaded",
                    tapActionText = "Tap to open & install APK."
                )
                return mediaResult
            }
        }

        val fallbackFile = runCatching {
            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
            if (!extDir.exists()) extDir.mkdirs()
            File(extDir, apkName).also { dest ->
                sourceFile.inputStream().use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
            }
        }.getOrNull()

        if (fallbackFile != null && fallbackFile.exists() && fallbackFile.length() > 0L) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fallbackFile)
            }.getOrElse { Uri.fromFile(fallbackFile) }
            val result = SavedPdfResult(
                success = true,
                uri = uri,
                displayLocation = "Downloads/$apkName",
                fileName = apkName
            )
            showDownloadNotification(
                context = context,
                fileName = apkName,
                uri = uri,
                displayLocation = result.displayLocation,
                mimeType = "application/vnd.android.package-archive",
                notificationTitle = "RSG APK Downloaded",
                tapActionText = "Tap to open & install APK."
            )
            return result
        }

        return SavedPdfResult(
            success = false,
            fileName = apkName,
            errorMessage = "Could not save APK to Downloads folder."
        )
    }

    fun shareAppApk(context: Context): Boolean {
        return try {
            val sourcePath = context.applicationInfo?.sourceDir.orEmpty()
            val sourceFile = File(sourcePath)
            if (sourcePath.isBlank() || !sourceFile.exists() || sourceFile.length() <= 0L) return false

            val apkDir = File(context.cacheDir, "apk")
            if (!apkDir.exists()) apkDir.mkdirs()
            val cachedApk = File(apkDir, "RSG-Business-Manager.apk")
            sourceFile.inputStream().use { input ->
                FileOutputStream(cachedApk).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cachedApk
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_SUBJECT, "RSG Business Manager (APK)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Install RSG Business Manager on your Android phone and sign in with your Member ID & Password."
                )
                putExtra(Intent.EXTRA_STREAM, apkUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "Share RSG-Business-Manager.apk").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sendReceiptToMemberEmail(
        context: Context,
        receipt: OfficialReceiptData,
        currencySymbol: String,
        uiState: RsgUiState? = null
    ): Boolean {
        return try {
            val pdfBytes = buildOfficialReceiptPdfBytes(context, receipt, currencySymbol, uiState)
            val receiptsDir = File(context.cacheDir, "receipts")
            if (!receiptsDir.exists()) receiptsDir.mkdirs()
            val cleanNo = sanitizePdfFileName(receipt.receiptNumber)
            val pdfFile = File(receiptsDir, cleanNo)
            FileOutputStream(pdfFile).use { it.write(pdfBytes) }

            val pdfUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val emailIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(receipt.recipientEmail.ifBlank { "member@rsg.org" }))
                putExtra(Intent.EXTRA_SUBJECT, "RSG Official Receipt & Statement - ${receipt.receiptNumber}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    buildString {
                        appendLine("Dear ${receipt.recipientName} (${receipt.memberId}),")
                        appendLine()
                        appendLine("Please find attached your official Rising Star Group (RSG) receipt and financial ledger statement.")
                        appendLine("Receipt No : ${receipt.receiptNumber}")
                        appendLine("Amount     : ${SecurityUtils.formatCurrency(receipt.amount, currencySymbol)}")
                        appendLine("Date       : ${receipt.date}")
                        appendLine("Issued By  : ${receipt.issuedBy}")
                        appendLine()
                        appendLine("Smart Management | Stronger Together")
                    }
                )
                putExtra(Intent.EXTRA_STREAM, pdfUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(emailIntent, "Send Receipt via Email").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun dispatchAutoReceiptCloudNotification(
        receipt: OfficialReceiptData,
        currencySymbol: String
    ) {
        runCatching {
            // Cloud sync dispatch handled automatically via Firestore
        }
    }

    fun saveBinaryReportToDownloads(
        context: Context,
        rawFileName: String,
        bytes: ByteArray,
        mimeType: String,
        extensionWithDot: String,
        subfolder: String = "RSG_Reports",
        notificationTitle: String = "RSG Report Downloaded"
    ): SavedPdfResult {
        if (bytes.isEmpty()) {
            return SavedPdfResult(success = false, errorMessage = "Generated report is empty.")
        }
        val cleanExt = if (extensionWithDot.startsWith(".")) extensionWithDot else ".$extensionWithDot"
        val base = rawFileName.trim()
            .ifBlank { "RSG_Report_${System.currentTimeMillis()}" }
            .replace("[^A-Za-z0-9._-]".toRegex(), "_")
            .trim('_')
            .ifBlank { "RSG_Report" }
        val safeName = if (base.endsWith(cleanExt, ignoreCase = true)) base else "$base$cleanExt"

        val cacheFile = runCatching {
            val reportsDir = File(context.cacheDir, "reports")
            if (!reportsDir.exists()) reportsDir.mkdirs()
            File(reportsDir, safeName).also { file ->
                FileOutputStream(file).use { out ->
                    out.write(bytes)
                    out.flush()
                }
            }
        }.getOrNull()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaResult = runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subfolder")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore returned null URI")
                val written = writeBytesToUri(context, uri, bytes)
                if (!written) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw IllegalStateException("Failed writing report bytes")
                }
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                    null,
                    null
                )
                SavedPdfResult(
                    success = true,
                    uri = uri,
                    displayLocation = "Downloads/$subfolder/$safeName",
                    fileName = safeName
                )
            }.getOrNull()
            if (mediaResult != null && mediaResult.success) {
                showDownloadNotification(
                    context = context,
                    fileName = safeName,
                    uri = mediaResult.uri,
                    displayLocation = mediaResult.displayLocation,
                    mimeType = mimeType,
                    notificationTitle = notificationTitle,
                    tapActionText = "Tap to open report."
                )
                return mediaResult
            }
        }

        val fallbackFile = runCatching {
            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
            val targetDir = File(extDir, subfolder)
            if (!targetDir.exists()) targetDir.mkdirs()
            File(targetDir, safeName).also { file ->
                FileOutputStream(file).use { out ->
                    out.write(bytes)
                    out.flush()
                }
            }
        }.getOrNull() ?: cacheFile

        if (fallbackFile != null && fallbackFile.exists() && fallbackFile.length() > 0L) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fallbackFile)
            }.getOrElse { Uri.fromFile(fallbackFile) }
            val result = SavedPdfResult(
                success = true,
                uri = uri,
                displayLocation = "Downloads/$subfolder/$safeName",
                fileName = safeName
            )
            showDownloadNotification(
                context = context,
                fileName = safeName,
                uri = uri,
                displayLocation = result.displayLocation,
                mimeType = mimeType,
                notificationTitle = notificationTitle,
                tapActionText = "Tap to open report."
            )
            return result
        }

        return SavedPdfResult(
            success = false,
            fileName = safeName,
            errorMessage = "Could not save report file."
        )
    }

    internal fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return if (cleaned.contains(",") || cleaned.contains("\n") || cleaned.contains("\"")) {
            "\"$cleaned\""
        } else {
            cleaned
        }
    }
}
