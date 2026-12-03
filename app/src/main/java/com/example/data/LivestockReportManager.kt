package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.viewmodel.RsgUiState
import java.io.ByteArrayOutputStream

enum class LivestockReportType(val title: String, val filePrefix: String) {
    ANIMAL_FINANCIAL("Animal-Wise Financial Report", "RSG_LV_Animal_Financial"),
    CARETAKER_SUMMARY("Caretaker-Wise Report", "RSG_LV_Caretaker_Report"),
    PURCHASE_AND_SALES("Purchase & Sales Report", "RSG_LV_Purchase_Sales"),
    EXPENSES("Livestock Expense Report", "RSG_LV_Expenses"),
    PROFIT_SHARING("Profit-Sharing & Capital Return Report", "RSG_LV_Profit_Sharing"),
    AGREEMENT_DOCUMENTS("Caretaker Agreements Summary", "RSG_LV_Agreements"),
    ANIMAL_HISTORY("Complete Animal Activity History", "RSG_LV_Animal_History")
}

object LivestockReportManager {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    // =========================================================================
    // 1. MULTI-PAGE A4 PDF GENERATOR (WITH OFFICIAL RSG LOGO)
    // =========================================================================
    fun buildLivestockReportPdfBytes(
        context: Context,
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): ByteArray {
        val currency = uiState.settings.currencySymbol
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas

        fun drawFrameAndFooter(target: Canvas, pg: Int) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F8FAFC")
            target.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = Color.parseColor("#1D4ED8")
            target.drawRoundRect(RectF(18f, 18f, PAGE_WIDTH - 18f, PAGE_HEIGHT - 18f), 12f, 12f, paint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.parseColor("#64748B")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 8.5f
            target.drawText(
                "Rising Star Group (RSG Business Manager) • Livestock Investment Module • Page $pg • ${SecurityUtils.currentDateString()}",
                PAGE_WIDTH / 2f,
                PAGE_HEIGHT - 28f,
                textPaint
            )
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawHeader(target: Canvas, subtitle: String, isFirstPage: Boolean): Float {
            if (isFirstPage) {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#0F172A")
                target.drawRoundRect(RectF(28f, 28f, PAGE_WIDTH - 28f, 114f), 12f, 12f, paint)

                paint.color = Color.parseColor("#3B82F6")
                target.drawRect(28f, 109f, PAGE_WIDTH - 28f, 114f, paint)

                // Official RSG Logo Circle
                paint.color = Color.WHITE
                target.drawCircle(72f, 70f, 27f, paint)
                PhoneDownloadManager.drawLogoOnPdfCanvas(
                    context = context,
                    canvas = target,
                    left = 48f,
                    top = 46f,
                    right = 96f,
                    bottom = 94f,
                    paint = paint,
                    textPaint = textPaint
                )

                textPaint.textAlign = Paint.Align.LEFT
                textPaint.color = Color.parseColor("#FACC15")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = 15.5f
                target.drawText("RISING STAR GROUP (RSG)", 110f, 54f, textPaint)

                textPaint.color = Color.WHITE
                textPaint.textSize = 11.5f
                target.drawText(reportType.title.uppercase(), 110f, 73f, textPaint)

                textPaint.color = Color.parseColor("#CBD5E1")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textPaint.textSize = 9f
                target.drawText(subtitle.take(72), 110f, 92f, textPaint)

                return 126f
            } else {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#0F172A")
                target.drawRoundRect(RectF(28f, 28f, PAGE_WIDTH - 28f, 68f), 10f, 10f, paint)
                textPaint.color = Color.parseColor("#FACC15")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = 11f
                target.drawText("RSG LIVESTOCK — ${reportType.title} (Page $pageNum)", 42f, 52f, textPaint)
                return 80f
            }
        }

        val dash = uiState.livestockDashboard
        val subtitle = "Active Animals: ${dash.totalActiveAnimals} | Purchase: ${SecurityUtils.formatCurrency(dash.totalPurchaseInvestmentApproved, currency)} | Net P/L: ${SecurityUtils.formatCurrency(dash.realizedNetProfitOrLoss, currency)}"

        drawFrameAndFooter(canvas, pageNum)
        var y = drawHeader(canvas, subtitle, isFirstPage = true)

        // Dashboard Summary Strip
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#EFF6FF")
        canvas.drawRoundRect(RectF(28f, y, PAGE_WIDTH - 28f, y + 40f), 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#BFDBFE")
        canvas.drawRoundRect(RectF(28f, y, PAGE_WIDTH - 28f, y + 40f), 8f, 8f, paint)

        textPaint.color = Color.parseColor("#1E3A8A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.5f
        canvas.drawText(
            "Purchase: ${SecurityUtils.formatCurrency(dash.totalPurchaseInvestmentApproved, currency)}   •   Approved Exp: ${SecurityUtils.formatCurrency(dash.totalApprovedLivestockExpenses, currency)}   •   Sales: ${SecurityUtils.formatCurrency(dash.totalApprovedSales, currency)}",
            38f,
            y + 16f,
            textPaint
        )
        canvas.drawText(
            "Realized P/L: ${SecurityUtils.formatCurrency(dash.realizedNetProfitOrLoss, currency)}   •   Unpaid Caretaker: ${SecurityUtils.formatCurrency(dash.outstandingCaretakerPayments, currency)}   •   Assigned: ${dash.animalsAssignedToCaretakers}",
            38f,
            y + 31f,
            textPaint
        )
        y += 50f

        fun ensureSpace(needed: Float, columnDrawer: ((Float) -> Float)? = null) {
            if (y + needed > PAGE_HEIGHT - 44f) {
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                drawFrameAndFooter(canvas, pageNum)
                y = drawHeader(canvas, subtitle, isFirstPage = false)
                if (columnDrawer != null) {
                    y = columnDrawer(y)
                }
            }
        }

        fun drawTableBar(cols: List<Pair<String, Float>>, rowY: Float): Float {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#1E293B")
            canvas.drawRect(28f, rowY, PAGE_WIDTH - 28f, rowY + 22f, paint)
            textPaint.color = Color.parseColor("#FACC15")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 8.5f
            cols.forEach { (title, xPos) ->
                canvas.drawText(title, xPos, rowY + 14.5f, textPaint)
            }
            return rowY + 22f
        }

        fun drawRow(cells: List<Triple<String, Float, Int>>, idx: Int, rowHeight: Float = 24f) {
            paint.style = Paint.Style.FILL
            paint.color = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F1F5F9")
            canvas.drawRect(28f, y, PAGE_WIDTH - 28f, y + rowHeight, paint)
            textPaint.textSize = 8f
            cells.forEach { (txt, xPos, colorInt) ->
                textPaint.color = colorInt
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(txt, xPos, y + 15f, textPaint)
            }
            y += rowHeight
        }

        when (reportType) {
            LivestockReportType.ANIMAL_FINANCIAL -> {
                val cols = listOf(
                    "ANIMAL ID" to 34f,
                    "CATEGORY/BREED" to 108f,
                    "PURCHASE" to 235f,
                    "EXPENSES" to 312f,
                    "SALE" to 388f,
                    "NET P/L" to 462f,
                    "STATUS" to 522f
                )
                y = drawTableBar(cols, y)
                uiState.animalFinancialSummaries.forEachIndexed { idx, row ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    val a = row.animal
                    val pl = row.realizedNetProfitOrLoss
                    val plLabel = pl?.let { (if (it >= 0) "+" else "") + SecurityUtils.formatCurrency(it, currency) } ?: "Open"
                    val plColor = when {
                        pl == null -> Color.parseColor("#475569")
                        pl >= 0 -> Color.parseColor("#059669")
                        else -> Color.parseColor("#DC2626")
                    }
                    drawRow(
                        listOf(
                            Triple(a.animalCode.take(12), 34f, Color.parseColor("#0F172A")),
                            Triple("${a.category} • ${a.breed}".take(20), 108f, Color.parseColor("#1E293B")),
                            Triple(SecurityUtils.formatCurrency(a.purchasePrice, currency), 235f, Color.parseColor("#1D4ED8")),
                            Triple(SecurityUtils.formatCurrency(row.approvedExpenses, currency), 312f, Color.parseColor("#B45309")),
                            Triple(row.sale?.let { SecurityUtils.formatCurrency(it.salePrice, currency) } ?: "-", 388f, Color.parseColor("#047857")),
                            Triple(plLabel, 462f, plColor),
                            Triple(a.status.take(9), 522f, Color.parseColor("#334155"))
                        ),
                        idx
                    )
                }
            }

            LivestockReportType.CARETAKER_SUMMARY -> {
                val cols = listOf(
                    "CODE" to 34f,
                    "CARETAKER & PHONE" to 96f,
                    "ANIMALS" to 240f,
                    "SHARE %" to 298f,
                    "EARNED" to 356f,
                    "PAID" to 432f,
                    "UNPAID" to 505f
                )
                y = drawTableBar(cols, y)
                uiState.caretakerFinancialSummaries.forEachIndexed { idx, row ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    val c = row.caretaker
                    drawRow(
                        listOf(
                            Triple(c.caretakerCode.take(10), 34f, Color.parseColor("#0F172A")),
                            Triple("${c.name.take(15)} (${c.phone.take(11)})", 96f, Color.parseColor("#1E293B")),
                            Triple("${row.assignedAnimals.size}", 248f, Color.parseColor("#1D4ED8")),
                            Triple("${c.defaultProfitSharePercent}%", 298f, Color.parseColor("#334155")),
                            Triple(SecurityUtils.formatCurrency(row.totalCaretakerShareEarned, currency), 356f, Color.parseColor("#0F172A")),
                            Triple(SecurityUtils.formatCurrency(row.totalPaidToCaretaker, currency), 432f, Color.parseColor("#059669")),
                            Triple(SecurityUtils.formatCurrency(row.totalUnpaidToCaretaker, currency), 505f, Color.parseColor("#DC2626"))
                        ),
                        idx
                    )
                }
            }

            LivestockReportType.PURCHASE_AND_SALES -> {
                val cols = listOf(
                    "TYPE/CODE" to 34f,
                    "ANIMAL ID" to 122f,
                    "DATE" to 200f,
                    "PARTY (SELLER/BUYER)" to 268f,
                    "AMOUNT" to 424f,
                    "STATUS" to 502f
                )
                y = drawTableBar(cols, y)
                var rowIndex = 0
                uiState.lvAnimals.forEach { a ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    drawRow(
                        listOf(
                            Triple("PURCHASE", 34f, Color.parseColor("#1D4ED8")),
                            Triple(a.animalCode.take(12), 122f, Color.parseColor("#0F172A")),
                            Triple(a.purchaseDate.take(10), 200f, Color.parseColor("#475569")),
                            Triple(a.sellerName.ifBlank { "Seller" }.take(24), 268f, Color.parseColor("#1E293B")),
                            Triple("-${SecurityUtils.formatCurrency(a.purchasePrice, currency)}", 424f, Color.parseColor("#DC2626")),
                            Triple(a.purchaseApprovalStatus.take(10), 502f, Color.parseColor("#334155"))
                        ),
                        rowIndex++
                    )
                }
                uiState.lvSales.forEach { s ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    drawRow(
                        listOf(
                            Triple("SALE • ${s.saleCode.take(8)}", 34f, Color.parseColor("#047857")),
                            Triple(s.animalCode.take(12), 122f, Color.parseColor("#0F172A")),
                            Triple(s.saleDate.take(10), 200f, Color.parseColor("#475569")),
                            Triple(s.buyerName.take(24), 268f, Color.parseColor("#1E293B")),
                            Triple("+${SecurityUtils.formatCurrency(s.salePrice, currency)}", 424f, Color.parseColor("#059669")),
                            Triple(s.approvalStatus.take(10), 502f, Color.parseColor("#334155"))
                        ),
                        rowIndex++
                    )
                }
            }

            LivestockReportType.EXPENSES -> {
                val cols = listOf(
                    "EXP CODE" to 34f,
                    "ANIMAL ID" to 112f,
                    "DATE" to 188f,
                    "CATEGORY & DESC" to 256f,
                    "AMOUNT" to 424f,
                    "APPROVAL" to 502f
                )
                y = drawTableBar(cols, y)
                uiState.lvExpenses.forEachIndexed { idx, e ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    drawRow(
                        listOf(
                            Triple(e.expenseCode.take(12), 34f, Color.parseColor("#0F172A")),
                            Triple(e.animalCode.take(12), 112f, Color.parseColor("#1D4ED8")),
                            Triple(e.expenseDate.take(10), 188f, Color.parseColor("#475569")),
                            Triple("${e.category}: ${e.description}".take(27), 256f, Color.parseColor("#1E293B")),
                            Triple(SecurityUtils.formatCurrency(e.amount, currency), 424f, Color.parseColor("#B45309")),
                            Triple(e.approvalStatus.take(10), 502f, Color.parseColor("#334155"))
                        ),
                        idx
                    )
                }
            }

            LivestockReportType.PROFIT_SHARING -> {
                val cols = listOf(
                    "DIST CODE" to 34f,
                    "ANIMAL" to 108f,
                    "NET P/L" to 176f,
                    "RSG CAP." to 250f,
                    "RSG SHARE" to 326f,
                    "CARE SHARE" to 406f,
                    "PAYOUT" to 494f
                )
                y = drawTableBar(cols, y)
                uiState.lvDistributions.forEachIndexed { idx, d ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    val plColor = if (d.netProfitOrLoss >= 0) Color.parseColor("#059669") else Color.parseColor("#DC2626")
                    drawRow(
                        listOf(
                            Triple(d.distributionCode.take(12), 34f, Color.parseColor("#0F172A")),
                            Triple(d.animalCode.take(10), 108f, Color.parseColor("#1D4ED8")),
                            Triple(SecurityUtils.formatCurrency(d.netProfitOrLoss, currency), 176f, plColor),
                            Triple(SecurityUtils.formatCurrency(d.rsgCapitalReturned, currency), 250f, Color.parseColor("#334155")),
                            Triple("${SecurityUtils.formatCurrency(d.rsgProfitShare, currency)} (${d.rsgSharePercent.toInt()}%)", 326f, Color.parseColor("#047857")),
                            Triple("${SecurityUtils.formatCurrency(d.caretakerProfitShare, currency)} (${d.caretakerSharePercent.toInt()}%)", 406f, Color.parseColor("#7C3AED")),
                            Triple(d.paymentStatus.take(10), 494f, Color.parseColor("#1E293B"))
                        ),
                        idx
                    )
                }
            }

            LivestockReportType.AGREEMENT_DOCUMENTS -> {
                val cols = listOf(
                    "AGR CODE" to 34f,
                    "CARETAKER" to 112f,
                    "ANIMALS" to 228f,
                    "SPLIT RSG/CT" to 332f,
                    "DATE" to 424f,
                    "STATUS" to 502f
                )
                y = drawTableBar(cols, y)
                uiState.lvAgreements.forEachIndexed { idx, ag ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    drawRow(
                        listOf(
                            Triple(ag.agreementCode.take(12), 34f, Color.parseColor("#0F172A")),
                            Triple(ag.caretakerName.take(18), 112f, Color.parseColor("#1E293B")),
                            Triple(ag.animalCodesCsv.ifBlank { "None" }.take(16), 228f, Color.parseColor("#1D4ED8")),
                            Triple("${ag.rsgSharePercent.toInt()}% / ${ag.caretakerSharePercent.toInt()}%", 332f, Color.parseColor("#047857")),
                            Triple(ag.agreementDate.take(10), 424f, Color.parseColor("#475569")),
                            Triple(ag.approvalStatus.take(10), 502f, Color.parseColor("#334155"))
                        ),
                        idx
                    )
                }
            }

            LivestockReportType.ANIMAL_HISTORY -> {
                val filteredLogs = if (selectedAnimalCode.isNullOrBlank()) {
                    uiState.lvHistoryLogs
                } else {
                    uiState.lvHistoryLogs.filter { it.animalCode.equals(selectedAnimalCode, ignoreCase = true) }
                }
                val cols = listOf(
                    "DATE" to 34f,
                    "ANIMAL ID" to 102f,
                    "EVENT" to 172f,
                    "TITLE & DETAILS" to 240f,
                    "ACTOR" to 480f
                )
                y = drawTableBar(cols, y)
                filteredLogs.forEachIndexed { idx, log ->
                    ensureSpace(26f) { drawTableBar(cols, it) }
                    drawRow(
                        listOf(
                            Triple(log.date.take(10), 34f, Color.parseColor("#475569")),
                            Triple(log.animalCode.take(11), 102f, Color.parseColor("#1D4ED8")),
                            Triple(log.eventType.take(10), 172f, Color.parseColor("#7C3AED")),
                            Triple("${log.title}: ${log.details}".take(42), 240f, Color.parseColor("#0F172A")),
                            Triple(log.actorName.take(15), 480f, Color.parseColor("#334155"))
                        ),
                        idx
                    )
                }
            }
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            doc.writeTo(out)
        } finally {
            runCatching { doc.close() }
        }
        return out.toByteArray()
    }

    // =========================================================================
    // 2. OFFICIAL CARETAKER AGREEMENT PDF GENERATOR (RSG OWNERSHIP CLAUSE)
    // =========================================================================
    fun buildAgreementDocumentPdfBytes(
        context: Context,
        agreement: LivestockAgreementEntity,
        caretaker: LivestockCaretakerEntity?,
        assignedAnimals: List<LivestockAnimalEntity>,
        currencySymbol: String
    ): ByteArray {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Frame
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#F8FAFC")
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = Color.parseColor("#1D4ED8")
        canvas.drawRoundRect(RectF(20f, 20f, PAGE_WIDTH - 20f, PAGE_HEIGHT - 20f), 14f, 14f, paint)

        // Banner
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#0F172A")
        canvas.drawRoundRect(RectF(32f, 32f, PAGE_WIDTH - 32f, 124f), 12f, 12f, paint)

        paint.color = Color.WHITE
        canvas.drawCircle(78f, 78f, 28f, paint)
        PhoneDownloadManager.drawLogoOnPdfCanvas(context, canvas, 53f, 53f, 103f, 103f, paint, textPaint)

        textPaint.color = Color.parseColor("#FACC15")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 17f
        canvas.drawText("RISING STAR GROUP (RSG)", 120f, 60f, textPaint)
        textPaint.color = Color.WHITE
        textPaint.textSize = 12f
        canvas.drawText("LIVESTOCK CUSTODY & PROFIT-SHARING AGREEMENT", 120f, 80f, textPaint)
        textPaint.color = Color.parseColor("#93C5FD")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        canvas.drawText("Agreement Code: ${agreement.agreementCode}   •   Date: ${agreement.agreementDate}   •   Status: ${agreement.approvalStatus}", 120f, 100f, textPaint)

        var y = 148f
        fun drawField(label: String, value: String) {
            textPaint.color = Color.parseColor("#475569")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 9.5f
            canvas.drawText(label, 38f, y, textPaint)
            textPaint.color = Color.parseColor("#0F172A")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 10.5f
            canvas.drawText(value.take(62), 185f, y, textPaint)
            y += 22f
        }

        drawField("FIRST PARTY (OWNER):", "Rising Star Group (RSG) — Sole Legal Owner")
        drawField("SECOND PARTY (CARETAKER):", "${agreement.caretakerName} (${agreement.caretakerCode})")
        if (caretaker != null) {
            drawField("PHONE / ADDRESS:", "${caretaker.phone} • ${caretaker.address}")
        }
        drawField("PROFIT-SHARING RATIO:", "RSG Share: ${agreement.rsgSharePercent}%   |   Caretaker Share: ${agreement.caretakerSharePercent}%")
        drawField("ASSIGNED ANIMALS:", agreement.animalCodesCsv.ifBlank { "No animals assigned yet" })

        y += 8f
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#EFF6FF")
        canvas.drawRoundRect(RectF(34f, y, PAGE_WIDTH - 34f, y + 110f), 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#93C5FD")
        canvas.drawRoundRect(RectF(34f, y, PAGE_WIDTH - 34f, y + 110f), 10f, 10f, paint)

        textPaint.color = Color.parseColor("#1E3A8A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10.5f
        canvas.drawText("MANDATORY RSG OWNERSHIP & CAPITAL RECOVERY TERMS:", 46f, y + 22f, textPaint)

        textPaint.color = Color.parseColor("#0F172A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.textSize = 9.5f
        val clauses = listOf(
            "1. ${agreement.ownershipClause}",
            "2. Caretaker receives custody solely for feeding, health, shelter & daily care.",
            "3. Upon authorized sale: RSG original purchase capital + approved expenses are",
            "   recovered first. Only Net Profit (if positive) is shared per configured ratio.",
            "4. Ownership cannot be transferred or animal sold without RSG Super Admin approval."
        )
        var cy = y + 40f
        clauses.forEach { line ->
            canvas.drawText(line.take(86), 46f, cy, textPaint)
            cy += 14f
        }
        y += 126f

        textPaint.color = Color.parseColor("#1E3A8A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 10f
        canvas.drawText("CARETAKER RESPONSIBILITIES:", 38f, y, textPaint)
        y += 16f
        textPaint.color = Color.parseColor("#334155")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(agreement.responsibilities.take(92), 38f, y, textPaint)
        y += 28f

        if (assignedAnimals.isNotEmpty()) {
            textPaint.color = Color.parseColor("#1E3A8A")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 10f
            canvas.drawText("ASSIGNED LIVESTOCK SCHEDULE (${assignedAnimals.size}):", 38f, y, textPaint)
            y += 18f
            assignedAnimals.take(8).forEach { a ->
                textPaint.color = Color.parseColor("#0F172A")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textPaint.textSize = 9f
                canvas.drawText(
                    "• ${a.animalCode} (${a.category} - ${a.breed}) | Purchase: ${SecurityUtils.formatCurrency(a.purchasePrice, currencySymbol)} | Marks: ${a.identifyingMarks.ifBlank { "N/A" }}",
                    44f,
                    y,
                    textPaint
                )
                y += 15f
            }
        }

        // Signatures
        val sigY = 735f
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#475569")
        paint.strokeWidth = 1.2f
        canvas.drawLine(46f, sigY, 210f, sigY, paint)
        canvas.drawLine(PAGE_WIDTH - 210f, sigY, PAGE_WIDTH - 46f, sigY, paint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = Color.parseColor("#0F172A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 9.5f
        canvas.drawText("Caretaker Signature", 128f, sigY + 16f, textPaint)
        canvas.drawText("Authorized RSG Admin", PAGE_WIDTH - 128f, sigY + 16f, textPaint)
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 8.5f
        canvas.drawText(agreement.caretakerName.take(26), 128f, sigY + 29f, textPaint)
        canvas.drawText(agreement.approvedBy.ifBlank { "RSG Authority" }.take(26), PAGE_WIDTH - 128f, sigY + 29f, textPaint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 8.5f
        canvas.drawText(
            "Rising Star Group (RSG Business Manager) • Official Livestock Agreement Document • ${SecurityUtils.currentDateString()}",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 30f,
            textPaint
        )

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            doc.writeTo(out)
        } finally {
            runCatching { doc.close() }
        }
        return out.toByteArray()
    }

    // =========================================================================
    // 3. EXCEL (.XLS SpreadsheetML XML) & CSV GENERATORS FOR ALL 7 REPORTS
    // =========================================================================
    fun buildExcelSpreadsheetXml(
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): String {
        val rows = buildReportTableRows(reportType, uiState, selectedAnimalCode)
        val header = rows.firstOrNull().orEmpty()
        val dataRows = rows.drop(1)

        fun xmlEscape(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<?mso-application progid="Excel.Sheet"?>""")
            appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
            appendLine("""  <Styles>""")
            appendLine("""    <Style ss:ID="Title"><Font ss:Bold="1" ss:Size="13" ss:Color="#1D4ED8"/></Style>""")
            appendLine("""    <Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0F172A" ss:Pattern="Solid"/></Style>""")
            appendLine("""  </Styles>""")
            appendLine("""  <Worksheet ss:Name="RSG_Livestock">""")
            appendLine("""    <Table>""")
            appendLine("""      <Row><Cell ss:StyleID="Title"><Data ss:Type="String">Rising Star Group (RSG) - ${xmlEscape(reportType.title)}</Data></Cell></Row>""")
            appendLine("""      <Row><Cell><Data ss:Type="String">Generated: ${xmlEscape(SecurityUtils.currentDateString())}</Data></Cell></Row>""")
            append("""      <Row>""")
            header.forEach { h ->
                append("""<Cell ss:StyleID="Header"><Data ss:Type="String">${xmlEscape(h)}</Data></Cell>""")
            }
            appendLine("""</Row>""")
            dataRows.forEach { r ->
                append("""      <Row>""")
                r.forEach { cell ->
                    val asNum = cell.toDoubleOrNull()
                    if (asNum != null && !cell.startsWith("0")) {
                        append("""<Cell><Data ss:Type="Number">$cell</Data></Cell>""")
                    } else {
                        append("""<Cell><Data ss:Type="String">${xmlEscape(cell)}</Data></Cell>""")
                    }
                }
                appendLine("""</Row>""")
            }
            appendLine("""    </Table>""")
            appendLine("""  </Worksheet>""")
            appendLine("""</Workbook>""")
        }
    }

    fun buildCsvText(
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): String {
        val rows = buildReportTableRows(reportType, uiState, selectedAnimalCode)
        return buildString {
            appendLine("Rising Star Group (RSG),${PhoneDownloadManager.escapeCsv(reportType.title)},${SecurityUtils.currentDateString()}")
            rows.forEach { row ->
                appendLine(row.joinToString(",") { PhoneDownloadManager.escapeCsv(it) })
            }
        }
    }

    fun buildReportTableRows(
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        when (reportType) {
            LivestockReportType.ANIMAL_FINANCIAL -> {
                rows.add(listOf("Animal ID", "Category", "Breed", "Purchase Date", "Purchase Cost", "Purchase Approval", "Caretaker", "Approved Expenses", "Sale Price", "Net Profit/Loss", "Status", "Legal Owner"))
                uiState.animalFinancialSummaries.forEach { s ->
                    val a = s.animal
                    val netPl = s.realizedNetProfitOrLoss
                    rows.add(
                        listOf(
                            a.animalCode,
                            a.category,
                            a.breed,
                            a.purchaseDate,
                            a.purchasePrice.toString(),
                            a.purchaseApprovalStatus,
                            a.currentCaretakerName.ifBlank { "Unassigned" },
                            s.approvedExpenses.toString(),
                            s.sale?.salePrice?.toString() ?: "",
                            netPl?.toString() ?: "",
                            a.status,
                            a.ownershipOwner
                        )
                    )
                }
            }
            LivestockReportType.CARETAKER_SUMMARY -> {
                rows.add(listOf("Caretaker ID", "Name", "Phone", "Address", "Agreement Date", "Default Share %", "Assigned Animals", "Total Earned Share", "Paid Share", "Unpaid Share", "Status"))
                uiState.caretakerFinancialSummaries.forEach { row ->
                    val c = row.caretaker
                    rows.add(
                        listOf(
                            c.caretakerCode,
                            c.name,
                            c.phone,
                            c.address,
                            c.agreementDate,
                            c.defaultProfitSharePercent.toString(),
                            row.assignedAnimals.size.toString(),
                            row.totalCaretakerShareEarned.toString(),
                            row.totalPaidToCaretaker.toString(),
                            row.totalUnpaidToCaretaker.toString(),
                            c.status
                        )
                    )
                }
            }
            LivestockReportType.PURCHASE_AND_SALES -> {
                rows.add(listOf("Type", "Code", "Animal ID", "Date", "Seller / Buyer", "Contact", "Amount", "Approval Status", "Posted Tx Key"))
                uiState.lvAnimals.forEach { a ->
                    rows.add(listOf("PURCHASE", a.animalCode, a.animalCode, a.purchaseDate, a.sellerName, a.sellerPhone, a.purchasePrice.toString(), a.purchaseApprovalStatus, a.purchasePostedKey))
                }
                uiState.lvSales.forEach { s ->
                    rows.add(listOf("SALE", s.saleCode, s.animalCode, s.saleDate, s.buyerName, s.buyerPhone, s.salePrice.toString(), s.approvalStatus, s.postedTransactionKey))
                }
            }
            LivestockReportType.EXPENSES -> {
                rows.add(listOf("Expense Code", "Date", "Animal ID", "Category", "Amount", "Description", "Created By", "Approval Status", "Posted Tx Key"))
                uiState.lvExpenses.forEach { e ->
                    rows.add(listOf(e.expenseCode, e.expenseDate, e.animalCode, e.category, e.amount.toString(), e.description, e.createdBy, e.approvalStatus, e.postedTransactionKey))
                }
            }
            LivestockReportType.PROFIT_SHARING -> {
                rows.add(listOf("Distribution Code", "Sale Code", "Animal ID", "Caretaker", "Sale Price", "Purchase Cost", "Approved Expenses", "RSG Capital Returned", "Net Profit/Loss", "RSG %", "RSG Profit Share", "Caretaker %", "Caretaker Share", "Paid", "Unpaid", "Payment Status", "Receipt No", "Tx ID"))
                uiState.lvDistributions.forEach { d ->
                    rows.add(
                        listOf(
                            d.distributionCode,
                            d.saleCode,
                            d.animalCode,
                            d.caretakerName,
                            d.salePrice.toString(),
                            d.purchaseCost.toString(),
                            d.approvedExpensesTotal.toString(),
                            d.rsgCapitalReturned.toString(),
                            d.netProfitOrLoss.toString(),
                            d.rsgSharePercent.toString(),
                            d.rsgProfitShare.toString(),
                            d.caretakerSharePercent.toString(),
                            d.caretakerProfitShare.toString(),
                            d.paidToCaretakerAmount.toString(),
                            d.unpaidToCaretakerAmount.toString(),
                            d.paymentStatus,
                            d.receiptNumber,
                            d.transactionId
                        )
                    )
                }
            }
            LivestockReportType.AGREEMENT_DOCUMENTS -> {
                rows.add(listOf("Agreement Code", "Caretaker Code", "Caretaker Name", "Assigned Animals", "Date", "RSG %", "Caretaker %", "Ownership Clause", "Status", "Approved By"))
                uiState.lvAgreements.forEach { ag ->
                    rows.add(
                        listOf(
                            ag.agreementCode,
                            ag.caretakerCode,
                            ag.caretakerName,
                            ag.animalCodesCsv,
                            ag.agreementDate,
                            ag.rsgSharePercent.toString(),
                            ag.caretakerSharePercent.toString(),
                            ag.ownershipClause,
                            ag.approvalStatus,
                            ag.approvedBy
                        )
                    )
                }
            }
            LivestockReportType.ANIMAL_HISTORY -> {
                rows.add(listOf("History Code", "Date", "Time", "Animal ID", "Event Type", "Title", "Details", "Amount Effect", "Actor"))
                val logs = if (selectedAnimalCode.isNullOrBlank()) {
                    uiState.lvHistoryLogs
                } else {
                    uiState.lvHistoryLogs.filter { it.animalCode.equals(selectedAnimalCode, ignoreCase = true) }
                }
                logs.forEach { l ->
                    rows.add(listOf(l.historyCode, l.date, l.time, l.animalCode, l.eventType, l.title, l.details, l.amountEffect.toString(), "${l.actorName} (${l.actorRole})"))
                }
            }
        }
        return rows
    }

    fun exportReportPdfToDownloads(
        context: Context,
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): SavedPdfResult {
        val bytes = buildLivestockReportPdfBytes(context, reportType, uiState, selectedAnimalCode)
        val suffix = selectedAnimalCode?.takeIf { it.isNotBlank() }?.let { "_$it" } ?: ""
        return PhoneDownloadManager.saveBinaryReportToDownloads(
            context = context,
            rawFileName = "${reportType.filePrefix}${suffix}_${SecurityUtils.currentDateString()}",
            bytes = bytes,
            mimeType = "application/pdf",
            extensionWithDot = ".pdf",
            subfolder = "RSG_Reports",
            notificationTitle = "${reportType.title} (PDF)"
        )
    }

    fun exportReportExcelToDownloads(
        context: Context,
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): SavedPdfResult {
        val xml = buildExcelSpreadsheetXml(reportType, uiState, selectedAnimalCode)
        val suffix = selectedAnimalCode?.takeIf { it.isNotBlank() }?.let { "_$it" } ?: ""
        return PhoneDownloadManager.saveBinaryReportToDownloads(
            context = context,
            rawFileName = "${reportType.filePrefix}${suffix}_${SecurityUtils.currentDateString()}",
            bytes = xml.toByteArray(Charsets.UTF_8),
            mimeType = "application/vnd.ms-excel",
            extensionWithDot = ".xls",
            subfolder = "RSG_Reports",
            notificationTitle = "${reportType.title} (Excel)"
        )
    }

    fun exportReportCsvToDownloads(
        context: Context,
        reportType: LivestockReportType,
        uiState: RsgUiState,
        selectedAnimalCode: String? = null
    ): SavedPdfResult {
        val csv = buildCsvText(reportType, uiState, selectedAnimalCode)
        val suffix = selectedAnimalCode?.takeIf { it.isNotBlank() }?.let { "_$it" } ?: ""
        return PhoneDownloadManager.saveBinaryReportToDownloads(
            context = context,
            rawFileName = "${reportType.filePrefix}${suffix}_${SecurityUtils.currentDateString()}",
            bytes = csv.toByteArray(Charsets.UTF_8),
            mimeType = "text/csv",
            extensionWithDot = ".csv",
            subfolder = "RSG_Reports",
            notificationTitle = "${reportType.title} (CSV)"
        )
    }

    fun exportAgreementPdfToDownloads(
        context: Context,
        agreement: LivestockAgreementEntity,
        uiState: RsgUiState
    ): SavedPdfResult {
        val caretaker = uiState.lvCaretakers.find { it.caretakerCode.equals(agreement.caretakerCode, ignoreCase = true) }
        val assignedSet = agreement.assignedAnimalCodes().map { it.uppercase() }.toSet()
        val animals = uiState.lvAnimals.filter { it.animalCode.uppercase() in assignedSet }
        val bytes = buildAgreementDocumentPdfBytes(
            context = context,
            agreement = agreement,
            caretaker = caretaker,
            assignedAnimals = animals,
            currencySymbol = uiState.settings.currencySymbol
        )
        return PhoneDownloadManager.saveBinaryReportToDownloads(
            context = context,
            rawFileName = "RSG_LV_Agreement_${agreement.agreementCode}",
            bytes = bytes,
            mimeType = "application/pdf",
            extensionWithDot = ".pdf",
            subfolder = "RSG_Reports",
            notificationTitle = "RSG Livestock Agreement PDF"
        )
    }
}
