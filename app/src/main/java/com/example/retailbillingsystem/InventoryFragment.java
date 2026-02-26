package com.example.retailbillingsystem;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class InventoryFragment extends Fragment {

    private DatabaseHelper dbHelper;
    private HistoryAdapter historyAdapter;
    private AutoCompleteTextView actMonth, actYear;
    
    private final String[] months = {"January", "February", "March", "April", "May", "June", 
                                     "July", "August", "September", "October", "November", "December"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_inventory, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        actMonth = view.findViewById(R.id.actMonth);
        actYear = view.findViewById(R.id.actYear);
        RecyclerView rvHistory = view.findViewById(R.id.rvInventoryHistory);
        MaterialButton btnViewBills = view.findViewById(R.id.btnViewBills);
        MaterialButton btnManageProducts = view.findViewById(R.id.btnManageProducts);

        setupFilters();

        rvHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        historyAdapter = new HistoryAdapter();
        rvHistory.setAdapter(historyAdapter);

        btnViewBills.setOnClickListener(v -> showBillsDialog());

        btnManageProducts.setOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, SettingsFragment.newInstance(true))
                        .commit();
            }
        });

        loadHistory();
        return view;
    }

    private void setupFilters() {
        Calendar cal = Calendar.getInstance();
        int currentMonth = cal.get(Calendar.MONTH);
        int currentYear = cal.get(Calendar.YEAR);

        ArrayAdapter<String> monthAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, months);
        actMonth.setAdapter(monthAdapter);
        actMonth.setText(months[currentMonth], false);

        actYear.setOnClickListener(v -> showYearPickerDialog());
        actYear.setText(String.valueOf(currentYear), false);

        actMonth.setOnItemClickListener((parent, view, position, id) -> loadHistory());
    }

    private void showYearPickerDialog() {
        final Calendar cal = Calendar.getInstance();
        int currentYear = cal.get(Calendar.YEAR);
        List<String> years = new ArrayList<>();
        for (int i = currentYear - 5; i <= currentYear; i++) {
            years.add(String.valueOf(i));
        }
        String[] yearsArray = years.toArray(new String[0]);
        new AlertDialog.Builder(requireContext())
                .setTitle("Select Year")
                .setItems(yearsArray, (dialog, which) -> {
                    actYear.setText(yearsArray[which], false);
                    loadHistory();
                })
                .show();
    }

    private void showBillsDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_view_bills, null);
        RecyclerView rvBills = dialogView.findViewById(R.id.rvBills);
        rvBills.setLayoutManager(new LinearLayoutManager(getContext()));

        List<DatabaseHelper.BillSummary> bills = dbHelper.getAllBills();
        rvBills.setAdapter(new BillsAdapter(bills));

        new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void loadHistory() {
        String selectedMonthStr = actMonth.getText().toString();
        int monthIndex = 0;
        for (int i = 0; i < months.length; i++) {
            if (months[i].equals(selectedMonthStr)) {
                monthIndex = i + 1;
                break;
            }
        }
        String yearStr = actYear.getText().toString();
        if (yearStr.isEmpty()) return;
        int year = Integer.parseInt(yearStr);

        List<DatabaseHelper.InventoryRecord> records = dbHelper.getMonthlyInventorySold(monthIndex, year);
        historyAdapter.setRecords(records);
    }

    private class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
        private List<DatabaseHelper.InventoryRecord> records = new ArrayList<>();
        void setRecords(List<DatabaseHelper.InventoryRecord> records) {
            this.records = records;
            notifyDataSetChanged();
        }
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_inventory_history_row, parent, false);
            return new ViewHolder(v);
        }
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DatabaseHelper.InventoryRecord record = records.get(position);
            holder.tvName.setText(record.productName);
            holder.tvQty.setText(String.valueOf(record.qtySold));
            holder.tvDate.setText(record.date);
        }
        @Override
        public int getItemCount() { return records.size(); }
        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvQty, tvDate;
            ViewHolder(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvHistName);
                tvQty = v.findViewById(R.id.tvHistQty);
                tvDate = v.findViewById(R.id.tvHistDate);
            }
        }
    }

    private class BillsAdapter extends RecyclerView.Adapter<BillsAdapter.ViewHolder> {
        private final List<DatabaseHelper.BillSummary> bills;
        BillsAdapter(List<DatabaseHelper.BillSummary> bills) { this.bills = bills; }
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = new TextView(parent.getContext());
            v.setPadding(32, 24, 32, 24);
            return new ViewHolder(v);
        }
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DatabaseHelper.BillSummary bill = bills.get(position);
            TextView tv = (TextView) holder.itemView;
            tv.setText(String.format(Locale.US, "Bill: %s\nDate: %s | Total: \u20B9%.2f | Mode: %s", 
                    bill.billId, bill.date, bill.total, bill.paymentMode));
            tv.setTextColor(ContextCompat.getColor(getContext(), R.color.text_adaptive));
            
            tv.setOnClickListener(v -> openBillPdf(bill.billId));
        }

        private void openBillPdf(String billId) {
            File directory = new File(requireContext().getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "Bills");
            File file = new File(directory, billId + ".pdf");
            
            if (file.exists()) {
                Uri path = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".provider", file);
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(path, "application/pdf");
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(getContext(), "No PDF Viewer found", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(getContext(), "Bill PDF not found", Toast.LENGTH_SHORT).show();
            }
        }

        @Override
        public int getItemCount() { return bills.size(); }
        class ViewHolder extends RecyclerView.ViewHolder {
            ViewHolder(View v) { super(v); }
        }
    }
}