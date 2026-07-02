package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfInvoiceGenerator {
    private const val TAG = "PdfInvoiceGenerator"

    fun generateInvoicePdf(
        context: Context,
        settings: BusinessSettings,
        invoice: Invoice,
        items: List<InvoiceItem>
    ): File? {
        val pdfDocument = PdfDocument()
        
        // standard A4 size is 595 x 842 pixels at 72 DPI
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint()
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
            color = Color.BLACK
        }
        val subTitlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 10f
            color = Color.DKGRAY
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            color = Color.WHITE
        }
        val boldPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            color = Color.BLACK
        }
        val regularPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = 10f
            color = Color.BLACK
        }

        var yPos = 40f

        // 1. Draw Title Header
        canvas.drawText("TAX INVOICE", 240f, yPos, titlePaint)
        yPos += 30f

        // 2. Business Information
        canvas.drawText(settings.businessName, 40f, yPos, boldPaint.apply { textSize = 14f })
        boldPaint.textSize = 10f // Reset
        yPos += 16f
        canvas.drawText("Address: ${settings.address}", 40f, yPos, subTitlePaint)
        yPos += 14f
        canvas.drawText("GSTIN: ${settings.gstNumber} | Phone: ${settings.phone}", 40f, yPos, subTitlePaint)
        yPos += 20f

        // Horizontal line
        canvas.drawLine(40f, yPos, 555f, yPos, paint.apply { color = Color.LTGRAY; strokeWidth = 1f })
        yPos += 20f

        // 3. Invoice & Customer Info
        val sdf = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
        val dateStr = sdf.format(Date(invoice.date))

        canvas.drawText("Invoice No: ${invoice.invoiceNumber}", 40f, yPos, boldPaint)
        canvas.drawText("Date: $dateStr", 350f, yPos, regularPaint)
        yPos += 16f
        canvas.drawText("Bill To: ${invoice.customerName}", 40f, yPos, boldPaint)
        canvas.drawText("Payment: ${invoice.paymentMethod}", 350f, yPos, regularPaint)
        yPos += 14f
        canvas.drawText("Customer Phone: ${invoice.customerPhone}", 40f, yPos, subTitlePaint)
        yPos += 24f

        // 4. Products Table Headers
        // Header background box
        canvas.drawRect(40f, yPos - 12f, 555f, yPos + 16f, paint.apply { color = 0xFF1B5E20.toInt() }) // Elegant Forest Green header
        canvas.drawText("Item Name", 45f, yPos + 4f, headerPaint)
        canvas.drawText("Rate", 260f, yPos + 4f, headerPaint)
        canvas.drawText("Qty", 330f, yPos + 4f, headerPaint)
        canvas.drawText("GST %", 390f, yPos + 4f, headerPaint)
        canvas.drawText("Total (₹)", 480f, yPos + 4f, headerPaint)
        yPos += 28f

        // Table Rows
        paint.color = Color.LTGRAY
        paint.strokeWidth = 0.5f

        for (item in items) {
            canvas.drawText(item.productName, 45f, yPos, regularPaint)
            canvas.drawText(String.format(Locale.getDefault(), "%.2f", item.price), 260f, yPos, regularPaint)
            canvas.drawText(item.quantity.toString(), 330f, yPos, regularPaint)
            canvas.drawText("${item.gstRate}%", 390f, yPos, regularPaint)
            canvas.drawText(String.format(Locale.getDefault(), "%.2f", item.total), 480f, yPos, boldPaint)
            
            yPos += 10f
            canvas.drawLine(40f, yPos, 555f, yPos, paint)
            yPos += 16f

            // Handle page overflow just in case
            if (yPos > 700f) {
                break
            }
        }

        yPos += 10f
        // 5. Invoice Totals Summary Box
        val summaryX = 350f
        val calculatedSubtotal = invoice.totalAmount - invoice.totalTax + invoice.discount
        
        canvas.drawText("Subtotal (Excl. GST):", summaryX, yPos, regularPaint)
        canvas.drawText(String.format(Locale.getDefault(), "₹%.2f", calculatedSubtotal), 480f, yPos, regularPaint)
        yPos += 16f

        canvas.drawText("CGST (Central GST):", summaryX, yPos, regularPaint)
        canvas.drawText(String.format(Locale.getDefault(), "₹%.2f", invoice.totalTax / 2.0), 480f, yPos, regularPaint)
        yPos += 16f

        canvas.drawText("SGST (State GST):", summaryX, yPos, regularPaint)
        canvas.drawText(String.format(Locale.getDefault(), "₹%.2f", invoice.totalTax / 2.0), 480f, yPos, regularPaint)
        yPos += 16f

        canvas.drawText("Discount:", summaryX, yPos, regularPaint)
        canvas.drawText(String.format(Locale.getDefault(), "-₹%.2f", invoice.discount), 480f, yPos, regularPaint)
        yPos += 20f

        // Final total line
        canvas.drawLine(summaryX, yPos - 8f, 555f, yPos - 8f, paint)
        canvas.drawText("Grand Total (Incl. GST):", summaryX, yPos, boldPaint.apply { textSize = 11f })
        canvas.drawText(String.format(Locale.getDefault(), "₹%.2f", invoice.totalAmount), 480f, yPos, boldPaint)
        boldPaint.textSize = 10f // Reset

        // 6. Declarations & Greetings
        yPos += 50f
        canvas.drawText("Terms & Conditions:", 40f, yPos, boldPaint)
        yPos += 14f
        canvas.drawText("1. Goods once sold will not be taken back or exchanged.", 40f, yPos, subTitlePaint)
        yPos += 12f
        canvas.drawText("2. Subject to local jurisdiction.", 40f, yPos, subTitlePaint)
        yPos += 40f

        canvas.drawText("Thank you for your business!", 210f, yPos, boldPaint.apply { textSize = 12f })

        pdfDocument.finishPage(page)

        // Save PDF to cache or external files directory
        val file = File(context.cacheDir, "Invoice-${invoice.invoiceNumber}.pdf")
        return try {
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()
            file
        } catch (e: Exception) {
            Log.e(TAG, "Error generating PDF", e)
            pdfDocument.close()
            null
        }
    }

    fun shareInvoicePdf(context: Context, file: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "com.aistudio.billinginventory.xqtzp.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Tax Invoice - GST Billing")
                putExtra(Intent.EXTRA_TEXT, "Please find attached your Tax Invoice for your purchase.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Invoice via"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share PDF", e)
            Toast.makeText(context, "Failed to share: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun printInvoicePdf(context: Context, file: File) {
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val printAdapter = PrintJobAdapter(file)
            val printAttributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
            printManager.print("Invoice-${file.nameWithoutExtension}", printAdapter, printAttributes)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to print PDF", e)
            Toast.makeText(context, "Printing error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

// Custom PrintDocumentAdapter for PDF print jobs
class PrintJobAdapter(private val file: File) : android.print.PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: android.os.CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: android.os.Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }

        val info = android.print.PrintDocumentInfo.Builder(file.name)
            .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out android.print.PageRange>?,
        destination: android.os.ParcelFileDescriptor?,
        cancellationSignal: android.os.CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        try {
            val input = java.io.FileInputStream(file)
            val output = java.io.FileOutputStream(destination?.fileDescriptor)
            
            val buf = ByteArray(1024)
            var bytesRead: Int
            while (input.read(buf).also { bytesRead = it } > 0) {
                output.write(buf, 0, bytesRead)
            }
            
            callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            input.close()
            output.close()
        } catch (e: Exception) {
            callback?.onWriteFailed(e.message)
        }
    }
}
