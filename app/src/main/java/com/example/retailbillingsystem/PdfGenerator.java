package com.example.retailbillingsystem;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Environment;
import android.util.Log;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class PdfGenerator {

    public static File generateBillPdf(Context context, String billId, String date, String paymentMode, List<BilledItemDetails> items, double total, double gstTotal) {
        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(350, 700, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);

        Canvas canvas = page.getCanvas();
        Paint paint = new Paint();
        
        // --- Watermark Section ---
        drawWatermark(canvas);

        paint.setColor(Color.BLACK);
        int y = 40;
        int xStart = 20;
        int xEnd = 330;
        
        // --- Header Section ---
        paint.setTextSize(18);
        paint.setFakeBoldText(true);
        canvas.drawText("SHREE MARUTI STORE", xStart, y, paint);
        
        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        y += 20;
        canvas.drawText("GSTIN: 27AECPC6189G1ZH", xStart, y, paint);
        
        // Build QR Content: Entire Bill Details
        StringBuilder qrContent = new StringBuilder();
        qrContent.append("--- SHREE MARUTI STORE ---\n");
        qrContent.append("GSTIN: 27AECPC6189G1ZH\n");
        qrContent.append("Invoice: ").append(billId).append("\n");
        qrContent.append("Date: ").append(date).append("\n\n");
        qrContent.append("ITEMS:\n");
        for (BilledItemDetails item : items) {
            qrContent.append(item.name).append(" x").append(item.qty)
                     .append(" = ").append(String.format(Locale.US, "₹%.2f", item.price * item.qty)).append("\n");
        }
        qrContent.append("\nTOTAL: ").append(String.format(Locale.US, "₹%.2f", total)).append("\n");
        qrContent.append("GST INCL: ").append(String.format(Locale.US, "₹%.2f", gstTotal)).append("\n");
        qrContent.append("THANK YOU!");

        // Generate QR Code with the full content
        Bitmap qrBitmap = generateQrCode(qrContent.toString(), 80, 80);
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, 250, 20, null);
        }
        
        y += 30;
        canvas.drawText("Invoice ID: " + billId, xStart, y, paint);
        y += 15;
        canvas.drawText("Date: " + date, xStart, y, paint);
        y += 15;
        canvas.drawText("Payment Mode: " + paymentMode, xStart, y, paint);
        
        y += 15;
        canvas.drawLine(xStart, y, xEnd, y, paint);
        y += 20;
        
        // --- Table Header ---
        paint.setFakeBoldText(true);
        canvas.drawText("Description", xStart, y, paint);
        canvas.drawText("Qty", 180, y, paint);
        canvas.drawText("GST", 220, y, paint);
        canvas.drawText("Amount", 270, y, paint);
        paint.setFakeBoldText(false);
        
        y += 10;
        canvas.drawLine(xStart, y, xEnd, y, paint);
        y += 20;
        
        // --- Items ---
        for (BilledItemDetails item : items) {
            String name = item.name;
            if (name.length() > 22) name = name.substring(0, 19) + "...";
            
            canvas.drawText(name, xStart, y, paint);
            canvas.drawText(String.valueOf(item.qty), 185, y, paint);
            
            double itemTotal = item.price * item.qty;
            double itemGst = itemTotal * (item.gstPercent / (100.0 + item.gstPercent));
            
            canvas.drawText(String.format(Locale.US, "%.2f", itemGst), 220, y, paint);
            canvas.drawText(String.format(Locale.US, "%.2f", itemTotal), 270, y, paint);
            
            y += 20;
            if (y > 620) break;
        }
        
        y += 5;
        canvas.drawLine(xStart, y, xEnd, y, paint);
        y += 25;
        
        // --- Footer Section ---
        paint.setFakeBoldText(true);
        paint.setTextSize(12);
        canvas.drawText(String.format(Locale.US, "GRAND TOTAL: \u20B9%.2f", total), xStart, y, paint);
        
        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        y += 18;
        canvas.drawText(String.format(Locale.US, "Total GST Included: \u20B9%.2f", gstTotal), xStart, y, paint);
        
        y += 40;
        paint.setTextSize(8);
        canvas.drawText("Scan QR to copy digital invoice text", xStart, y, paint);
        y += 15;
        canvas.drawText("Thank you for shopping with Shree Maruti Store!", xStart + 40, y, paint);

        document.finishPage(page);

        File directory = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "Bills");
        if (!directory.exists()) directory.mkdirs();
        
        File file = new File(directory, billId + ".pdf");
        try {
            document.writeTo(new FileOutputStream(file));
        } catch (IOException e) {
            Log.e("PdfGenerator", "Error saving PDF", e);
            return null;
        } finally {
            document.close();
        }
        
        return file;
    }

    private static void drawWatermark(Canvas canvas) {
        Paint watermarkPaint = new Paint();
        watermarkPaint.setTextAlign(Paint.Align.CENTER);
        watermarkPaint.setAntiAlias(true);
        watermarkPaint.setAlpha(255);
        watermarkPaint.setColor(Color.rgb(255, 230, 230)); 
        watermarkPaint.setTextSize(40);
        watermarkPaint.setFakeBoldText(true);
        canvas.drawText("श्री मारुती स्टोर", 175, 300, watermarkPaint);
        watermarkPaint.setColor(Color.rgb(235, 240, 255));
        watermarkPaint.setTextSize(20);
        watermarkPaint.setFakeBoldText(false);
        canvas.drawText("किराणा मालाचे व्यापारी", 175, 340, watermarkPaint);
    }

    private static Bitmap generateQrCode(String content, int width, int height) {
        QRCodeWriter writer = new QRCodeWriter();
        try {
            BitMatrix bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, width, height);
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    bitmap.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bitmap;
        } catch (WriterException e) {
            return null;
        }
    }

    public static class BilledItemDetails {
        public String name;
        public int qty;
        public double price;
        public double gstPercent;

        public BilledItemDetails(String name, int qty, double price, double gstPercent) {
            this.name = name;
            this.qty = qty;
            this.price = price;
            this.gstPercent = gstPercent;
        }
    }
}