package com.example.retailbillingsystem;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private MaterialButton btnMenu;
    private DatabaseHelper dbHelper;

    private View globalBlockerOverlay;
    private FrameLayout globalModalContainer;
    private EditText etManualName;
    private EditText etManualPrice;
    private AutoCompleteTextView etManualGst;
    private EditText etManualQty;
    private MaterialButton btnManualAdd;
    private MaterialButton btnManualCancel;

    private FrameLayout globalProductModalContainer;
    private EditText etProductBarcode;
    private EditText etProductName;
    private EditText etProductPrice;
    private AutoCompleteTextView etProductGst;
    private MaterialButton btnProductAdd;
    private MaterialButton btnProductCancel;
    private MaterialButton btnScanProductBarcode;
    private final List<String> gstOptions = new ArrayList<>();
    private final List<DatabaseHelper.GstRate> gstRates = new ArrayList<>();

    private String pendingBarcode = "";
    private String pendingName = "";
    private String pendingPrice = "";
    private String pendingGst = "";
    private boolean pendingEditMode = false;
    private boolean pendingBarcodeLocked = false;

    public interface OnManualItemAddedListener {
        void onItemAdded(String name, double price, double gst, int qty);
    }

    public interface OnProductAddedListener {
        void onProductAdded(String barcode, String name, double price, double gst);
    }

    private OnManualItemAddedListener manualItemListener;
    private OnProductAddedListener productAddedListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);
        drawerLayout = findViewById(R.id.drawer_layout);
        navigationView = findViewById(R.id.nav_view);
        btnMenu = findViewById(R.id.btnMenu);

        globalBlockerOverlay = findViewById(R.id.global_blocker_overlay);
        globalModalContainer = findViewById(R.id.global_modal_container);
        etManualName = findViewById(R.id.etManualNameGlobal);
        etManualPrice = findViewById(R.id.etManualPriceGlobal);
        etManualGst = findViewById(R.id.etManualGstGlobal);
        etManualQty = findViewById(R.id.etManualQtyGlobal);
        btnManualAdd = findViewById(R.id.btnManualAddGlobal);
        btnManualCancel = findViewById(R.id.btnManualCancelGlobal);

        globalProductModalContainer = findViewById(R.id.global_product_modal_container);
        etProductBarcode = findViewById(R.id.etProductBarcodeGlobal);
        etProductName = findViewById(R.id.etProductNameGlobal);
        etProductPrice = findViewById(R.id.etProductPriceGlobal);
        etProductGst = findViewById(R.id.etProductGstGlobal);
        btnProductAdd = findViewById(R.id.btnProductAddGlobal);
        btnProductCancel = findViewById(R.id.btnProductCancelGlobal);
        btnScanProductBarcode = findViewById(R.id.btnScanProductBarcodeGlobal);

        setupGstDropdowns();
        btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(Gravity.LEFT));

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment selectedFragment = null;

            if (id == R.id.nav_billing) {
                selectedFragment = new BillingFragment();
            } else if (id == R.id.nav_inventory) {
                selectedFragment = new InventoryFragment();
            } else if (id == R.id.nav_analytics) {
                selectedFragment = new AnalyticsFragment();
            } else if (id == R.id.nav_delivery) {
                selectedFragment = new DeliveryFragment();
            } else if (id == R.id.nav_settings) {
                selectedFragment = new SettingsFragment();
            }

            if (selectedFragment != null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, selectedFragment)
                        .commit();
            }

            drawerLayout.closeDrawers();
            return true;
        });

        btnManualCancel.setOnClickListener(v -> hideManualEntryModal());
        btnManualAdd.setOnClickListener(v -> {
            String name = etManualName.getText().toString().trim();
            String priceStr = etManualPrice.getText().toString().trim();
            String gstSelection = etManualGst.getText().toString().trim();
            String qtyStr = etManualQty.getText().toString().trim();

            if (name.isEmpty() || priceStr.isEmpty() || gstSelection.isEmpty() || qtyStr.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                double price = Double.parseDouble(priceStr);
                double gst = parseSelectedGst(gstSelection);
                int qty = Integer.parseInt(qtyStr);

                if (manualItemListener != null) {
                    manualItemListener.onItemAdded(name, price, gst, qty);
                }
                hideManualEntryModal();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid numeric values", Toast.LENGTH_SHORT).show();
            }
        });

        btnProductCancel.setOnClickListener(v -> hideProductEntryModal());
        btnScanProductBarcode.setOnClickListener(v -> openSingleBarcodeScanner());
        btnProductAdd.setOnClickListener(v -> {
            String barcode = etProductBarcode.getText().toString().trim();
            String name = etProductName.getText().toString().trim();
            String priceStr = etProductPrice.getText().toString().trim();
            String gstSelection = etProductGst.getText().toString().trim();

            if (barcode.isEmpty() || name.isEmpty() || priceStr.isEmpty() || gstSelection.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                double price = Double.parseDouble(priceStr);
                double gst = parseSelectedGst(gstSelection);

                if (productAddedListener != null) {
                    productAddedListener.onProductAdded(barcode, name, price, gst);
                }
                hideProductEntryModal();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid numeric values", Toast.LENGTH_SHORT).show();
            }
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new BillingFragment())
                    .commit();
            navigationView.setCheckedItem(R.id.nav_billing);
        }
    }

    private void setupGstDropdowns() {
        gstOptions.clear();
        gstRates.clear();
        gstRates.addAll(dbHelper.getGstRates());
        for (DatabaseHelper.GstRate rate : gstRates) {
            gstOptions.add(formatGstLabel(rate.percent, rate.slabName));
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, gstOptions);
        etManualGst.setAdapter(adapter);
        etProductGst.setAdapter(adapter);
        
        if (!gstOptions.isEmpty()) {
            etManualGst.setText(gstOptions.get(0), false);
            etProductGst.setText(gstOptions.get(0), false);
        }
    }

    private String formatGstLabel(double percent, String slabName) {
        String percentText = (Math.floor(percent) == percent)
                ? String.format(Locale.US, "%.0f%%", percent)
                : String.format(Locale.US, "%.2f%%", percent);
        return percentText + " (" + slabName + ")";
    }

    private double parseSelectedGst(String selection) {
        int index = gstOptions.indexOf(selection);
        if (index < 0 || index >= gstRates.size()) {
            throw new IllegalArgumentException("Invalid GST selection");
        }
        return gstRates.get(index).percent;
    }

    public void showManualEntryModal(OnManualItemAddedListener listener) {
        setupGstDropdowns();
        manualItemListener = listener;
        globalBlockerOverlay.setVisibility(View.VISIBLE);
        globalModalContainer.setVisibility(View.VISIBLE);
        globalProductModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(false);
        etManualName.setText("");
        etManualPrice.setText("");
        etManualQty.setText("");
    }

    public void hideManualEntryModal() {
        globalBlockerOverlay.setVisibility(View.GONE);
        globalModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(true);
        manualItemListener = null;
    }

    public void showProductEntryModal(OnProductAddedListener listener) {
        setupGstDropdowns();
        productAddedListener = listener;
        globalBlockerOverlay.setVisibility(View.VISIBLE);
        globalProductModalContainer.setVisibility(View.VISIBLE);
        globalModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(false);
        pendingEditMode = false;
        pendingBarcodeLocked = false;
        btnProductAdd.setText("Save");
        etProductBarcode.setText("");
        etProductBarcode.setEnabled(true);
        etProductName.setText("");
        etProductPrice.setText("");
    }

    public void showProductEntryModalForEdit(ProductDatabase.Product product, OnProductAddedListener listener) {
        setupGstDropdowns();
        productAddedListener = listener;
        globalBlockerOverlay.setVisibility(View.VISIBLE);
        globalProductModalContainer.setVisibility(View.VISIBLE);
        globalModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(false);
        pendingEditMode = true;
        pendingBarcodeLocked = true;
        btnProductAdd.setText("Update");
        etProductBarcode.setText(product.barcode);
        etProductBarcode.setEnabled(false);
        etProductName.setText(product.name);
        etProductPrice.setText(String.format(Locale.US, "%.2f", product.price));
        String matched = "";
        for (int i = 0; i < gstRates.size(); i++) {
            if (Math.abs(gstRates.get(i).percent - product.gstPercent) < 0.0001) {
                matched = gstOptions.get(i);
                break;
            }
        }
        if (!matched.isEmpty()) {
            etProductGst.setText(matched, false);
        }
    }

    private void restoreProductModalWithSavedValues() {
        setupGstDropdowns();
        globalBlockerOverlay.setVisibility(View.VISIBLE);
        globalProductModalContainer.setVisibility(View.VISIBLE);
        globalModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(false);
        btnProductAdd.setText(pendingEditMode ? "Update" : "Save");
        etProductBarcode.setText(pendingBarcode);
        etProductBarcode.setEnabled(!pendingBarcodeLocked);
        etProductName.setText(pendingName);
        etProductPrice.setText(pendingPrice);
        if (!pendingGst.isEmpty() && gstOptions.contains(pendingGst)) {
            etProductGst.setText(pendingGst, false);
        }
    }

    private void saveProductModalValues() {
        pendingBarcode = etProductBarcode.getText().toString().trim();
        pendingName = etProductName.getText().toString().trim();
        pendingPrice = etProductPrice.getText().toString().trim();
        pendingGst = etProductGst.getText().toString().trim();
        pendingEditMode = "Update".contentEquals(btnProductAdd.getText());
        pendingBarcodeLocked = !etProductBarcode.isEnabled();
    }

    private void openSingleBarcodeScanner() {
        saveProductModalValues();
        globalBlockerOverlay.setVisibility(View.GONE);
        globalProductModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(false);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, ScannerFragment.newSingleScanInstance())
                .addToBackStack(null)
                .commit();
    }

    public void onSingleBarcodeScanned(String barcode) {
        pendingBarcode = barcode;
        restoreProductModalWithSavedValues();
    }

    public void onSingleBarcodeScanCancelled() {
        restoreProductModalWithSavedValues();
    }

    public void hideProductEntryModal() {
        globalBlockerOverlay.setVisibility(View.GONE);
        globalProductModalContainer.setVisibility(View.GONE);
        btnMenu.setEnabled(true);
        etProductBarcode.setEnabled(true);
        btnProductAdd.setText("Save");
        productAddedListener = null;
        pendingBarcode = "";
        pendingName = "";
        pendingPrice = "";
        pendingGst = "";
        pendingEditMode = false;
        pendingBarcodeLocked = false;
    }
}
