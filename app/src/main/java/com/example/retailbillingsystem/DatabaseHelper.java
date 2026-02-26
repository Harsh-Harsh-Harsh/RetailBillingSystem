package com.example.retailbillingsystem;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "RetailBilling.db";
    private static final int DATABASE_VERSION = 9; // Incremented to clear database

    private static final String SLAB_NIL = "NIL";
    private static final String SLAB_5 = "SLAB_5";
    private static final String SLAB_12 = "SLAB_12";
    private static final String SLAB_18 = "SLAB_18";
    private static final String SLAB_28 = "SLAB_28";

    public static final String TABLE_PRODUCTS = "products";
    public static final String TABLE_GST_RATES = "gst_rates";
    public static final String TABLE_BILLED_INFORMATION = "billed_information";
    public static final String TABLE_DELIVERY_TRACKING = "delivery_tracking";
    public static final String TABLE_INVENTORY_HISTORY = "inventory_history";
    public static final String TABLE_BILLS = "bills";

    public static final String COL_BARCODE = "barcode";
    public static final String COL_NAME = "name";
    public static final String COL_PRICE = "price";
    public static final String COL_GST_RATE_ID = "gst_rate_id";

    public static final String COL_GST_ID = "gst_id";
    public static final String COL_GST_PERCENT = "gst_percent";
    public static final String COL_GST_SLAB_CODE = "slab_code";
    public static final String COL_GST_SLAB_NAME = "slab_name";

    public static final String COL_BILL_ID = "bill_id";
    public static final String COL_PRODUCT_BARCODE = "product_barcode";
    public static final String COL_QUANTITY = "quantity";
    public static final String COL_UNIT_PRICE = "unit_price";
    public static final String COL_GST_PERCENT_SNAPSHOT = "gst_percent_snapshot";
    public static final String COL_LINE_TOTAL = "line_total";
    public static final String COL_BILLED_AT = "billed_at";

    public static final String COL_BILL_MASTER_ID = "bill_id";
    public static final String COL_BILL_TOTAL = "total_amount";
    public static final String COL_BILL_GST = "total_gst";
    public static final String COL_BILL_PAYMENT_MODE = "payment_mode";
    public static final String COL_BILL_DATE = "bill_date";

    public static final String COL_HIST_ID = "hist_id";
    public static final String COL_HIST_DAY = "day";
    public static final String COL_HIST_MONTH = "month";
    public static final String COL_HIST_YEAR = "year";

    public static final String COL_TRACKING_ID = "tracking_id";
    public static final String COL_ORDER_ID = "order_id";
    public static final String COL_STATUS = "status";
    public static final String COL_UPDATED_AT = "updated_at";
    public static final String COL_NOTES = "notes";
    public static final String COL_ADDRESS = "address";
    public static final String COL_TO_BE_PAID = "to_be_paid";
    public static final String COL_DELIVERY_TIME = "delivery_time";

    public static class GstRate {
        public long id;
        public String slabCode;
        public String slabName;
        public double percent;

        public GstRate(long id, String slabCode, String slabName, double percent) {
            this.id = id;
            this.slabCode = slabCode;
            this.slabName = slabName;
            this.percent = percent;
        }
    }

    public static class InventoryRecord {
        public String productName;
        public int qtySold;
        public double earning;
        public String date;

        public InventoryRecord(String productName, int qtySold, double earning, String date) {
            this.productName = productName;
            this.qtySold = qtySold;
            this.earning = earning;
            this.date = date;
        }
    }

    public static class BillSummary {
        public String billId;
        public double total;
        public String date;
        public String paymentMode;

        public BillSummary(String billId, double total, String date, String paymentMode) {
            this.billId = billId;
            this.total = total;
            this.date = date;
            this.paymentMode = paymentMode;
        }
    }

    public static class DeliveryItem {
        public String orderId;
        public String address;
        public boolean toBePaid;
        public String deliveryTime;
        public String status;

        public DeliveryItem(String orderId, String address, boolean toBePaid, String deliveryTime, String status) {
            this.orderId = orderId;
            this.address = address;
            this.toBePaid = toBePaid;
            this.deliveryTime = deliveryTime;
            this.status = status;
        }
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_GST_RATES + " (" +
                COL_GST_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_GST_SLAB_CODE + " TEXT UNIQUE NOT NULL, " +
                COL_GST_SLAB_NAME + " TEXT NOT NULL, " +
                COL_GST_PERCENT + " REAL NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_PRODUCTS + " (" +
                COL_BARCODE + " TEXT PRIMARY KEY, " +
                COL_NAME + " TEXT NOT NULL, " +
                COL_PRICE + " REAL NOT NULL, " +
                COL_GST_RATE_ID + " INTEGER NOT NULL, " +
                "FOREIGN KEY(" + COL_GST_RATE_ID + ") REFERENCES " + TABLE_GST_RATES + "(" + COL_GST_ID + "))");

        db.execSQL("CREATE TABLE " + TABLE_BILLS + " (" +
                COL_BILL_MASTER_ID + " TEXT PRIMARY KEY, " +
                COL_BILL_TOTAL + " REAL NOT NULL, " +
                COL_BILL_GST + " REAL NOT NULL, " +
                COL_BILL_PAYMENT_MODE + " TEXT NOT NULL, " +
                COL_BILL_DATE + " INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE " + TABLE_BILLED_INFORMATION + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_BILL_ID + " TEXT NOT NULL, " +
                COL_PRODUCT_BARCODE + " TEXT NOT NULL, " +
                COL_QUANTITY + " INTEGER NOT NULL, " +
                COL_UNIT_PRICE + " REAL NOT NULL, " +
                COL_GST_PERCENT_SNAPSHOT + " REAL NOT NULL, " +
                COL_LINE_TOTAL + " REAL NOT NULL, " +
                COL_BILLED_AT + " INTEGER NOT NULL, " +
                "FOREIGN KEY(" + COL_BILL_ID + ") REFERENCES " + TABLE_BILLS + "(" + COL_BILL_MASTER_ID + "))");

        db.execSQL("CREATE TABLE " + TABLE_DELIVERY_TRACKING + " (" +
                COL_TRACKING_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_ORDER_ID + " TEXT UNIQUE NOT NULL, " +
                COL_STATUS + " TEXT NOT NULL, " +
                COL_UPDATED_AT + " INTEGER NOT NULL, " +
                COL_ADDRESS + " TEXT, " +
                COL_TO_BE_PAID + " INTEGER, " +
                COL_DELIVERY_TIME + " TEXT, " +
                COL_NOTES + " TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_INVENTORY_HISTORY + " (" +
                COL_HIST_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_PRODUCT_BARCODE + " TEXT NOT NULL, " +
                COL_QUANTITY + " INTEGER NOT NULL, " +
                COL_HIST_DAY + " INTEGER NOT NULL, " +
                COL_HIST_MONTH + " INTEGER NOT NULL, " +
                COL_HIST_YEAR + " INTEGER NOT NULL, " +
                COL_BILLED_AT + " INTEGER NOT NULL)");

        seedGstSlabs(db);
        // Products are NOT prepopulated now to ensure a clear database as requested
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_INVENTORY_HISTORY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BILLED_INFORMATION);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BILLS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_DELIVERY_TRACKING);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PRODUCTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_GST_RATES);
        onCreate(db);
    }

    private void seedGstSlabs(SQLiteDatabase db) {
        insertGstSlab(db, SLAB_NIL, "Essential / Exempt", 0.0);
        insertGstSlab(db, SLAB_5, "Household Necessities", 5.0);
        insertGstSlab(db, SLAB_12, "Standard Slab - I", 12.0);
        insertGstSlab(db, SLAB_18, "Standard Slab - II", 18.0);
        insertGstSlab(db, SLAB_28, "Luxury / Sin Goods", 28.0);
    }

    private void insertGstSlab(SQLiteDatabase db, String code, String name, double percent) {
        ContentValues values = new ContentValues();
        values.put(COL_GST_SLAB_CODE, code);
        values.put(COL_GST_SLAB_NAME, name);
        values.put(COL_GST_PERCENT, percent);
        db.insertWithOnConflict(TABLE_GST_RATES, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private long getGstRateIdByPercent(SQLiteDatabase db, double gstPercent) {
        Cursor cursor = db.query(TABLE_GST_RATES, new String[]{COL_GST_ID}, COL_GST_PERCENT + "=?", new String[]{String.valueOf(gstPercent)}, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            long id = cursor.getLong(0);
            cursor.close();
            return id;
        }
        if (cursor != null) cursor.close();
        return -1L;
    }

    private long getGstRateIdByCode(SQLiteDatabase db, String slabCode) {
        Cursor cursor = db.query(TABLE_GST_RATES, new String[]{COL_GST_ID}, COL_GST_SLAB_CODE + "=?", new String[]{slabCode}, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            long id = cursor.getLong(0);
            cursor.close();
            return id;
        }
        if (cursor != null) cursor.close();
        return -1L;
    }

    private void insertProduct(SQLiteDatabase db, String barcode, String name, double price, double gstPercent) {
        long gstRateId = getGstRateIdByPercent(db, gstPercent);
        if (gstRateId < 0) {
            gstRateId = getGstRateIdByCode(db, SLAB_NIL);
        }
        ContentValues productValues = new ContentValues();
        productValues.put(COL_BARCODE, barcode);
        productValues.put(COL_NAME, name);
        productValues.put(COL_PRICE, price);
        productValues.put(COL_GST_RATE_ID, gstRateId);
        db.insertWithOnConflict(TABLE_PRODUCTS, null, productValues, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<GstRate> getGstRates() {
        List<GstRate> rates = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(TABLE_GST_RATES, new String[]{COL_GST_ID, COL_GST_SLAB_CODE, COL_GST_SLAB_NAME, COL_GST_PERCENT}, null, null, null, null, COL_GST_ID + " ASC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                rates.add(new GstRate(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getDouble(3)));
            }
            cursor.close();
        }
        return rates;
    }

    public void updateGstRatePercent(String slabCode, double newPercent) {
        ContentValues values = new ContentValues();
        values.put(COL_GST_PERCENT, newPercent);
        getWritableDatabase().update(TABLE_GST_RATES, values, COL_GST_SLAB_CODE + "=?", new String[]{slabCode});
    }

    public ProductDatabase.Product getProductByBarcode(String barcode) {
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT p." + COL_BARCODE + ", p." + COL_NAME + ", p." + COL_PRICE + ", g." + COL_GST_PERCENT +
                " FROM " + TABLE_PRODUCTS + " p" +
                " JOIN " + TABLE_GST_RATES + " g ON p." + COL_GST_RATE_ID + " = g." + COL_GST_ID +
                " WHERE p." + COL_BARCODE + " = ?";
        Cursor cursor = db.rawQuery(sql, new String[]{barcode});
        if (cursor != null && cursor.moveToFirst()) {
            ProductDatabase.Product product = new ProductDatabase.Product(cursor.getString(0), cursor.getString(1), cursor.getDouble(2), cursor.getDouble(3));
            cursor.close();
            return product;
        }
        if (cursor != null) cursor.close();
        return null;
    }

    public List<ProductDatabase.Product> getAllProducts() {
        List<ProductDatabase.Product> products = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT p." + COL_BARCODE + ", p." + COL_NAME + ", p." + COL_PRICE + ", g." + COL_GST_PERCENT +
                " FROM " + TABLE_PRODUCTS + " p" +
                " JOIN " + TABLE_GST_RATES + " g ON p." + COL_GST_RATE_ID + " = g." + COL_GST_ID +
                " ORDER BY p." + COL_NAME + " COLLATE NOCASE ASC";
        Cursor cursor = db.rawQuery(sql, null);
        if (cursor != null) {
            while (cursor.moveToNext()) {
                products.add(new ProductDatabase.Product(cursor.getString(0), cursor.getString(1), cursor.getDouble(2), cursor.getDouble(3)));
            }
            cursor.close();
        }
        return products;
    }

    public void addOrUpdateProduct(String barcode, String name, double price, double gstPercent) {
        insertProduct(getWritableDatabase(), barcode, name, price, gstPercent);
    }

    public void deleteProduct(String barcode) {
        getWritableDatabase().delete(TABLE_PRODUCTS, COL_BARCODE + "=?", new String[]{barcode});
    }

    public void createBill(String billId, double total, double gst, String paymentMode) {
        ContentValues values = new ContentValues();
        values.put(COL_BILL_MASTER_ID, billId);
        values.put(COL_BILL_TOTAL, total);
        values.put(COL_BILL_GST, gst);
        values.put(COL_BILL_PAYMENT_MODE, paymentMode);
        values.put(COL_BILL_DATE, System.currentTimeMillis());
        getWritableDatabase().insert(TABLE_BILLS, null, values);
    }

    public List<BillSummary> getAllBills() {
        List<BillSummary> bills = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(TABLE_BILLS, new String[]{COL_BILL_MASTER_ID, COL_BILL_TOTAL, COL_BILL_DATE, COL_BILL_PAYMENT_MODE}, null, null, null, null, COL_BILL_DATE + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(cursor.getLong(2));
                String dateStr = cal.get(Calendar.DAY_OF_MONTH) + "/" + (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.YEAR);
                bills.add(new BillSummary(cursor.getString(0), cursor.getDouble(1), dateStr, cursor.getString(3)));
            }
            cursor.close();
        }
        return bills;
    }

    public void recordInventoryTransaction(String barcode, int quantity) {
        Calendar cal = Calendar.getInstance();
        ContentValues values = new ContentValues();
        values.put(COL_PRODUCT_BARCODE, barcode);
        values.put(COL_QUANTITY, quantity);
        values.put(COL_HIST_DAY, cal.get(Calendar.DAY_OF_MONTH));
        values.put(COL_HIST_MONTH, cal.get(Calendar.MONTH) + 1); // 1-12
        values.put(COL_HIST_YEAR, cal.get(Calendar.YEAR));
        values.put(COL_BILLED_AT, System.currentTimeMillis());
        getWritableDatabase().insert(TABLE_INVENTORY_HISTORY, null, values);
    }

    public double getMonthRevenue(int month, int year) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT SUM(" + COL_BILL_TOTAL + ") FROM " + TABLE_BILLS + 
                " WHERE strftime('%m', " + COL_BILL_DATE + "/1000, 'unixepoch') = ? " +
                " AND strftime('%Y', " + COL_BILL_DATE + "/1000, 'unixepoch') = ?",
                new String[]{String.format(Locale.US, "%02d", month), String.valueOf(year)});
        double rev = 0;
        if (cursor != null && cursor.moveToFirst()) {
            rev = cursor.getDouble(0);
            cursor.close();
        }
        return rev;
    }

    public double getYearRevenue(int year) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT SUM(" + COL_BILL_TOTAL + ") FROM " + TABLE_BILLS + 
                " WHERE strftime('%Y', " + COL_BILL_DATE + "/1000, 'unixepoch') = ?",
                new String[]{String.valueOf(year)});
        double rev = 0;
        if (cursor != null && cursor.moveToFirst()) {
            rev = cursor.getDouble(0);
            cursor.close();
        }
        return rev;
    }

    public double getFinancialYearGst(int startYear) {
        SQLiteDatabase db = getReadableDatabase();
        long startMs = getMsForDate(1, 4, startYear);
        long endMs = getMsForDate(31, 3, startYear + 1);
        
        Cursor cursor = db.rawQuery("SELECT SUM(" + COL_BILL_GST + ") FROM " + TABLE_BILLS + 
                " WHERE " + COL_BILL_DATE + " >= ? AND " + COL_BILL_DATE + " <= ?",
                new String[]{String.valueOf(startMs), String.valueOf(endMs)});
        double gst = 0;
        if (cursor != null && cursor.moveToFirst()) {
            gst = cursor.getDouble(0);
            cursor.close();
        }
        return gst;
    }

    private long getMsForDate(int day, int month, int year) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, month - 1, day, 0, 0, 0);
        return cal.getTimeInMillis();
    }

    public List<InventoryRecord> getTopSoldProducts(int month, int year, boolean byEarning, int limit) {
        List<InventoryRecord> records = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String orderBy = byEarning ? "SUM(h." + COL_QUANTITY + " * p." + COL_PRICE + ") DESC" : "SUM(h." + COL_QUANTITY + ") DESC";
        String earningCol = "SUM(h." + COL_QUANTITY + " * p." + COL_PRICE + ")";
        String sql = "SELECT p." + COL_NAME + ", SUM(h." + COL_QUANTITY + "), " + earningCol +
                " FROM " + TABLE_INVENTORY_HISTORY + " h" +
                " JOIN " + TABLE_PRODUCTS + " p ON h." + COL_PRODUCT_BARCODE + " = p." + COL_BARCODE +
                " WHERE h." + COL_HIST_MONTH + " = ? AND h." + COL_HIST_YEAR + " = ?" +
                " GROUP BY h." + COL_PRODUCT_BARCODE +
                " ORDER BY " + orderBy + " LIMIT " + limit;
        Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(month), String.valueOf(year)});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                records.add(new InventoryRecord(cursor.getString(0), cursor.getInt(1), cursor.getDouble(2), ""));
            }
            cursor.close();
        }
        return records;
    }

    public List<InventoryRecord> getTopSoldProductsYearly(int year, boolean byEarning, int limit) {
        List<InventoryRecord> records = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String orderBy = byEarning ? "SUM(h." + COL_QUANTITY + " * p." + COL_PRICE + ") DESC" : "SUM(h." + COL_QUANTITY + ") DESC";
        String earningCol = "SUM(h." + COL_QUANTITY + " * p." + COL_PRICE + ")";
        String sql = "SELECT p." + COL_NAME + ", SUM(h." + COL_QUANTITY + "), " + earningCol +
                " FROM " + TABLE_INVENTORY_HISTORY + " h" +
                " JOIN " + TABLE_PRODUCTS + " p ON h." + COL_PRODUCT_BARCODE + " = p." + COL_BARCODE +
                " WHERE h." + COL_HIST_YEAR + " = ?" +
                " GROUP BY h." + COL_PRODUCT_BARCODE +
                " ORDER BY " + orderBy + " LIMIT " + limit;
        Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(year)});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                records.add(new InventoryRecord(cursor.getString(0), cursor.getInt(1), cursor.getDouble(2), ""));
            }
            cursor.close();
        }
        return records;
    }

    public List<InventoryRecord> getYearlyInventorySold(int year) {
        List<InventoryRecord> records = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT h." + COL_PRODUCT_BARCODE + ", p." + COL_NAME + ", SUM(h." + COL_QUANTITY + ")" + 
                " FROM " + TABLE_INVENTORY_HISTORY + " h" +
                " LEFT JOIN " + TABLE_PRODUCTS + " p ON h." + COL_PRODUCT_BARCODE + " = p." + COL_BARCODE +
                " WHERE h." + COL_HIST_YEAR + " = ?" +
                " GROUP BY h." + COL_PRODUCT_BARCODE + ", p." + COL_NAME;
        Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(year)});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                String barcode = cursor.getString(0);
                String name = cursor.getString(1);
                if (name == null) {
                    if (barcode != null && barcode.startsWith("MANUAL_")) {
                        name = barcode.substring(7);
                    } else {
                        name = "Unknown Item";
                    }
                }
                records.add(new InventoryRecord(name, cursor.getInt(2), 0, ""));
            }
            cursor.close();
        }
        return records;
    }

    public List<InventoryRecord> getMonthlyInventorySold(int month, int year) {
        List<InventoryRecord> records = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT h." + COL_PRODUCT_BARCODE + ", p." + COL_NAME + ", SUM(h." + COL_QUANTITY + ")" + 
                " FROM " + TABLE_INVENTORY_HISTORY + " h" +
                " LEFT JOIN " + TABLE_PRODUCTS + " p ON h." + COL_PRODUCT_BARCODE + " = p." + COL_BARCODE +
                " WHERE h." + COL_HIST_MONTH + " = ? AND h." + COL_HIST_YEAR + " = ?" +
                " GROUP BY h." + COL_PRODUCT_BARCODE + ", p." + COL_NAME;
        Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(month), String.valueOf(year)});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                String barcode = cursor.getString(0);
                String name = cursor.getString(1);
                if (name == null) {
                    if (barcode != null && barcode.startsWith("MANUAL_")) {
                        name = barcode.substring(7);
                    } else {
                        name = "Unknown Item";
                    }
                }
                records.add(new InventoryRecord(name, cursor.getInt(2), 0, ""));
            }
            cursor.close();
        }
        return records;
    }

    public void addBilledInformation(String billId, String barcode, int quantity, double price, double gst) {
        double lineTotal = price * quantity;
        ContentValues values = new ContentValues();
        values.put(COL_BILL_ID, billId);
        values.put(COL_PRODUCT_BARCODE, barcode);
        values.put(COL_QUANTITY, quantity);
        values.put(COL_UNIT_PRICE, price);
        values.put(COL_GST_PERCENT_SNAPSHOT, gst);
        values.put(COL_LINE_TOTAL, lineTotal);
        values.put(COL_BILLED_AT, System.currentTimeMillis());
        getWritableDatabase().insert(TABLE_BILLED_INFORMATION, null, values);
        recordInventoryTransaction(barcode, quantity);
    }

    public List<DeliveryFragment.BilledItem> getItemsForOrder(String orderId) {
        List<DeliveryFragment.BilledItem> items = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT b." + COL_PRODUCT_BARCODE + ", p." + COL_NAME + ", b." + COL_QUANTITY +
                " FROM " + TABLE_BILLED_INFORMATION + " b" +
                " LEFT JOIN " + TABLE_PRODUCTS + " p ON b." + COL_PRODUCT_BARCODE + " = p." + COL_BARCODE +
                " WHERE b." + COL_BILL_ID + " = ?";
        Cursor cursor = db.rawQuery(sql, new String[]{orderId});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                String barcode = cursor.getString(0);
                String name = cursor.getString(1);
                if (name == null && barcode != null && barcode.startsWith("MANUAL_")) {
                    name = barcode.substring(7);
                }
                items.add(new DeliveryFragment.BilledItem(name != null ? name : "Unknown", cursor.getInt(2)));
            }
            cursor.close();
        }
        return items;
    }

    public void addDeliveryTracking(String orderId, String address, boolean toBePaid, String deliveryTime) {
        ContentValues values = new ContentValues();
        values.put(COL_ORDER_ID, orderId);
        values.put(COL_STATUS, "Undelivered");
        values.put(COL_UPDATED_AT, System.currentTimeMillis());
        values.put(COL_ADDRESS, address);
        values.put(COL_TO_BE_PAID, toBePaid ? 1 : 0);
        values.put(COL_DELIVERY_TIME, deliveryTime);
        values.put(COL_NOTES, "");
        getWritableDatabase().insertWithOnConflict(TABLE_DELIVERY_TRACKING, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<DeliveryItem> getUndeliveredItems() {
        List<DeliveryItem> items = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(TABLE_DELIVERY_TRACKING, new String[]{COL_ORDER_ID, COL_ADDRESS, COL_TO_BE_PAID, COL_DELIVERY_TIME, COL_STATUS}, COL_STATUS + "=?", new String[]{"Undelivered"}, null, null, COL_UPDATED_AT + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                items.add(new DeliveryItem(cursor.getString(0), cursor.getString(1), cursor.getInt(2) == 1, cursor.getString(3), cursor.getString(4)));
            }
            cursor.close();
        }
        return items;
    }

    public void markDeliveryCompleted(String orderId) {
        ContentValues values = new ContentValues();
        values.put(COL_STATUS, "Delivered");
        values.put(COL_UPDATED_AT, System.currentTimeMillis());
        getWritableDatabase().update(TABLE_DELIVERY_TRACKING, values, COL_ORDER_ID + "=?", new String[]{orderId});
    }
}