package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.viewmodel.RsgUiState
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

enum class ProfitDistributionReportType(val title: String, val filePrefix: String) {
    COMPLETE_DISTRIBUTION("Complete Profit Distribution Report", "RSG_PD_Complete_Report"),
    INDIVIDUAL_STATEMENT("Individual Member Profit Statement", "RSG_PD_Shareholder_Statement"),
    SHAREHOLDER_INVESTMENT_PROFIT("Shareholder Investment & Profit Report", "RSG_PD_Shareholder_Investment"),
    GROUP_LEDGER("Group Fund Report (38%)", "RSG_PD_Group_Fund"),
    WELFARE_FUND("Human Welfare Fund Report (2%)", "RSG_PD_Welfare_Fund"),
    PAYMENT_HISTORY("Payment History Report", "RSG_PD_Payment_History"),
    UNPAID_PROFIT("Remaining Payable Report", "RSG_PD_Remaining_Payable"),
    PAID_PROFIT("Paid Profit Report", "RSG_PD_Paid_Profit"),
    FINANCIAL_PERIOD_SUMMARY("Financial Period Summary Report", "RSG_PD_Period_Summary")
}

object ProfitDistributionReportManager {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    private fun filteredStatements(
        uiState: RsgUiState,
        selectedMemberId: String?
    ): List<ShareholderStatementEntity> {
        val approvedRunCodes = uiState.pdRuns
            .filter { !it.isDeleted && it.isApproved }
            .map { it.runCode.uppercase() }
            .toSet()
        val base = uiState.pdStatements.filter {
            !it.isDeleted && (approvedRunCodes.isEmpty() || it.runCode.uppercase() in approvedRunCodes)
        }
        return if (selectedMemberId.isNullOrBlank()) {
            base
        } else {
            base.filter { it.memberId.equals(selectedMemberId.trim(), ignoreCase = true) }
        }
    }

    private fun filteredPayments(
        uiState: RsgUiState,
        selectedMemberId: String?
    ): List<ProfitPaymentEntity> {
        val base = uiState.pdPayments.filter { !it.isDeleted }
        return if (selectedMemberId.isNullOrBlank()) {
            base
        } else {
            base.filter { it.memberId.equals(selectedMemberId.trim(), ignoreCase = true) }
        }
    }

