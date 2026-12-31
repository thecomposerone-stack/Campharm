package com.example.util

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.R
import com.example.data.model.InvoiceWithItems
import com.example.ui.state.formatAmountOnly
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Generates deterministic thermal-receipt barcode stripes, plain-text thermal receipts,
 * and escaped 80mm HTML receipts printed via Android's built-in PrintManager.
 */
object InvoicePrinter {

    // Retain the active offscreen WebView until print finishes so it is not GC'd before onPageFinished.
    private var activePrintWebView: WebView? = null

    fun discountPercentLabel(subtotal: Double, discountAmount: Double): String {
        if (subtotal <= 0.0 || discountAmount <= 0.0) return ""
        val pct = (discountAmount / subtotal) * 100.0
        val rounded = pct.roundToInt()
        return if (kotlin.math.abs(pct - rounded) < 0.05) {
            "$rounded%"
        } else {
            String.format(Locale.ENGLISH, "%.1f%%", pct)
        }
    }

    fun paymentMethodWithEnglish(labelAr: String): String = when (labelAr) {
        "نقدي" -> "نقدي (Cash)"
        "بطاقة (قيد)" -> "بطاقة (Card)"
        "تحويل بنكي" -> "تحويل بنكي (Transfer)"
        "تأمين" -> "تأمين (Insurance)"
        "آجل" -> "آجل (Credit)"
        else -> labelAr
    }

    /** Generates a clean deterministic visual bar-width sequence (bar, space, ...) for the invoice number. */
    fun barcodeModules(code: String): List<Int> {
        val clean = code.ifBlank { "INV-0000" }
        val modules = mutableListOf(2, 1, 1, 1, 2, 1) // start guard
        clean.forEachIndexed { index, ch ->
            val v = ch.code + index * 17
            modules.add(((v % 3) + 1))
            modules.add((((v / 3) % 2) + 1))
            modules.add((((v / 7) % 3) + 1))
            modules.add((((v / 11) % 2) + 1))
        }
        modules.addAll(listOf(2, 1, 1, 2, 2)) // stop guard
        return modules
    }

    fun buildPlainTextReceipt(
        invoiceWithItems: InvoiceWithItems,
        currency: String,
        pharmacyName: String,
        paidAmount: Double? = null,
    ): String {
        val inv = invoiceWithItems.invoice
        val title = pharmacyName.ifBlank { "صيدليتي" }
        val doubleLine = "================================================"
        val dashLine = "------------------------------------------------"
        val sb = StringBuilder()

        sb.appendLine(doubleLine)
        sb.appendLine(title.centerIn(48))
        sb.appendLine(dashLine)
        sb.appendLine("رقم الفاتورة: #${inv.invoiceNumber}   التاريخ: ${inv.formattedDate()}")
        val cashier = inv.createdByName.ifBlank { "-" }
        sb.appendLine("الكاشير: $cashier   الوقت: ${inv.formattedTimeAr()}")
        if (inv.customerName.isNotBlank()) {
            sb.appendLine("العميل: ${inv.customerName}")
        }
        if (inv.isVoided) {
            sb.appendLine("الحالة: ملغاة / مرتجعة")
            if (inv.voidReason.isNotBlank()) sb.appendLine("سبب الإلغاء: ${inv.voidReason}")
        }
        sb.appendLine(doubleLine)
        sb.appendLine(String.format(Locale.ENGLISH, "%-22s %5s %8s %9s", "الصنف", "الكمية", "السعر", "الإجمالي"))
        sb.appendLine(dashLine)
        invoiceWithItems.items.forEach { item ->
            val name = item.medicineName.take(22)
            sb.appendLine(
                String.format(
                    Locale.ENGLISH,
                    "%-22s %5d %8s %9s",
                    name,
                    item.quantity,
                    formatAmountOnly(item.unitSalePrice),
                    formatAmountOnly(item.lineTotal),
                ),
            )
            if (item.medicineName.length > 22) {
                sb.appendLine(item.medicineName.drop(22))
            }
            sb.appendLine()
        }
        sb.appendLine(doubleLine)
        sb.appendLine("المجموع الفرعي: ${formatAmountOnly(inv.subtotal)}")
        if (inv.discountAmount > 0.0) {
            val pct = discountPercentLabel(inv.subtotal, inv.discountAmount)
            val label = if (pct.isNotEmpty()) "الخصم ($pct):" else "الخصم:"
            sb.appendLine("$label -${formatAmountOnly(inv.discountAmount)}")
        }
        sb.appendLine(dashLine)
        sb.appendLine("الإجمالي المطلوب: ${formatAmountOnly(inv.netTotal)} $currency")
        sb.appendLine(dashLine)
        sb.appendLine("طريقة الدفع: ${paymentMethodWithEnglish(inv.paymentMethod)}")
        if (paidAmount != null && paidAmount >= 0.0 && !inv.isVoided) {
            val change = (paidAmount - inv.netTotal).coerceAtLeast(0.0)
            sb.appendLine("المدفوع: ${formatAmountOnly(paidAmount)}    الباقي للعميل: ${formatAmountOnly(change)}")
        }
        sb.appendLine(doubleLine)
        sb.appendLine("نتمنى لكم دوام الصحة والعافية - شكراً لزيارتكم".centerIn(48))
        sb.appendLine(doubleLine)
        return sb.toString()
    }

