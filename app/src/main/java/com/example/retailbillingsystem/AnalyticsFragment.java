package com.example.retailbillingsystem;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AnalyticsFragment extends Fragment {

    private DatabaseHelper dbHelper;
    private TextView tvRevenueValue, tvRevenueLabel, tvYearlyGst, tvGraphLabel;
    private LinearLayout layoutBarGraph;
    private MaterialButton btnToggleMetric, btnListAll;
    private AutoCompleteTextView actTimeView, actMonth, actYear;
    private TextInputLayout tilMonth;
    
    private boolean showByEarning = false;
    private boolean isYearlyView = false;
    private int selectedMonth, selectedYear;
    
    private final String[] viewOptions = {"Monthly", "Yearly"};
    private final String[] months = {"January", "February", "March", "April", "May", "June", 
                                     "July", "August", "September", "October", "November", "December"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_analytics, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        tvRevenueValue = view.findViewById(R.id.tvRevenueValue);
        tvRevenueLabel = view.findViewById(R.id.tvRevenueLabel);
        tvYearlyGst = view.findViewById(R.id.tvYearlyGst);
        tvGraphLabel = view.findViewById(R.id.tvGraphLabel);
        layoutBarGraph = view.findViewById(R.id.layoutBarGraph);
        btnToggleMetric = view.findViewById(R.id.btnToggleMetric);
        btnListAll = view.findViewById(R.id.btnListAll);
        
        actTimeView = view.findViewById(R.id.actTimeView);
        actMonth = view.findViewById(R.id.actMonth);
        actYear = view.findViewById(R.id.actYear);
        tilMonth = view.findViewById(R.id.tilMonth);

        setupSelectors();

        btnToggleMetric.setOnClickListener(v -> {
            showByEarning = !showByEarning;
            btnToggleMetric.setText(showByEarning ? "By Quantity" : "By Earning");
            updateAnalytics();
        });

        btnListAll.setOnClickListener(v -> showAllProductsSoldDialog());

        updateAnalytics();
        return view;
    }

    private void setupSelectors() {
        Calendar cal = Calendar.getInstance();
        selectedMonth = cal.get(Calendar.MONTH) + 1;
        selectedYear = cal.get(Calendar.YEAR);

        actTimeView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, viewOptions));
        actTimeView.setText(viewOptions[0], false);
        actTimeView.setOnItemClickListener((parent, view, position, id) -> {
            isYearlyView = (position == 1);
            tilMonth.setVisibility(isYearlyView ? View.GONE : View.VISIBLE);
            updateAnalytics();
        });

        actMonth.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, months));
        actMonth.setText(months[selectedMonth - 1], false);
        actMonth.setOnItemClickListener((parent, view, position, id) -> {
            selectedMonth = position + 1;
            updateAnalytics();
        });

        List<String> years = new ArrayList<>();
        int currentYear = cal.get(Calendar.YEAR);
        int startYear = 2025;

        int targetYear = Math.max(startYear, currentYear);
        for (int i = startYear; i <= targetYear; i++) {
            years.add(String.valueOf(i));
        }

        if (years.isEmpty()) years.add(String.valueOf(currentYear));

        ArrayAdapter<String> yearAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, years);
        actYear.setAdapter(yearAdapter);
        actYear.setText(String.valueOf(selectedYear), false);
        actYear.setOnItemClickListener((parent, view, position, id) -> {
            selectedYear = Integer.parseInt(years.get(position));
            updateAnalytics();
        });
    }

    private void updateAnalytics() {
        double revenue = isYearlyView ? dbHelper.getYearRevenue(selectedYear) : dbHelper.getMonthRevenue(selectedMonth, selectedYear);
        tvRevenueValue.setText(String.format(Locale.US, "\u20B9%.2f", revenue));
        tvRevenueLabel.setText(isYearlyView ? "Revenue (Year " + selectedYear + ")" : "Revenue (" + months[selectedMonth-1] + " " + selectedYear + ")");

        int finYearStart = (selectedMonth >= 4) ? selectedYear : selectedYear - 1;
        double gst = dbHelper.getFinancialYearGst(finYearStart);
        tvYearlyGst.setText(String.format(Locale.US, "\u20B9%.2f", gst));

        String metric = showByEarning ? "Earning" : "Quantity";
        String period = isYearlyView ? "Yearly" : "Monthly";
        tvGraphLabel.setText(String.format("Top 5 Products (%s - %s)", period, metric));
        
        List<DatabaseHelper.InventoryRecord> topProducts = isYearlyView 
                ? dbHelper.getTopSoldProductsYearly(selectedYear, showByEarning, 5)
                : dbHelper.getTopSoldProducts(selectedMonth, selectedYear, showByEarning, 5);
        
        renderBarGraph(topProducts);
    }

    private void renderBarGraph(List<DatabaseHelper.InventoryRecord> products) {
        layoutBarGraph.removeAllViews();
        if (products.isEmpty()) {
            TextView tv = new TextView(getContext());
            tv.setText("No data for this period");
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_adaptive));
            layoutBarGraph.addView(tv);
            return;
        }

        double maxVal = 0;
        for (DatabaseHelper.InventoryRecord p : products) {
            double val = showByEarning ? p.earning : p.qtySold;
            if (val > maxVal) maxVal = val;
        }

        for (DatabaseHelper.InventoryRecord product : products) {
            View barRow = LayoutInflater.from(getContext()).inflate(R.layout.item_analytics_bar, layoutBarGraph, false);
            TextView tvName = barRow.findViewById(R.id.tvBarName);
            View bar = barRow.findViewById(R.id.viewBar);
            TextView tvValue = barRow.findViewById(R.id.tvBarValue);

            tvName.setText(product.productName);
            double val = showByEarning ? product.earning : product.qtySold;
            tvValue.setText(showByEarning ? String.format(Locale.US, "\u20B9%.0f", val) : String.valueOf((int)val));

            float weight = (float) (val / maxVal);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) bar.getLayoutParams();
            lp.width = 0;
            lp.weight = weight;
            bar.setLayoutParams(lp);

            layoutBarGraph.addView(barRow);
        }
    }

    private void showAllProductsSoldDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_product_list, null);
        RecyclerView rv = dialogView.findViewById(R.id.rvDialogProducts);
        rv.setLayoutManager(new LinearLayoutManager(getContext()));

        List<DatabaseHelper.InventoryRecord> allSold = isYearlyView 
                ? dbHelper.getYearlyInventorySold(selectedYear)
                : dbHelper.getMonthlyInventorySold(selectedMonth, selectedYear);
        
        rv.setAdapter(new RecyclerView.Adapter<ViewHolder>() {
            @NonNull
            @Override
            public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_inventory_history_row, parent, false);
                return new ViewHolder(v);
            }

            @Override
            public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
                DatabaseHelper.InventoryRecord r = allSold.get(position);
                holder.name.setText(r.productName);
                holder.qty.setText(String.valueOf(r.qtySold));
            }

            @Override
            public int getItemCount() {
                return allSold.size();
            }
        });

        new AlertDialog.Builder(requireContext())
                .setTitle(isYearlyView ? "Products Sold in " + selectedYear : "Products Sold in " + months[selectedMonth-1])
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private static class ViewHolder extends RecyclerView.ViewHolder {
        TextView name, qty;
        ViewHolder(View v) {
            super(v);
            name = v.findViewById(R.id.tvHistName);
            qty = v.findViewById(R.id.tvHistQty);
        }
    }
}