    fun buildReportPdfBytes(
        context: Context,
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): ByteArray {
        val currency = uiState.settings.currencySymbol
        val summary = uiState.pdSummary
        val isMemberScoped = !selectedMemberId.isNullOrBlank()
        val stmts = filteredStatements(uiState, selectedMemberId)
        val payments = filteredPayments(uiState, selectedMemberId)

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
            paint.color = Color.parseColor("#D4AF37")
            target.drawRoundRect(RectF(18f, 18f, PAGE_WIDTH - 18f, PAGE_HEIGHT - 18f), 12f, 12f, paint)

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.parseColor("#64748B")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textPaint.textSize = 8.5f
            target.drawText(
                "Rising Star Group (RSG Business Manager) • Profit Distribution System • Page $pg • ${SecurityUtils.currentDateString()}",
                PAGE_WIDTH / 2f,
                PAGE_HEIGHT - 28f,
                textPaint
            )
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawHeader(target: Canvas, subtitle: String, isFirstPage: Boolean): Float {
            if (isFirstPage) {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#0B0F19")
                target.drawRoundRect(RectF(28f, 28f, PAGE_WIDTH - 28f, 114f), 12f, 12f, paint)

                paint.color = Color.parseColor("#D4AF37")
                target.drawRect(28f, 109f, PAGE_WIDTH - 28f, 114f, paint)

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
                textPaint.color = Color.parseColor("#FFD700")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = 15.5f
                target.drawText("RISING STAR GROUP (RSG)", 110f, 54f, textPaint)

                textPaint.color = Color.WHITE
                textPaint.textSize = 11.5f
                target.drawText(reportType.title.uppercase(), 110f, 73f, textPaint)

                textPaint.color = Color.parseColor("#CBD5E1")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textPaint.textSize = 9f
                target.drawText(subtitle.take(76), 110f, 92f, textPaint)

                return 126f
            } else {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#0B0F19")
                target.drawRoundRect(RectF(28f, 28f, PAGE_WIDTH - 28f, 68f), 10f, 10f, paint)
                textPaint.color = Color.parseColor("#FFD700")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textPaint.textSize = 11f
                target.drawText("RSG PROFIT DISTRIBUTION — ${reportType.title} (Page $pageNum)", 42f, 52f, textPaint)
                return 80f
            }
        }

        val subtitle = if (isMemberScoped) {
            "Shareholder ID: ${selectedMemberId?.uppercase()} | Period: ${summary.currentPeriodTitle} | Entitled: ${SecurityUtils.formatCurrency(stmts.sumOf { it.effectiveEntitlement }, currency)}"
        } else {
            "Period: ${summary.currentPeriodTitle} | 60% Share: ${SecurityUtils.formatCurrency(summary.totalShareholderAllocation, currency)} | 38% Group: ${SecurityUtils.formatCurrency(summary.totalGroupAllocation, currency)} | 2% Welfare: ${SecurityUtils.formatCurrency(summary.totalWelfareAllocation, currency)}"
        }

        drawFrameAndFooter(canvas, pageNum)
        var y = drawHeader(canvas, subtitle, isFirstPage = true)

        // Summary Strip
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#EFF6FF")
        canvas.drawRoundRect(RectF(28f, y, PAGE_WIDTH - 28f, y + 40f), 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#93C5FD")
        canvas.drawRoundRect(RectF(28f, y, PAGE_WIDTH - 28f, y + 40f), 8f, 8f, paint)

        textPaint.color = Color.parseColor("#1E3A8A")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.3f
        if (isMemberScoped) {
            val totalEnt = stmts.sumOf { it.effectiveEntitlement }
            val totalPaid = stmts.sumOf { it.totalPaid }
            val totalDue = stmts.sumOf { it.remainingPayable }
            canvas.drawText(
                "Member Statements: ${stmts.size}   •   Total Entitled: ${SecurityUtils.formatCurrency(totalEnt, currency)}   •   Total Paid: ${SecurityUtils.formatCurrency(totalPaid, currency)}",
                38f,
                y + 16f,
                textPaint
            )
            canvas.drawText(
                "Remaining Payable: ${SecurityUtils.formatCurrency(totalDue, currency)}   •   Payments Logged: ${payments.size}   •   Period: ${summary.currentPeriodTitle.take(22)}",
                38f,
                y + 31f,
                textPaint
            )
        } else {
            canvas.drawText(
                "Net Profit: ${SecurityUtils.formatCurrency(summary.totalNetProfit, currency)}   •   Paid Profit: ${SecurityUtils.formatCurrency(summary.totalPaidProfit, currency)}   •   Remaining Due: ${SecurityUtils.formatCurrency(summary.remainingPayableProfit, currency)}",
                38f,
                y + 16f,
                textPaint
            )
            canvas.drawText(
                "Group Balance (38%): ${SecurityUtils.formatCurrency(summary.groupLedgerBalance, currency)}   •   Welfare Balance (2%): ${SecurityUtils.formatCurrency(summary.welfareLedgerBalance, currency)}   •   Runs: ${summary.approvedRunsCount}",
                38f,
                y + 31f,
                textPaint
            )
        }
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
            textPaint.color = Color.parseColor("#FFD700")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.textSize = 8f
            cols.forEach { (title, xPos) ->
                canvas.drawText(title, xPos, rowY + 14.5f, textPaint)
            }
            return rowY + 22f
        }

        fun drawRow(cells: List<Triple<String, Float, Int>>, idx: Int, rowHeight: Float = 24f) {
            paint.style = Paint.Style.FILL
            paint.color = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F1F5F9")
            canvas.drawRect(28f, y, PAGE_WIDTH - 28f, y + rowHeight, paint)
            textPaint.textSize = 7.8f
            cells.forEach { (txt, xPos, colorInt) ->
                textPaint.color = colorInt
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(txt, xPos, y + 15f, textPaint)
            }
            y += rowHeight
        }

        when (reportType) {
            ProfitDistributionReportType.COMPLETE_DISTRIBUTION -> {
                val cols = listOf(
                    "RUN CODE" to 34f,
                    "TITLE & DATE" to 108f,
                    "NET PROFIT" to 240f,
                    "GROUP 38%" to 318f,
                    "SHARE 60%" to 392f,
                    "WELF 2%" to 466f,
                    "STATUS" to 522f
                )
                y = drawTableBar(cols, y)
                val runs = uiState.pdRuns.filter { !it.isDeleted }
                if (runs.isEmpty()) {
                    drawRow(listOf(Triple("No profit distribution runs recorded yet.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    runs.forEachIndexed { idx, run ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        val stColor = when {
                            run.isApproved -> Color.parseColor("#059669")
                            run.isPending -> Color.parseColor("#B45309")
                            else -> Color.parseColor("#DC2626")
                        }
                        drawRow(
                            listOf(
                                Triple(run.runCode.take(12), 34f, Color.parseColor("#0F172A")),
                                Triple("${run.title.take(16)} (${run.date})", 108f, Color.parseColor("#1E293B")),
                                Triple(SecurityUtils.formatCurrency(run.netDistributableProfit, currency), 240f, Color.parseColor("#1D4ED8")),
                                Triple(SecurityUtils.formatCurrency(run.groupAllocation, currency), 318f, Color.parseColor("#047857")),
                                Triple(SecurityUtils.formatCurrency(run.shareholderAllocation, currency), 392f, Color.parseColor("#0369A1")),
                                Triple(SecurityUtils.formatCurrency(run.welfareAllocation, currency), 466f, Color.parseColor("#9F1239")),
                                Triple(run.approvalStatus.take(9), 522f, stColor)
                            ),
                            idx
                        )
                    }
                }
            }

            ProfitDistributionReportType.INDIVIDUAL_STATEMENT,
            ProfitDistributionReportType.PAID_PROFIT,
            ProfitDistributionReportType.UNPAID_PROFIT -> {
                val filtered = when (reportType) {
                    ProfitDistributionReportType.PAID_PROFIT -> stmts.filter { it.totalPaid > 0.001 }
                    ProfitDistributionReportType.UNPAID_PROFIT -> stmts.filter { it.remainingPayable > 0.001 }
                    else -> stmts
                }
                val cols = listOf(
                    "RUN / ID" to 34f,
                    "SHAREHOLDER" to 112f,
                    "INVESTMENT" to 218f,
                    "SHARE %" to 292f,
                    "ENTITLED" to 344f,
                    "PAID" to 416f,
                    "DUE" to 482f,
                    "STATUS" to 532f
                )
                y = drawTableBar(cols, y)
                if (filtered.isEmpty()) {
                    drawRow(listOf(Triple("No shareholder statements match this report.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    filtered.forEachIndexed { idx, s ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        drawRow(
                            listOf(
                                Triple(s.runCode.take(11), 34f, Color.parseColor("#0F172A")),
                                Triple("${s.memberName.take(12)} (${s.memberId})", 112f, Color.parseColor("#1E293B")),
                                Triple(SecurityUtils.formatCurrency(s.eligibleInvestment, currency), 218f, Color.parseColor("#334155")),
                                Triple("${String.format("%.2f", s.investmentPercentage)}%", 292f, Color.parseColor("#1D4ED8")),
                                Triple(SecurityUtils.formatCurrency(s.effectiveEntitlement, currency), 344f, Color.parseColor("#0F172A")),
                                Triple(SecurityUtils.formatCurrency(s.totalPaid, currency), 416f, Color.parseColor("#059669")),
                                Triple(SecurityUtils.formatCurrency(s.remainingPayable, currency), 482f, Color.parseColor("#DC2626")),
                                Triple(s.paymentStatus.take(7), 532f, Color.parseColor("#334155"))
                            ),
                            idx
                        )
                    }
                }
            }

            ProfitDistributionReportType.SHAREHOLDER_INVESTMENT_PROFIT -> {
                val cols = listOf(
                    "MEMBER ID" to 34f,
                    "SHAREHOLDER NAME" to 108f,
                    "INVESTMENT" to 228f,
                    "SHARE %" to 306f,
                    "PROFIT EARNED" to 360f,
                    "PAID" to 438f,
                    "REMAINING" to 500f
                )
                y = drawTableBar(cols, y)
                val rowsData = uiState.memberProfitAggregates.let { agg ->
                    if (isMemberScoped) agg.filter { it.member.memberId.equals(selectedMemberId, ignoreCase = true) } else agg
                }
                if (rowsData.isEmpty()) {
                    drawRow(listOf(Triple("No shareholder investment records found.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    rowsData.forEachIndexed { idx, row ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        drawRow(
                            listOf(
                                Triple(row.member.memberId.take(11), 34f, Color.parseColor("#0F172A")),
                                Triple(row.member.name.take(20), 108f, Color.parseColor("#1E293B")),
                                Triple(SecurityUtils.formatCurrency(row.totalInvestmentAmount, currency), 228f, Color.parseColor("#1D4ED8")),
                                Triple("${String.format("%.2f", row.investmentPercentage)}%", 306f, Color.parseColor("#0369A1")),
                                Triple(SecurityUtils.formatCurrency(row.totalProfitEarned, currency), 360f, Color.parseColor("#0F172A")),
                                Triple(SecurityUtils.formatCurrency(row.totalProfitPaid, currency), 438f, Color.parseColor("#059669")),
                                Triple(SecurityUtils.formatCurrency(row.remainingProfitPayable, currency), 500f, Color.parseColor("#DC2626"))
                            ),
                            idx
                        )
                    }
                }
            }

            ProfitDistributionReportType.GROUP_LEDGER,
            ProfitDistributionReportType.WELFARE_FUND -> {
                val entries: List<LedgerEntryItem> = if (reportType == ProfitDistributionReportType.GROUP_LEDGER) {
                    uiState.pdGroupLedger.filter { !it.isDeleted }
                } else {
                    uiState.pdWelfareLedger.filter { !it.isDeleted }
                }
                val cols = listOf(
                    "TX CODE" to 34f,
                    "CATEGORY" to 106f,
                    "DATE" to 190f,
                    "AMOUNT" to 252f,
                    "STATUS" to 322f,
                    "DESCRIPTION & RECIPIENT" to 386f
                )
                y = drawTableBar(cols, y)
                if (entries.isEmpty()) {
                    drawRow(listOf(Triple("No ledger entries recorded yet.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    entries.forEachIndexed { idx, e ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        val isCredit = e.type.equals("ALLOCATION", ignoreCase = true) || e.type.equals("ADDITION", ignoreCase = true)
                        val amtColor = if (isCredit) Color.parseColor("#059669") else Color.parseColor("#DC2626")
                        val descText = listOfNotNull(
                            e.description.take(24).takeIf { it.isNotBlank() },
                            e.recipientOrTarget.take(12).takeIf { it.isNotBlank() }?.let { "($it)" }
                        ).joinToString(" ")
                        drawRow(
                            listOf(
                                Triple(e.txCode.take(12), 34f, Color.parseColor("#0F172A")),
                                Triple(e.category.ifBlank { e.type }.take(14), 106f, amtColor),
                                Triple(e.date.take(11), 190f, Color.parseColor("#475569")),
                                Triple("${if (isCredit) "+" else "-"}${SecurityUtils.formatCurrency(e.amount, currency)}", 252f, amtColor),
                                Triple(e.approvalStatus.take(9), 322f, Color.parseColor("#334155")),
                                Triple(descText.take(32), 386f, Color.parseColor("#1E293B"))
                            ),
                            idx
                        )
                    }
                }
            }

            ProfitDistributionReportType.PAYMENT_HISTORY -> {
                val cols = listOf(
                    "PAY CODE" to 34f,
                    "MEMBER" to 108f,
                    "DATE" to 206f,
                    "METHOD" to 268f,
                    "AMOUNT" to 336f,
                    "RECEIPT / TX" to 412f,
                    "STATUS" to 522f
                )
                y = drawTableBar(cols, y)
                if (payments.isEmpty()) {
                    drawRow(listOf(Triple("No profit payments recorded yet.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    payments.forEachIndexed { idx, p ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        val amtColor = if (p.amountPaid < 0.0 || p.isAdjustment) Color.parseColor("#DC2626") else Color.parseColor("#059669")
                        drawRow(
                            listOf(
                                Triple(p.paymentCode.take(12), 34f, Color.parseColor("#0F172A")),
                                Triple("${p.memberName.take(11)} (${p.memberId})", 108f, Color.parseColor("#1E293B")),
                                Triple(p.paymentDate.take(11), 206f, Color.parseColor("#475569")),
                                Triple(p.paymentMethod.take(11), 268f, Color.parseColor("#1D4ED8")),
                                Triple(SecurityUtils.formatCurrency(p.amountPaid, currency), 336f, amtColor),
                                Triple(p.receiptNumber.ifBlank { p.transactionId }.take(18), 412f, Color.parseColor("#0369A1")),
                                Triple(p.approvalStatus.take(9), 522f, Color.parseColor("#334155"))
                            ),
                            idx
                        )
                    }
                }
            }

            ProfitDistributionReportType.FINANCIAL_PERIOD_SUMMARY -> {
                val cols = listOf(
                    "PERIOD CODE" to 34f,
                    "TITLE" to 120f,
                    "DATE RANGE" to 246f,
                    "SOURCE" to 356f,
                    "VERIFIED PROFIT" to 432f,
                    "STATUS" to 516f
                )
                y = drawTableBar(cols, y)
                val periods = uiState.pdPeriods.filter { !it.isDeleted }
                if (periods.isEmpty()) {
                    drawRow(listOf(Triple("No financial profit periods recorded yet.", 34f, Color.parseColor("#475569"))), 0)
                } else {
                    periods.forEachIndexed { idx, p ->
                        ensureSpace(26f) { drawTableBar(cols, it) }
                        drawRow(
                            listOf(
                                Triple(p.periodCode.take(13), 34f, Color.parseColor("#0F172A")),
                                Triple(p.title.take(20), 120f, Color.parseColor("#1E293B")),
                                Triple("${p.startDate}..${p.endDate}".take(20), 246f, Color.parseColor("#475569")),
                                Triple(p.profitSource.take(12), 356f, Color.parseColor("#1D4ED8")),
                                Triple(SecurityUtils.formatCurrency(p.verifiedNetProfit, currency), 432f, Color.parseColor("#059669")),
                                Triple(p.status.take(10), 516f, Color.parseColor("#334155"))
                            ),
                            idx
                        )
                    }
                }
            }
        }

        // Authorized Signature Lines
        ensureSpace(70f)
        y += 28f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#94A3B8")
        canvas.drawLine(46f, y, 220f, y, paint)
        canvas.drawLine(PAGE_WIDTH - 220f, y, PAGE_WIDTH - 46f, y, paint)
        textPaint.color = Color.parseColor("#334155")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 8.5f
        canvas.drawText("Finance Admin Verification", 46f, y + 14f, textPaint)
        canvas.drawText("Authorized Super Admin Signature", PAGE_WIDTH - 220f, y + 14f, textPaint)

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        try {
            doc.writeTo(out)
        } finally {
            runCatching { doc.close() }
        }
        return out.toByteArray()
    }

    fun buildReportTableRows(
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val stmts = filteredStatements(uiState, selectedMemberId)
        val payments = filteredPayments(uiState, selectedMemberId)

        when (reportType) {
            ProfitDistributionReportType.COMPLETE_DISTRIBUTION -> {
                rows.add(listOf("Run Code", "Title", "Date", "Net Profit", "Group (38%)", "Shareholders (60%)", "Welfare (2%)", "Basis", "Approval Status", "Approved By"))
                uiState.pdRuns.filter { !it.isDeleted }.forEach { r ->
                    rows.add(
                        listOf(
                            r.runCode,
                            r.title,
                            r.date,
                            r.netDistributableProfit.toString(),
                            r.groupAllocation.toString(),
                            r.shareholderAllocation.toString(),
                            r.welfareAllocation.toString(),
                            r.eligibleInvestmentBasis,
                            r.approvalStatus,
                            r.approvedBy
                        )
                    )
                }
            }

            ProfitDistributionReportType.INDIVIDUAL_STATEMENT -> {
                rows.add(listOf("Run Code", "Member ID", "Member Name", "Eligible Investment", "Share %", "Profit Entitlement", "Adjustment", "Effective Entitlement", "Total Paid", "Remaining Payable", "Status", "Last Payment Date"))
                stmts.forEach { s ->
                    rows.add(
                        listOf(
                            s.runCode,
                            s.memberId,
                            s.memberName,
                            s.eligibleInvestment.toString(),
                            s.investmentPercentage.toString(),
                            s.profitEntitlement.toString(),
                            s.adjustmentAmount.toString(),
                            s.effectiveEntitlement.toString(),
                            s.totalPaid.toString(),
                            s.remainingPayable.toString(),
                            s.paymentStatus,
                            s.lastPaymentDate
                        )
                    )
                }
            }

            ProfitDistributionReportType.PAID_PROFIT -> {
                rows.add(listOf("Run Code", "Member ID", "Member Name", "Effective Entitlement", "Total Paid", "Remaining Payable", "Status", "Last Payment Date"))
                stmts.filter { it.totalPaid > 0.001 }.forEach { s ->
                    rows.add(
                        listOf(
                            s.runCode,
                            s.memberId,
                            s.memberName,
                            s.effectiveEntitlement.toString(),
                            s.totalPaid.toString(),
                            s.remainingPayable.toString(),
                            s.paymentStatus,
                            s.lastPaymentDate
                        )
                    )
                }
            }

            ProfitDistributionReportType.UNPAID_PROFIT -> {
                rows.add(listOf("Run Code", "Member ID", "Member Name", "Effective Entitlement", "Total Paid", "Remaining Payable", "Status"))
                stmts.filter { it.remainingPayable > 0.001 }.forEach { s ->
                    rows.add(
                        listOf(
                            s.runCode,
                            s.memberId,
                            s.memberName,
                            s.effectiveEntitlement.toString(),
                            s.totalPaid.toString(),
                            s.remainingPayable.toString(),
                            s.paymentStatus
                        )
                    )
                }
            }

            ProfitDistributionReportType.SHAREHOLDER_INVESTMENT_PROFIT -> {
                rows.add(listOf("Member ID", "Full Name", "Total Investment", "Excluded Withdrawn", "Investment %", "Total Profit Earned", "Profit Paid", "Remaining Payable", "Latest Distribution Date"))
                val agg = uiState.memberProfitAggregates.let { list ->
                    if (!selectedMemberId.isNullOrBlank()) list.filter { it.member.memberId.equals(selectedMemberId.trim(), ignoreCase = true) } else list
                }
                if (agg.isNotEmpty()) {
                    agg.forEach { a ->
                        rows.add(
                            listOf(
                                a.member.memberId,
                                a.member.name,
                                a.totalInvestmentAmount.toString(),
                                a.excludedInvestmentAmount.toString(),
                                a.investmentPercentage.toString(),
                                a.totalProfitEarned.toString(),
                                a.totalProfitPaid.toString(),
                                a.remainingProfitPayable.toString(),
                                a.latestDistributionDate
                            )
                        )
                    }
                } else {
                    stmts.groupBy { it.memberId }.values.forEach { memberStmts ->
                        val first = memberStmts.first()
                        rows.add(
                            listOf(
                                first.memberId,
                                first.memberName,
                                (memberStmts.maxByOrNull { it.timestamp }?.eligibleInvestment ?: 0.0).toString(),
                                "0.0",
                                (memberStmts.maxByOrNull { it.timestamp }?.investmentPercentage ?: 0.0).toString(),
                                memberStmts.sumOf { it.effectiveEntitlement }.toString(),
                                memberStmts.sumOf { it.totalPaid }.toString(),
                                memberStmts.sumOf { it.remainingPayable }.toString(),
                                memberStmts.mapNotNull { it.lastPaymentDate.takeIf { d -> d.isNotBlank() } }.maxOrNull().orEmpty()
                            )
                        )
                    }
                }
            }

            ProfitDistributionReportType.GROUP_LEDGER -> {
                rows.add(listOf("Tx Code", "Run Code", "Type", "Category", "Amount", "Date", "Target / Purpose", "Document Ref", "Description", "Approval Status", "Recorded By", "Approved By"))
                uiState.pdGroupLedger.filter { !it.isDeleted }.forEach { g ->
                    rows.add(listOf(g.txCode, g.runCode, g.type, g.category, g.amount.toString(), g.date, g.recipientOrTarget, g.documentRef, g.description, g.approvalStatus, g.addedBy, g.approvedBy))
                }
            }

            ProfitDistributionReportType.WELFARE_FUND -> {
                rows.add(listOf("Tx Code", "Run Code", "Type", "Category", "Amount", "Date", "Recipient", "Document Ref", "Description", "Approval Status", "Recorded By", "Approved By"))
                uiState.pdWelfareLedger.filter { !it.isDeleted }.forEach { w ->
                    rows.add(listOf(w.txCode, w.runCode, w.type, w.category, w.amount.toString(), w.date, w.recipientName, w.documentRef, w.description, w.approvalStatus, w.addedBy, w.approvedBy))
                }
            }

            ProfitDistributionReportType.PAYMENT_HISTORY -> {
                rows.add(listOf("Payment Code", "Run Code", "Member ID", "Member Name", "Amount Paid", "Date", "Method", "Receipt No", "Transaction ID", "Status", "Adjustment", "Notes"))
                payments.forEach { p ->
                    rows.add(
                        listOf(
                            p.paymentCode,
                            p.runCode,
                            p.memberId,
                            p.memberName,
                            p.amountPaid.toString(),
                            p.paymentDate,
                            p.paymentMethod,
                            p.receiptNumber,
                            p.transactionId,
                            p.approvalStatus,
                            if (p.isAdjustment) "YES" else "NO",
                            p.notes
                        )
                    )
                }
            }

            ProfitDistributionReportType.FINANCIAL_PERIOD_SUMMARY -> {
                rows.add(listOf("Period Code", "Title", "Start Date", "End Date", "Profit Source", "Verified Net Profit", "Status", "Verified By"))
                val periods = uiState.pdPeriods.filter { !it.isDeleted }
                if (periods.isNotEmpty()) {
                    periods.forEach { p ->
                        rows.add(listOf(p.periodCode, p.title, p.startDate, p.endDate, p.profitSource, p.verifiedNetProfit.toString(), p.status, p.verifiedBy))
                    }
                } else {
                    uiState.pdRuns.filter { !it.isDeleted }.forEach { r ->
                        rows.add(listOf(r.periodCode.ifBlank { r.runCode }, r.title, r.date, r.date, r.profitSource, r.netDistributableProfit.toString(), r.approvalStatus, r.verifiedBy.ifBlank { r.approvedBy }))
                    }
                }
            }
        }
        return rows
    }

    fun buildExcelSpreadsheetXml(
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): String {
        val rows = buildReportTableRows(reportType, uiState, selectedMemberId)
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
            appendLine("""    <Style ss:ID="Title"><Font ss:Bold="1" ss:Size="13" ss:Color="#B45309"/></Style>""")
            appendLine("""    <Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0F172A" ss:Pattern="Solid"/></Style>""")
            appendLine("""  </Styles>""")
            appendLine("""  <Worksheet ss:Name="RSG_ProfitDistribution">""")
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
                    val isPlainNumber = asNum != null &&
                        (!cell.startsWith("0") || cell == "0" || cell.startsWith("0.")) &&
                        (!cell.startsWith("-0") || cell == "-0" || cell.startsWith("-0."))
                    if (isPlainNumber) {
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
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): String {
        val rows = buildReportTableRows(reportType, uiState, selectedMemberId)
        return buildString {
            appendLine("Rising Star Group (RSG),${PhoneDownloadManager.escapeCsv(reportType.title)},${SecurityUtils.currentDateString()}")
            rows.forEach { row ->
                appendLine(row.joinToString(",") { PhoneDownloadManager.escapeCsv(it) })
            }
        }
    }

    fun exportReportPdfToDownloads(
        context: Context,
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): SavedPdfResult {
        val bytes = buildReportPdfBytes(context, reportType, uiState, selectedMemberId)
        val suffix = selectedMemberId?.takeIf { it.isNotBlank() }?.let { "_${it.trim()}" } ?: ""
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
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): SavedPdfResult {
        val xml = buildExcelSpreadsheetXml(reportType, uiState, selectedMemberId)
        val suffix = selectedMemberId?.takeIf { it.isNotBlank() }?.let { "_${it.trim()}" } ?: ""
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
        reportType: ProfitDistributionReportType,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): SavedPdfResult {
        val csv = buildCsvText(reportType, uiState, selectedMemberId)
        val suffix = selectedMemberId?.takeIf { it.isNotBlank() }?.let { "_${it.trim()}" } ?: ""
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

    fun shareReport(
        context: Context,
        reportType: ProfitDistributionReportType,
        asPdf: Boolean,
        uiState: RsgUiState,
        selectedMemberId: String? = null
    ): Boolean {
        return try {
            val reportsDir = File(context.cacheDir, "reports")
            if (!reportsDir.exists()) reportsDir.mkdirs()
            val suffix = selectedMemberId?.takeIf { it.isNotBlank() }?.let { "_${it.trim()}" } ?: ""
            val ext = if (asPdf) ".pdf" else ".xls"
            val mime = if (asPdf) "application/pdf" else "application/vnd.ms-excel"
            val bytes = if (asPdf) {
                buildReportPdfBytes(context, reportType, uiState, selectedMemberId)
            } else {
                buildExcelSpreadsheetXml(reportType, uiState, selectedMemberId).toByteArray(Charsets.UTF_8)
            }
            val file = File(reportsDir, "${reportType.filePrefix}${suffix}_${SecurityUtils.currentDateString()}$ext")
            FileOutputStream(file).use { it.write(bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_SUBJECT, "RSG ${reportType.title}")
                putExtra(Intent.EXTRA_TEXT, "Rising Star Group (RSG) - ${reportType.title} (${SecurityUtils.currentDateString()})")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "Share ${reportType.title}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}