    fun printInvoice(
        context: Context,
        invoiceWithItems: InvoiceWithItems,
        currency: String,
        pharmacyName: String,
        pharmacyLogoPath: String = "",
        paidAmount: Double? = null,
    ): Result<Unit> = runCatching {
        val html = buildThermalHtml(
            context = context,
            invoiceWithItems = invoiceWithItems,
            currency = currency,
            pharmacyName = pharmacyName,
            pharmacyLogoPath = pharmacyLogoPath,
            paidAmount = paidAmount,
        )
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("خدمة الطباعة غير متوفرة على هذا الجهاز")

        val webView = WebView(context).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
        }
        activePrintWebView = webView

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view == null) return
                val jobName = "CamPharma_${invoiceWithItems.invoice.invoiceNumber}"
                val adapter = view.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A5)
                    .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                runCatching {
                    printManager.print(jobName, adapter, attrs)
                }
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun buildThermalHtml(
        context: Context,
        invoiceWithItems: InvoiceWithItems,
        currency: String,
        pharmacyName: String,
        pharmacyLogoPath: String,
        paidAmount: Double?,
    ): String {
        val inv = invoiceWithItems.invoice
        val cairoBase64 = runCatching {
            context.resources.openRawResource(R.font.cairo).use { input ->
                Base64.encodeToString(input.readBytes(), Base64.NO_WRAP)
            }
        }.getOrNull()

        val logoDataUri = runCatching {
            if (pharmacyLogoPath.isBlank()) return@runCatching null
            val f = File(pharmacyLogoPath)
            if (!f.exists() || f.length() > 1_500_000L) return@runCatching null
            val mime = when (f.extension.lowercase(Locale.ENGLISH)) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            "data:$mime;base64,${Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)}"
        }.getOrNull()

        val fontFaceCss = if (!cairoBase64.isNullOrBlank()) {
            """
            @font-face {
                font-family: 'CairoLocal';
                src: url('data:font/truetype;charset=utf-8;base64,$cairoBase64') format('truetype');
                font-weight: 400 700;
            }
            """.trimIndent()
        } else {
            ""
        }

        val itemsHtml = buildString {
            invoiceWithItems.items.forEach { item ->
                append(
                    """
                    <tr>
                        <td class="item-name" dir="ltr">${escapeHtml(item.medicineName)}</td>
                        <td class="num center">${item.quantity}</td>
                        <td class="num end">${escapeHtml(formatAmountOnly(item.unitSalePrice))}</td>
                        <td class="num end strong">${escapeHtml(formatAmountOnly(item.lineTotal))}</td>
                    </tr>
                    """.trimIndent(),
                )
            }
        }

        val discountHtml = if (inv.discountAmount > 0.0) {
            val pct = discountPercentLabel(inv.subtotal, inv.discountAmount)
            val label = if (pct.isNotEmpty()) "الخصم ($pct):" else "الخصم:"
            """
            <div class="summary-row">
                <span>${escapeHtml(label)}</span>
                <span class="num">-${escapeHtml(formatAmountOnly(inv.discountAmount))}</span>
            </div>
            """.trimIndent()
        } else {
            ""
        }

        val paidHtml = if (paidAmount != null && paidAmount >= 0.0 && !inv.isVoided) {
            val change = (paidAmount - inv.netTotal).coerceAtLeast(0.0)
            """
            <div class="meta-row">
                <span>المدفوع: <strong class="num">${escapeHtml(formatAmountOnly(paidAmount))}</strong></span>
                <span>الباقي للعميل: <strong class="num">${escapeHtml(formatAmountOnly(change))}</strong></span>
            </div>
            """.trimIndent()
        } else {
            ""
        }

        val voidBannerHtml = if (inv.isVoided) {
            """
            <div class="void-banner">فاتورة ملغاة / مرتجعة${if (inv.voidReason.isNotBlank()) " - ${escapeHtml(inv.voidReason)}" else ""}</div>
            """.trimIndent()
        } else {
            ""
        }

        val logoHtml = if (!logoDataUri.isNullOrBlank()) {
            """<img class="logo" src="$logoDataUri" alt="logo" />"""
        } else {
            ""
        }

        val barcodeSvg = buildBarcodeSvg(inv.invoiceNumber)

        return """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
        <meta charset="UTF-8" />
        <style>
            $fontFaceCss
            @page { margin: 8mm; }
            body {
                font-family: 'CairoLocal', 'Cairo', sans-serif;
                color: #111;
                background: #fff;
                margin: 0 auto;
                padding: 12px;
                max-width: 80mm;
                font-size: 14px;
                line-height: 1.5;
            }
            .center-block { text-align: center; }
            .logo { width: 52px; height: 52px; object-fit: cover; border-radius: 50%; margin-bottom: 6px; border: 1px solid #ddd; }
            .shop-name { font-size: 20px; font-weight: 700; margin: 2px 0; }
            .double-rule { border-top: 2px solid #111; border-bottom: 1.5px solid #111; height: 2px; margin: 8px 0; }
            .dash-rule { border-top: 1.2px dashed #444; margin: 8px 0; }
            .meta-row { display: flex; justify-content: space-between; gap: 8px; font-size: 12.5px; margin: 3px 0; }
            .void-banner { text-align: center; border: 1.5px solid #111; padding: 4px; font-weight: 700; margin: 6px 0; font-size: 13px; }
            table { width: 100%; border-collapse: collapse; margin: 4px 0; }
            th { font-size: 13px; font-weight: 700; padding: 5px 2px; border-bottom: 1.2px dashed #444; }
            th.item-col { text-align: left; }
            td { padding: 8px 2px; vertical-align: top; border-bottom: 0.6px dotted #ddd; }
            td.item-name { text-align: left; font-size: 15.5px; font-weight: 400; line-height: 1.4; width: 46%; word-break: break-word; }
            .num { font-variant-numeric: tabular-nums; direction: ltr; unicode-bidi: embed; }
            .center { text-align: center; width: 14%; font-size: 14.5px; font-weight: 500; }
            .end { text-align: end; width: 20%; font-size: 13.5px; }
            .strong { font-weight: 500; }
            .summary-row { display: flex; justify-content: space-between; font-size: 14px; margin: 4px 0; }
            .total-row { display: flex; justify-content: space-between; align-items: center; margin: 6px 0; }
            .total-label { font-size: 18px; font-weight: 700; }
            .total-value { font-size: 22px; font-weight: 700; font-variant-numeric: tabular-nums; }
            .barcode-wrap { text-align: center; margin-top: 8px; }
            .barcode-code { font-size: 11px; letter-spacing: 1px; margin-top: 2px; direction: ltr; }
            .footer { text-align: center; font-size: 12.5px; font-weight: 500; margin-top: 8px; }
        </style>
        </head>
        <body>
            <div class="double-rule"></div>
            <div class="center-block">
                $logoHtml
                <div class="shop-name">${escapeHtml(pharmacyName.ifBlank { "صيدليتي" })}</div>
            </div>
            <div class="dash-rule"></div>
            <div class="meta-row">
                <span>رقم الفاتورة: <strong class="num">#${escapeHtml(inv.invoiceNumber)}</strong></span>
                <span>التاريخ: <span class="num">${escapeHtml(inv.formattedDate())}</span></span>
            </div>
            <div class="meta-row">
                <span>الكاشير: <strong>${escapeHtml(inv.createdByName.ifBlank { "-" })}</strong></span>
                <span>الوقت: <span class="num">${escapeHtml(inv.formattedTimeAr())}</span></span>
            </div>
            ${if (inv.customerName.isNotBlank()) """<div class="meta-row"><span>العميل: ${escapeHtml(inv.customerName)}</span></div>""" else ""}
            $voidBannerHtml
            <div class="double-rule"></div>
            <table>
                <thead>
                    <tr>
                        <th class="item-col">الصنف</th>
                        <th style="text-align:center;">الكمية</th>
                        <th style="text-align:end;">السعر</th>
                        <th style="text-align:end;">الإجمالي</th>
                    </tr>
                </thead>
                <tbody>
                    $itemsHtml
                </tbody>
            </table>
            <div class="double-rule"></div>
            <div class="summary-row">
                <span>المجموع الفرعي:</span>
                <span class="num">${escapeHtml(formatAmountOnly(inv.subtotal))}</span>
            </div>
            $discountHtml
            <div class="dash-rule"></div>
            <div class="total-row">
                <span class="total-label">${if (inv.isVoided) "الإجمالي (ملغاة):" else "الإجمالي المطلوب:"}</span>
                <span class="total-value">${escapeHtml(formatAmountOnly(inv.netTotal))} ${escapeHtml(currency)}</span>
            </div>
            <div class="dash-rule"></div>
            <div class="summary-row">
                <span>طريقة الدفع:</span>
                <span>${escapeHtml(paymentMethodWithEnglish(inv.paymentMethod))}</span>
            </div>
            $paidHtml
            <div class="double-rule"></div>
            <div class="barcode-wrap">
                $barcodeSvg
                <div class="barcode-code">${escapeHtml(inv.invoiceNumber)}</div>
            </div>
            <div class="footer">نتمنى لكم دوام الصحة والعافية - شكراً لزيارتكم</div>
            <div class="double-rule"></div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun buildBarcodeSvg(code: String): String {
        val modules = barcodeModules(code)
        val totalWidth = modules.sum()
        val height = 42
        var x = 0
        val rects = buildString {
            modules.forEachIndexed { idx, width ->
                if (idx % 2 == 0) {
                    append("""<rect x="$x" y="0" width="$width" height="$height" fill="#111" />""")
                }
                x += width
            }
        }
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $totalWidth $height" width="210" height="$height" shape-rendering="crispEdges">$rects</svg>"""
    }

    private fun escapeHtml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun String.centerIn(width: Int): String {
        if (length >= width) return this
        val pad = (width - length) / 2
        return " ".repeat(pad) + this
    }
}
