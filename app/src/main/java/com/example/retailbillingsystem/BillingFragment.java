package com.example.retailbillingsystem;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BillingFragment extends Fragment {

    private final LinkedHashMap<String, Integer> scannedItemsMap = new LinkedHashMap<>();
    private final Map<String, ProductDatabase.Product> manualItemsCache = new HashMap<>();
    
    private ItemsAdapter adapter;
    private DatabaseHelper dbHelper;
    private TextView tvTotalAmount;
    private TextView tvGstPaid;
    private AutoCompleteTextView actPaymentMode;

    private boolean deliveryTrackingEnabled = false;
    private String deliveryAddress = "";
    private boolean deliveryToBePaid = false;
    private String deliveryTime = "";
    private String pendingDeliveryOrderId = "";

    public static BillingFragment newInstance(ArrayList<String> items) {
        BillingFragment fragment = new BillingFragment();
        Bundle args = new Bundle();
        args.putStringArrayList("items", items);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dbHelper = new DatabaseHelper(requireContext());
        if (getArguments() != null) {
            ArrayList<String> items = getArguments().getStringArrayList("items");
            if (items != null) {
                for (String barcode : items) {
                    scannedItemsMap.put(barcode, scannedItemsMap.getOrDefault(barcode, 0) + 1);
                }
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_billing, container, false);

        RecyclerView rvItems = view.findViewById(R.id.rvItems);
        rvItems.setLayoutManager(new LinearLayoutManager(getContext()));
        tvTotalAmount = view.findViewById(R.id.tvTotalAmount);
        tvGstPaid = view.findViewById(R.id.tvGstPaid);
        actPaymentMode = view.findViewById(R.id.actPaymentMode);

        adapter = new ItemsAdapter();
        rvItems.setAdapter(adapter);

        ArrayList<String> paymentModes = new ArrayList<>();
        paymentModes.add("Cash");
        paymentModes.add("QR Scan");
        actPaymentMode.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, paymentModes));
        actPaymentMode.setText("Cash", false);

        MaterialButton btnAddItem = view.findViewById(R.id.btnAddItem);
        MaterialButton btnScanItem = view.findViewById(R.id.btnScanItem);
        MaterialButton btnTrackDelivery = view.findViewById(R.id.btnTrackDelivery);
        MaterialButton btnCheckout = view.findViewById(R.id.btnCheckout);

        btnAddItem.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showManualEntryModal((name, price, gst, qty) -> {
                    String manualKey = "MANUAL_" + System.currentTimeMillis();
                    manualItemsCache.put(manualKey, new ProductDatabase.Product(manualKey, name, price, gst));
                    scannedItemsMap.put(manualKey, scannedItemsMap.getOrDefault(manualKey, 0) + qty);
                    adapter.updateData();
                    refreshSummary();
                });
            }
        });

        btnScanItem.setOnClickListener(v -> {
            ArrayList<String> existingItems = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : scannedItemsMap.entrySet()) {
                for (int i = 0; i < entry.getValue(); i++) {
                    existingItems.add(entry.getKey());
                }
            }
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, ScannerFragment.newInstance(existingItems))
                    .addToBackStack(null)
                    .commit();
        });

        btnTrackDelivery.setOnClickListener(v -> openTrackDeliveryDialog());

        btnCheckout.setOnClickListener(v -> {
            if (scannedItemsMap.isEmpty()) {
                Toast.makeText(getContext(), "No items to checkout", Toast.LENGTH_SHORT).show();
                return;
            }

            String paymentMode = actPaymentMode.getText() == null ? "" : actPaymentMode.getText().toString().trim();
            if (paymentMode.isEmpty()) {
                Toast.makeText(getContext(), "Choose payment mode", Toast.LENGTH_SHORT).show();
                return;
            }

            double[] totals = calculateTotals();
            String billId = "BILL_" + System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            String dateStr = cal.get(Calendar.DAY_OF_MONTH) + "/" + (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.YEAR);

            dbHelper.createBill(billId, totals[0], totals[1], paymentMode);

            List<PdfGenerator.BilledItemDetails> billItems = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : scannedItemsMap.entrySet()) {
                String key = entry.getKey();
                ProductDatabase.Product product = manualItemsCache.containsKey(key) ? manualItemsCache.get(key) : dbHelper.getProductByBarcode(key);
                if (product != null) {
                    dbHelper.addBilledInformation(billId, key, entry.getValue(), product.price, product.gstPercent);
                    billItems.add(new PdfGenerator.BilledItemDetails(product.name, entry.getValue(), product.price, product.gstPercent));
                }
            }

            File pdfFile = PdfGenerator.generateBillPdf(requireContext(), billId, dateStr, paymentMode, billItems, totals[0], totals[1]);
            if (pdfFile != null) {
                openPdf(pdfFile);
            }

            if (deliveryTrackingEnabled) {
                if (pendingDeliveryOrderId.isEmpty()) {
                    pendingDeliveryOrderId = billId;
                }
                dbHelper.addDeliveryTracking(pendingDeliveryOrderId, deliveryAddress, deliveryToBePaid, deliveryTime);
                Toast.makeText(getContext(), "Added to Delivery Tracking", Toast.LENGTH_SHORT).show();
            }

            Toast.makeText(getContext(), "Checkout Finalized!", Toast.LENGTH_SHORT).show();
            scannedItemsMap.clear();
            manualItemsCache.clear();
            adapter.updateData();
            deliveryTrackingEnabled = false;
            deliveryAddress = "";
            deliveryToBePaid = false;
            deliveryTime = "";
            pendingDeliveryOrderId = "";
            refreshSummary();
        });

        refreshSummary();
        return view;
    }

    private void openPdf(File file) {
        Uri path = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", file);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(path, "application/pdf");
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(getContext(), "No PDF Viewer found", Toast.LENGTH_SHORT).show();
        }
    }

    private void openTrackDeliveryDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_track_delivery, null, false);
        TextInputEditText etAddress = dialogView.findViewById(R.id.etDeliveryAddress);
        CheckBox cbToBePaid = dialogView.findViewById(R.id.cbToBePaid);
        TextInputEditText etTime = dialogView.findViewById(R.id.etDeliveryTime);

        etAddress.setText(deliveryAddress);
        cbToBePaid.setChecked(deliveryToBePaid);
        etTime.setText(deliveryTime);
        etTime.setOnClickListener(v -> openTimePicker(etTime));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Track for Delivery")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                String address = etAddress.getText() == null ? "" : etAddress.getText().toString().trim();
                String timeText = etTime.getText() == null ? "" : etTime.getText().toString().trim();
                if (address.isEmpty() || timeText.isEmpty()) {
                    Toast.makeText(getContext(), "Fill Address and Time", Toast.LENGTH_SHORT).show();
                    return;
                }

                deliveryTrackingEnabled = true;
                deliveryAddress = address;
                deliveryToBePaid = cbToBePaid.isChecked();
                deliveryTime = timeText;
                if (pendingDeliveryOrderId.isEmpty()) {
                    pendingDeliveryOrderId = "DLV_" + System.currentTimeMillis();
                }
                dbHelper.addDeliveryTracking(pendingDeliveryOrderId, deliveryAddress, deliveryToBePaid, deliveryTime);
                Toast.makeText(getContext(), "Delivery tracking enabled", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void openTimePicker(TextInputEditText etTime) {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        TimePickerDialog picker = new TimePickerDialog(
                requireContext(),
                (view, selectedHour, selectedMinute) -> etTime.setText(String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute)),
                hour,
                minute,
                true
        );
        picker.show();
    }

    private double[] calculateTotals() {
        double total = 0.0;
        double gstPaid = 0.0;
        for (Map.Entry<String, Integer> entry : scannedItemsMap.entrySet()) {
            String key = entry.getKey();
            ProductDatabase.Product product = manualItemsCache.containsKey(key) ? manualItemsCache.get(key) : dbHelper.getProductByBarcode(key);
            if (product == null) continue;
            
            int qty = entry.getValue();
            double lineTotal = product.price * qty;
            total += lineTotal;
            if (product.gstPercent > 0) {
                gstPaid += lineTotal * (product.gstPercent / (100.0 + product.gstPercent));
            }
        }
        return new double[]{total, gstPaid};
    }

    private void refreshSummary() {
        double[] totals = calculateTotals();
        if (tvTotalAmount != null) {
            tvTotalAmount.setText(String.format(Locale.US, "Total: \u20B9%.2f", totals[0]));
        }
        if (tvGstPaid != null) {
            tvGstPaid.setText(String.format(Locale.US, "GST Paid: \u20B9%.2f", totals[1]));
        }
    }

    public void updateScannedItems(ArrayList<String> items) {
        if (items != null) {
            scannedItemsMap.clear();
            for (String barcode : items) {
                scannedItemsMap.put(barcode, scannedItemsMap.getOrDefault(barcode, 0) + 1);
            }
            if (adapter != null) {
                adapter.updateData();
            }
            refreshSummary();
        }
    }

    private class ItemsAdapter extends RecyclerView.Adapter<ItemsAdapter.ViewHolder> {
        private ArrayList<String> keys = new ArrayList<>(scannedItemsMap.keySet());

        public void updateData() {
            keys = new ArrayList<>(scannedItemsMap.keySet());
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_billing_row, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String key = keys.get(position);
            Integer countVal = scannedItemsMap.get(key);
            int count = (countVal != null) ? countVal : 0;

            ProductDatabase.Product product = manualItemsCache.containsKey(key) ? manualItemsCache.get(key) : dbHelper.getProductByBarcode(key);

            if (product != null) {
                holder.tvBarcode.setText(product.name);
                holder.tvPrice.setText(String.format(Locale.US, "MRP: \u20B9%.2f", product.price));
                holder.tvGST.setText(String.format(Locale.US, "GST: %.2f%% (included)", product.gstPercent));
            } else {
                holder.tvBarcode.setText("Unknown Item (" + key + ")");
                holder.tvPrice.setText("MRP: \u20B90.00");
                holder.tvGST.setText("GST: 0%");
            }

            holder.etPieces.setText(String.valueOf(count));

            holder.btnPlus.setOnClickListener(v -> updateQuantity(key, count + 1, position));
            holder.btnMinus.setOnClickListener(v -> updateQuantity(key, count - 1, position));

            holder.etPieces.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) {
                    try {
                        int newQty = Integer.parseInt(holder.etPieces.getText().toString());
                        updateQuantity(key, newQty, position);
                    } catch (NumberFormatException e) {
                        Integer currentVal = scannedItemsMap.get(key);
                        holder.etPieces.setText(String.valueOf(currentVal != null ? currentVal : 0));
                    }
                }
            });
        }

        private void updateQuantity(String key, int newQty, int position) {
            if (newQty <= 0) {
                scannedItemsMap.remove(key);
                manualItemsCache.remove(key);
                keys.remove(position);
                notifyItemRemoved(position);
                notifyItemRangeChanged(position, keys.size());
            } else {
                scannedItemsMap.put(key, newQty);
                notifyItemChanged(position);
            }
            refreshSummary();
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvBarcode, tvPrice, tvGST;
            EditText etPieces;
            MaterialButton btnPlus, btnMinus;

            ViewHolder(View v) {
                super(v);
                tvBarcode = v.findViewById(R.id.tvBarcode);
                tvPrice = v.findViewById(R.id.tvPrice);
                tvGST = v.findViewById(R.id.tvGST);
                etPieces = v.findViewById(R.id.etPieces);
                btnPlus = v.findViewById(R.id.btnPlus);
                btnMinus = v.findViewById(R.id.btnMinus);
            }
        }
    }
}